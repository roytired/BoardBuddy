package com.boardbuddy.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.boardbuddy.data.SqlDelightAssignmentRepository
import com.boardbuddy.data.SqlDelightAttachmentRepository
import com.boardbuddy.data.SqlDelightNoteRepository
import com.boardbuddy.data.SqlDelightScheduleRepository
import com.boardbuddy.data.SqlDelightSettingsRepository
import com.boardbuddy.data.SqlDelightSubjectRepository
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.BoardBuddyApp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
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
import java.nio.file.Files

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
    val subjectRepository = remember(database, dbWriteMutex) {
        database?.let { SqlDelightSubjectRepository(it, writeMutex = dbWriteMutex) }
    }
    val scheduleRepository = remember(database, dbWriteMutex) {
        database?.let { SqlDelightScheduleRepository(it, writeMutex = dbWriteMutex) }
    }
    val assignmentRepository = remember(database, dbWriteMutex) {
        database?.let { SqlDelightAssignmentRepository(it, writeMutex = dbWriteMutex) }
    }
    val noteRepository = remember(database, dbWriteMutex) {
        database?.let { SqlDelightNoteRepository(it, writeMutex = dbWriteMutex) }
    }
    val attachmentRepository = remember(database, dbWriteMutex) {
        val attachmentsDir = smokeTestAttachmentsDir?.absolutePath ?: AppPaths.attachmentsDir
        database?.let { SqlDelightAttachmentRepository(it, attachmentsDir, writeMutex = dbWriteMutex) }
    }
    val settingsRepository = remember(database, dbWriteMutex) {
        database?.let { SqlDelightSettingsRepository(it, writeMutex = dbWriteMutex) }
    }

    var lastKnownSettings by remember { mutableStateOf(AppSettings()) }
    val observedSettings by remember(settingsRepository) {
        settingsRepository?.observeSettings() ?: flowOf(lastKnownSettings)
    }.collectAsState(initial = lastKnownSettings)
    LaunchedEffect(settingsRepository, observedSettings) {
        if (settingsRepository != null) {
            lastKnownSettings = observedSettings
        }
    }
    val settings = if (settingsRepository != null) observedSettings else lastKnownSettings

    val traySupported = remember { !isSmokeTest && isTraySupported }
    val trayState = rememberTrayState()
    var isWindowVisible by remember { mutableStateOf(!startMinimized || !traySupported) }
    var awtWindowRef by remember { mutableStateOf<java.awt.Window?>(null) }
    var pendingPostRestoreMessage by remember { mutableStateOf<String?>(null) }
    var toggleQuickSearchAction by remember { mutableStateOf<() -> Unit>({}) }
    var handleEscapeAction by remember { mutableStateOf<() -> Boolean>({ false }) }
    var handleWhiteboardUndoRedoAction by remember { mutableStateOf<(Boolean) -> Boolean>({ false }) }

    fun showAndFocusWindow() {
        isWindowVisible = true
        windowState.isMinimized = false
        (awtWindowRef as? java.awt.Frame)?.let { frame ->
            frame.extendedState = frame.extendedState and java.awt.Frame.ICONIFIED.inv()
        }
        awtWindowRef?.toFront()
        awtWindowRef?.requestFocus()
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
                        val repo = settingsRepository ?: return@Item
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
    if (!isSmokeTest) {
        LaunchedEffect(databaseGeneration, settingsRepository, traySupported) {
            val subjRepo = subjectRepository ?: return@LaunchedEffect
            val schedRepo = scheduleRepository ?: return@LaunchedEffect
            val asgRepo = assignmentRepository ?: return@LaunchedEffect
            val setRepo = settingsRepository ?: return@LaunchedEffect

            delay(500L)
            var previousAbsMinute: Long? = null
            while (isActive) {
                try {
                    val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()
                    val nowAbs = ReminderEngine.epochDayMinute(nowDate, nowMinute)
                    val dynamicLookback = previousAbsMinute?.let { prev ->
                        val delta = (nowAbs - prev).toInt()
                        if (delta in 6..65) (delta + 2).coerceAtMost(65) else 5
                    } ?: 5
                    previousAbsMinute = nowAbs

                    val currentSettings = setRepo.getSettings()
                    if (!currentSettings.remindersMuted) {
                        val subjectsById = subjRepo.observeSubjectsWithStats().first()
                            .map { it.subject }
                            .associateBy { it.id }
                        val blocks = schedRepo.observeAllBlocks().first()
                        val overrides = schedRepo.observeAllOverrides().first()
                        val assignments = asgRepo.observeAllAssignments().first()
                        val fired = setRepo.getFiredReminderKeys()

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
                            val dispatchedKeys = if (traySupported) {
                                val keys = mutableSetOf<String>()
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
                                keys
                            } else {
                                due.map { it.dedupKey }.toSet()
                            }
                            if (dispatchedKeys.isNotEmpty()) {
                                setRepo.recordFiredReminderKeys(dispatchedKeys)
                            }
                        }
                    }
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
        SideEffect {
            awtWindowRef = window
        }
        window.minimumSize = Dimension(960, 640)

        if (subjectRepository != null &&
            scheduleRepository != null &&
            assignmentRepository != null &&
            noteRepository != null &&
            attachmentRepository != null &&
            settingsRepository != null
        ) {
            key(databaseGeneration) {
                BoardBuddyApp(
                    subjectRepository = subjectRepository,
                    scheduleRepository = scheduleRepository,
                    assignmentRepository = assignmentRepository,
                    noteRepository = noteRepository,
                    attachmentRepository = attachmentRepository,
                    settingsRepository = settingsRepository,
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
                                        settingsRepository.recordBackupTimestamp(PlatformUtil.currentTimeMillis())
                                    }
                                    result
                                }
                            }.await()
                        }
                    },
                    onRestoreBackup = { zipPath ->
                        if (isSmokeTest) {
                            com.boardbuddy.model.BackupRestoreResult.Failure("Restore is disabled in smoke-test mode.")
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
                                            is com.boardbuddy.model.BackupRestoreResult.Success -> {
                                                pendingPostRestoreMessage =
                                                    "Backup restored cleanly (${result.restoredAttachmentCount} attachment(s))."
                                            }
                                            is com.boardbuddy.model.BackupRestoreResult.Failure -> {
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
