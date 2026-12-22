package com.boardbuddy.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import app.cash.sqldelight.db.SqlDriver
import com.boardbuddy.data.BackupService
import com.boardbuddy.data.BoardBuddyRepositories
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.BoardBuddyApp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import com.boardbuddy.ui.theme.resolveBoardBuddyPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.file.Files
import javax.swing.SwingUtilities

fun main(args: Array<String>) = application {
    val isSmokeTest = args.contains("--smoke-test")
    val startMinimized = !isSmokeTest && args.contains("--start-minimized")
    val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
    val backgroundScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val backupLifecycleMutex = remember { Mutex() }
    DisposableEffect(Unit) {
        onDispose { backgroundScope.cancel() }
    }

    val smokeTestAttachmentsDir = remember {
        if (isSmokeTest) Files.createTempDirectory("boardbuddy-smoke-attachments").toFile() else null
    }

    var databaseGeneration by remember { mutableStateOf(0) }
    var activeDriver by remember {
        mutableStateOf<SqlDriver?>(
            if (isSmokeTest) {
                DatabaseDriverFactory().createDriver(dbPath = null)
            } else {
                AppPaths.ensureDirectories()
                DatabaseDriverFactory().createDriver(dbPath = AppPaths.databasePath())
            }
        )
    }

    val database = remember(activeDriver) {
        activeDriver?.let { BoardBuddyDatabase(it) }
    }
    val dbWriteMutex = remember(database) { Mutex() }
    val repositories = remember(database, dbWriteMutex) {
        val attachmentsDir = smokeTestAttachmentsDir?.absolutePath ?: AppPaths.attachmentsDir
        database?.let { BoardBuddyRepositories.fromDatabase(it, attachmentsDir, dbWriteMutex) }
    }

    var lastKnownSettings by remember { mutableStateOf(AppSettings()) }
    val observedSettings by remember(repositories) {
        repositories?.settings?.observeSettings() ?: flowOf(lastKnownSettings)
    }.collectAsState(initial = lastKnownSettings)
    LaunchedEffect(repositories, observedSettings) {
        if (repositories != null) {
            lastKnownSettings = observedSettings
        }
    }
    val settings = if (repositories != null) observedSettings else lastKnownSettings

    val traySupported = remember { !isSmokeTest && isTraySupported }
    val trayState = rememberTrayState()
    var isWindowVisible by remember { mutableStateOf(!startMinimized || !traySupported) }
    var focusRequestToken by remember { mutableStateOf(0) }
    var pendingPostRestoreMessage by remember { mutableStateOf<String?>(null) }
    var toggleQuickSearchAction by remember { mutableStateOf<() -> Unit>({}) }
    var handleEscapeAction by remember { mutableStateOf<() -> Boolean>({ false }) }
    var handleWhiteboardUndoRedoAction by remember { mutableStateOf<(Boolean) -> Boolean>({ false }) }

    fun showAndFocusWindow() {
        isWindowVisible = true
        windowState.isMinimized = false
        focusRequestToken++
    }

    val platformCapabilities = remember(traySupported) {
        PlatformCapabilities(
            platformName = "Windows",
            isTraySupported = traySupported,
            isStartupToggleSupported = WindowsStartupManager.isStartupToggleSupported(),
            startupToggleUnsupportedReason = WindowsStartupManager.unsupportedReason(),
            showDesktopTrayCard = true,
            supportsOpenFolder = true,
            supportsRevealInFileManager = true,
            supportsFileDragAndDrop = true,
            supportsKeyboardShortcuts = true,
            showAndroidNotificationCard = false
        )
    }

    fun closeAndQuit() {
        backgroundScope.cancel()
        activeDriver?.close()
        activeDriver = null
        smokeTestAttachmentsDir?.deleteRecursively()
        exitApplication()
    }

    if (traySupported) {
        Tray(
            state = trayState,
            icon = BoardBuddyTrayIconPainter,
            tooltip = "BoardBuddy — Offline Student Planner",
            onAction = { showAndFocusWindow() },
            menu = {
                Item("Open BoardBuddy", onClick = { showAndFocusWindow() })
                Item(
                    if (settings.remindersMuted) "Resume Reminders" else "Mute Reminders",
                    onClick = {
                        val repo = repositories?.settings ?: return@Item
                        backgroundScope.launch {
                            runCatching {
                                repo.updateSettings { it.copy(remindersMuted = !it.remindersMuted) }
                            }
                        }
                    }
                )
                Separator()
                Item("Quit BoardBuddy", onClick = ::closeAndQuit)
            }
        )
    }

    // Background offline reminder ticker (runs even while minimized to tray)
    if (!isSmokeTest && traySupported) {
        LaunchedEffect(databaseGeneration, repositories, traySupported) {
            val repos = repositories ?: return@LaunchedEffect

            delay(500L)
            var previousAbsMinute: Long? = null
            while (isActive) {
                try {
                    val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()
                    val nowAbs = ReminderEngine.epochDayMinute(nowDate, nowMinute)
                    val dynamicLookback = previousAbsMinute?.let { prev ->
                        val delta = (nowAbs - prev).toInt()
                        if (delta > 5) (delta + 2).coerceAtMost(65) else 5
                    } ?: 5

                    val currentSettings = repos.settings.getSettings()
                    if (!currentSettings.remindersMuted) {
                        val subjectsById = repos.subjects.observeSubjectsWithStats().first()
                            .map { it.subject }
                            .associateBy { it.id }
                        val blocks = repos.schedule.observeAllBlocks().first()
                        val overrides = repos.schedule.observeAllOverrides().first()
                        val assignments = repos.assignments.observeAllAssignments().first()
                        val fired = repos.settings.getFiredReminderKeys()

                        val due = ReminderEngine.evaluateDueReminders(
                            blocks = blocks,
                            overrides = overrides,
                            assignments = assignments,
                            subjectsById = subjectsById,
                            settings = currentSettings,
                            today = nowDate,
                            currentMinute = nowMinute,
                            firedKeys = fired,
                            lookbackMinutes = dynamicLookback
                        )

                        if (due.isNotEmpty()) {
                            val keys = mutableSetOf<String>()
                            try {
                                for (reminder in due) {
                                    trayState.sendNotification(
                                        Notification(
                                            title = reminder.title,
                                            message = reminder.message,
                                            type = Notification.Type.Info
                                        )
                                    )
                                    keys += reminder.dedupKey
                                    delay(250L)
                                }
                            } finally {
                                if (keys.isNotEmpty()) {
                                    withContext(NonCancellable) {
                                        runCatching { repos.settings.recordFiredReminderKeys(keys) }
                                    }
                                }
                            }
                        }
                    }
                    previousAbsMinute = nowAbs
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
                delay(30_000L)
            }
        }
    }

    Window(
        visible = isWindowVisible,
        onCloseRequest = {
            if (!isSmokeTest && traySupported && settings.minimizeToTrayOnClose) {
                isWindowVisible = false
            } else {
                closeAndQuit()
            }
        },
        title = "BoardBuddy",
        icon = BoardBuddyAppIconPainter,
        state = windowState,
        onPreviewKeyEvent = { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown &&
                keyEvent.isCtrlPressed &&
                !keyEvent.isAltPressed &&
                keyEvent.key == Key.K
            ) {
                toggleQuickSearchAction()
                true
            } else {
                false
            }
        },
        onKeyEvent = { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown) {
                when {
                    keyEvent.key == Key.Escape -> handleEscapeAction()
                    keyEvent.isCtrlPressed && !keyEvent.isAltPressed && keyEvent.key == Key.Z ->
                        handleWhiteboardUndoRedoAction(keyEvent.isShiftPressed)
                    keyEvent.isCtrlPressed && !keyEvent.isAltPressed && !keyEvent.isShiftPressed && keyEvent.key == Key.Y ->
                        handleWhiteboardUndoRedoAction(true)
                    else -> false
                }
            } else {
                false
            }
        }
    ) {
        LaunchedEffect(window, focusRequestToken, isWindowVisible) {
            if (focusRequestToken == 0 || !isWindowVisible) return@LaunchedEffect
            SwingUtilities.invokeLater {
                window.extendedState = window.extendedState and java.awt.Frame.ICONIFIED.inv()
                window.toFront()
                window.requestFocus()
            }
        }
        window.minimumSize = Dimension(960, 640)

        val activePalette = remember(settings.themePreset, settings.themeMode) {
            resolveBoardBuddyPalette(settings.themePreset, settings.themeMode)
        }
        val workspaceArgb = activePalette.workspaceBg.toArgb()
        val captionArgb = activePalette.railBg.toArgb()

        LaunchedEffect(window, isWindowVisible, activePalette.isDark, captionArgb, workspaceArgb) {
            runCatching {
                window.background = java.awt.Color(
                    (workspaceArgb ushr 16) and 0xFF,
                    (workspaceArgb ushr 8) and 0xFF,
                    workspaceArgb and 0xFF
                )
            }
            if (!isWindowVisible || !WindowsTitleBarStyler.isSupported()) return@LaunchedEffect
            for (attempt in 0 until 15) {
                if (WindowsTitleBarStyler.apply(window, activePalette.isDark, captionArgb)) {
                    break
                }
                delay(20L)
            }
        }

        DisposableEffect(window, activePalette.isDark, captionArgb) {
            val reapply: () -> Unit = {
                SwingUtilities.invokeLater {
                    WindowsTitleBarStyler.apply(window, activePalette.isDark, captionArgb)
                }
            }
            val componentListener = object : ComponentAdapter() {
                override fun componentShown(e: ComponentEvent?) {
                    reapply()
                }
            }
            val windowListener = object : WindowAdapter() {
                override fun windowOpened(e: WindowEvent?) {
                    reapply()
                }
            }
            window.addComponentListener(componentListener)
            window.addWindowListener(windowListener)
            onDispose {
                window.removeComponentListener(componentListener)
                window.removeWindowListener(windowListener)
            }
        }

        if (repositories != null) {
            key(databaseGeneration) {
                BoardBuddyApp(
                    repositories = repositories,
                    platformCapabilities = platformCapabilities,
                    initialSettings = lastKnownSettings,
                    onSendTestNotification = {
                        if (traySupported) {
                            trayState.sendNotification(
                                Notification(
                                    title = "BoardBuddy Test Reminder",
                                    message = "Offline Windows notifications are ready.",
                                    type = Notification.Type.Info
                                )
                            )
                            "Test notification sent"
                        } else {
                            "System Tray notifications are unavailable on this session."
                        }
                    },
                    initialBannerMessage = pendingPostRestoreMessage,
                    onConsumeInitialBannerMessage = { pendingPostRestoreMessage = null },
                    onRegisterShortcuts = { toggleSearch, handleEsc, handleWbUndoRedo ->
                        toggleQuickSearchAction = toggleSearch
                        handleEscapeAction = handleEsc
                        handleWhiteboardUndoRedoAction = handleWbUndoRedo
                    },
                    onToggleWindowsStartup = { enabled ->
                        withContext(Dispatchers.IO) {
                            WindowsStartupManager.setLaunchMinimizedOnStartup(enabled)
                        }
                    },
                    onExportBackup = { outputZipPath ->
                        if (isSmokeTest) {
                            BackupExportResult.Failure("Export is disabled in smoke-test mode.")
                        } else {
                            backgroundScope.async {
                                backupLifecycleMutex.withLock {
                                    val result = dbWriteMutex.withLock {
                                        BackupService.exportBackup(
                                            dbPath = AppPaths.databasePath(),
                                            attachmentsDir = AppPaths.attachmentsDir,
                                            outputZipPath = outputZipPath
                                        )
                                    }
                                    if (result is BackupExportResult.Success) {
                                        repositories.settings.recordBackupTimestamp(PlatformUtil.currentTimeMillis())
                                    }
                                    result
                                }
                            }.await()
                        }
                    },
                    onRestoreBackup = { zipPath ->
                        if (isSmokeTest) {
                            BackupRestoreResult.Failure("Restore is disabled in smoke-test mode.")
                        } else {
                            backgroundScope.async {
                                backupLifecycleMutex.withLock {
                                    var driverWasClosed = false
                                    val result = dbWriteMutex.withLock {
                                        BackupService.restoreBackup(
                                            zipPath = zipPath,
                                            dbPath = AppPaths.databasePath(),
                                            attachmentsDir = AppPaths.attachmentsDir,
                                            backupsDir = AppPaths.backupsDir,
                                            closeActiveDriver = {
                                                withContext(NonCancellable + Dispatchers.Main) {
                                                    driverWasClosed = true
                                                    val old = activeDriver
                                                    activeDriver = null
                                                    delay(50L)
                                                    old?.close()
                                                }
                                            },
                                            reopenDriver = {
                                                val newDriver = DatabaseDriverFactory().createDriver(dbPath = AppPaths.databasePath())
                                                withContext(NonCancellable + Dispatchers.Main) {
                                                    activeDriver = newDriver
                                                    databaseGeneration++
                                                }
                                            }
                                        )
                                    }
                                    withContext(NonCancellable + Dispatchers.Main) {
                                        when (result) {
                                            is BackupRestoreResult.Success -> {
                                                pendingPostRestoreMessage =
                                                    "Backup restored cleanly (${result.restoredAttachmentCount} attachment(s))."
                                            }
                                            is BackupRestoreResult.Failure -> {
                                                if (driverWasClosed) {
                                                    pendingPostRestoreMessage =
                                                        "Backup restore failed: ${result.reason}"
                                                }
                                            }
                                        }
                                    }
                                    result
                                }
                            }.await()
                        }
                    }
                )
            }
        } else {
            BoardBuddyTheme(
                themeMode = settings.themeMode,
                themePreset = settings.themePreset
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BoardBuddyColors.WorkspaceBg
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Restoring BoardBuddy backup...")
                    }
                }
            }
        }

        if (isSmokeTest) {
            LaunchedEffect(Unit) {
                delay(1000L)
                println("BOARDBUDDY_SMOKE_TEST_OK")
                closeAndQuit()
            }
        }
    }
}
