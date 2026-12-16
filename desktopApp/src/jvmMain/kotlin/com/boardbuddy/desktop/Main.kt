package com.boardbuddy.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.boardbuddy.model.DesktopCapabilities
import com.boardbuddy.model.ReminderEngine
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.DatabaseDriverFactory
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.BoardBuddyApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.nio.file.Files

fun main(args: Array<String>) = application {
    val isSmokeTest = args.contains("--smoke-test")
    val startMinimized = !isSmokeTest && args.contains("--start-minimized")
    val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
    val appScope = rememberCoroutineScope()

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
    val subjectRepository = remember(database) {
        database?.let(::SqlDelightSubjectRepository)
    }
    val scheduleRepository = remember(database) {
        database?.let(::SqlDelightScheduleRepository)
    }
    val assignmentRepository = remember(database) {
        database?.let(::SqlDelightAssignmentRepository)
    }
    val noteRepository = remember(database) {
        database?.let(::SqlDelightNoteRepository)
    }
    val attachmentRepository = remember(database) {
        val attachmentsDir = smokeTestAttachmentsDir?.absolutePath ?: AppPaths.attachmentsDir
        database?.let { SqlDelightAttachmentRepository(it, attachmentsDir) }
    }
    val settingsRepository = remember(database) {
        database?.let(::SqlDelightSettingsRepository)
    }

    val settings by remember(settingsRepository) {
        settingsRepository?.observeSettings() ?: flowOf(AppSettings())
    }.collectAsState(initial = AppSettings())

    val traySupported = remember { !isSmokeTest && isTraySupported }
    val trayState = rememberTrayState()
    var isWindowVisible by remember { mutableStateOf(!startMinimized || !traySupported) }

    val desktopCapabilities = remember(traySupported) {
        DesktopCapabilities(
            isTraySupported = traySupported,
            isStartupToggleSupported = WindowsStartupManager.isStartupToggleSupported(),
            startupToggleUnsupportedReason = WindowsStartupManager.unsupportedReason()
        )
    }

    fun closeAndQuit() {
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
            onAction = { isWindowVisible = true },
            menu = {
                Item("Open BoardBuddy", onClick = { isWindowVisible = true })
                Item(
                    if (settings.remindersMuted) "Resume Reminders" else "Mute Reminders",
                    onClick = {
                        val repo = settingsRepository ?: return@Item
                        appScope.launch {
                            repo.setRemindersMuted(!settings.remindersMuted)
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

            while (isActive) {
                runCatching {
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
                            today = PlatformUtil.todayLocalDate(),
                            currentMinute = PlatformUtil.currentMinuteOfDay(),
                            firedKeys = fired
                        )

                        if (due.isNotEmpty()) {
                            if (traySupported) {
                                due.forEach { reminder ->
                                    trayState.sendNotification(
                                        Notification(
                                            title = reminder.title,
                                            message = reminder.message,
                                            type = Notification.Type.Info
                                        )
                                    )
                                }
                            }
                            setRepo.recordFiredReminderKeys(due.map { it.dedupKey }.toSet())
                        }
                    }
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
        state = windowState
    ) {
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
                    desktopCapabilities = desktopCapabilities,
                    onSendTestNotification = {
                        if (traySupported) {
                            trayState.sendNotification(
                                Notification(
                                    title = "BoardBuddy Test Reminder",
                                    message = "Offline Windows notifications are ready.",
                                    type = Notification.Type.Info
                                )
                            )
                        }
                    },
                    onToggleWindowsStartup = { enabled ->
                        WindowsStartupManager.setLaunchMinimizedOnStartup(enabled)
                    },
                    onExportBackup = { outputZipPath ->
                        if (isSmokeTest) {
                            BackupExportResult.Failure("Export is disabled in smoke-test mode.")
                        } else {
                            val result = BackupService.exportBackup(
                                dbPath = AppPaths.databasePath(),
                                attachmentsDir = AppPaths.attachmentsDir,
                                outputZipPath = outputZipPath
                            )
                            if (result is BackupExportResult.Success) {
                                settingsRepository.recordBackupTimestamp(PlatformUtil.currentTimeMillis())
                            }
                            result
                        }
                    },
                    onRestoreBackup = { zipPath ->
                        if (isSmokeTest) {
                            com.boardbuddy.model.BackupRestoreResult.Failure("Restore is disabled in smoke-test mode.")
                        } else {
                            BackupService.restoreBackup(
                                zipPath = zipPath,
                                dbPath = AppPaths.databasePath(),
                                attachmentsDir = AppPaths.attachmentsDir,
                                backupsDir = AppPaths.backupsDir,
                                closeActiveDriver = {
                                    withContext(Dispatchers.Main) {
                                        activeDriver?.close()
                                        activeDriver = null
                                    }
                                },
                                reopenDriver = {
                                    withContext(Dispatchers.Main) {
                                        activeDriver = DatabaseDriverFactory().createDriver(dbPath = AppPaths.databasePath())
                                        databaseGeneration++
                                    }
                                }
                            )
                        }
                    }
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Restoring BoardBuddy backup...")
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
