package com.boardbuddy.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.AttachmentConstants
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Offline Settings workspace for reminder defaults, Windows System Tray & startup behavior,
 * local storage inspection, and `.boardbuddy` ZIP export / Replace Restore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    platformCapabilities: PlatformCapabilities,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleWindowsStartup: suspend (Boolean) -> Result<Unit>,
    onSendTestNotification: () -> Unit,
    onExportBackup: suspend (String) -> BackupExportResult,
    onRestoreBackup: suspend (String) -> BackupRestoreResult,
    onRequestNotificationPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val windowSize = LocalBoardBuddyWindowSize.current
    val isCompact = windowSize == BoardBuddyWindowSize.COMPACT
    val coroutineScope = rememberCoroutineScope()
    var backupBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // isError to message
    var startupError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var isStartupBusy by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = if (isCompact) 16.dp else 32.dp,
                vertical = if (isCompact) 16.dp else 26.dp
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (platformCapabilities.showDesktopTrayCard) {
                    "Customize appearance, configure offline reminders, Windows System Tray behavior, and portable .boardbuddy backups."
                } else {
                    "Customize appearance, configure offline reminders, and manage portable .boardbuddy backups."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        // 0. Appearance & Theme Card
        AppearanceSettingsCard(
            isCompact = isCompact,
            themeMode = settings.themeMode,
            themePreset = settings.themePreset,
            onSelectMode = { mode ->
                onUpdateSettings { it.copy(themeMode = mode) }
            },
            onSelectPreset = { preset ->
                onUpdateSettings { it.copy(themePreset = preset) }
            }
        )

        // 1. Offline Reminders Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(if (isCompact) 18.dp else 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.Bell,
                                contentDescription = null,
                                tint = BoardBuddyColors.BrandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offline Reminders", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (platformCapabilities.showDesktopTrayCard) {
                                        "Local Windows notifications for classes and deadlines (no internet required)."
                                    } else {
                                        "Local device notifications for classes and deadlines (no internet required)."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSendTestNotification,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Send Test Notification")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.Bell,
                                contentDescription = null,
                                tint = BoardBuddyColors.BrandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text("Offline Reminders", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (platformCapabilities.showDesktopTrayCard) {
                                        "Local Windows notifications for classes and deadlines (no internet required)."
                                    } else {
                                        "Local device notifications for classes and deadlines (no internet required)."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        OutlinedButton(
                            onClick = onSendTestNotification,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Send Test Notification")
                        }
                    }
                }

                if (platformCapabilities.showAndroidNotificationCard &&
                    platformCapabilities.notificationPermissionStatus != NotificationPermissionStatus.NOT_APPLICABLE
                ) {
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    AndroidNotificationStatusRow(
                        isCompact = isCompact,
                        status = platformCapabilities.notificationPermissionStatus,
                        onRequestPermission = onRequestNotificationPermission,
                        onOpenSettings = onOpenNotificationSettings
                    )
                }

                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                SettingToggleRow(
                    title = "Mute All Reminders",
                    subtitle = "Temporarily pause all class and assignment notifications.",
                    checked = settings.remindersMuted,
                    enabled = true,
                    onCheckedChange = { muted ->
                        onUpdateSettings { it.copy(remindersMuted = muted) }
                    }
                )

                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Default Class Reminder Lead Time", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 30, 60).forEach { mins ->
                            val label = if (mins == 60) "1 hour before" else "$mins min before"
                            FilterChip(
                                selected = settings.defaultClassReminderMinutes == mins,
                                onClick = {
                                    onUpdateSettings { it.copy(defaultClassReminderMinutes = mins) }
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Default Assignment Deadline Reminders", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            "1 day + 1 hour before" to listOf(1440, 60),
                            "3 days + 1 day + 1 hour" to listOf(4320, 1440, 60),
                            "1 day before" to listOf(1440),
                            "1 hour before" to listOf(60),
                            "At due time" to listOf(0)
                        )
                        presets.forEach { (label, offsets) ->
                            FilterChip(
                                selected = settings.defaultAssignmentReminderOffsets == offsets,
                                onClick = {
                                    onUpdateSettings { it.copy(defaultAssignmentReminderOffsets = offsets) }
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Windows System Tray & Startup Card
        if (platformCapabilities.showDesktopTrayCard) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Windows Desktop & System Tray", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                SettingToggleRow(
                    title = "Minimize to System Tray when closing window",
                    subtitle = if (platformCapabilities.isTraySupported) {
                        "Clicking X hides BoardBuddy to the Windows System Tray so reminders keep running. Use Tray -> Quit to exit completely."
                    } else {
                        "System Tray is unavailable on this desktop session."
                    },
                    checked = settings.minimizeToTrayOnClose && platformCapabilities.isTraySupported,
                    enabled = platformCapabilities.isTraySupported,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(minimizeToTrayOnClose = enabled) }
                    }
                )

                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                SettingToggleRow(
                    title = "Launch minimized on Windows startup",
                    subtitle = platformCapabilities.startupToggleUnsupportedReason
                        ?: "Starts BoardBuddy quietly in the Windows System Tray when you sign in.",
                    checked = settings.launchMinimizedOnStartup && platformCapabilities.isStartupToggleSupported,
                    enabled = platformCapabilities.isStartupToggleSupported && !isStartupBusy,
                    onCheckedChange = { enabled ->
                        if (isStartupBusy) return@SettingToggleRow
                        isStartupBusy = true
                        coroutineScope.launch {
                            try {
                                val result = onToggleWindowsStartup(enabled)
                                result.onSuccess {
                                    startupError = null
                                    onUpdateSettings { it.copy(launchMinimizedOnStartup = enabled) }
                                }.onFailure { err ->
                                    startupError = err.message ?: "Failed to update Windows startup preference."
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (t: Throwable) {
                                startupError = t.message ?: "Failed to update Windows startup preference."
                            } finally {
                                isStartupBusy = false
                            }
                        }
                    }
                )

                startupError?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BoardBuddyColors.DangerSoft,
                        border = BorderStroke(1.dp, BoardBuddyColors.Danger.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = msg,
                                color = BoardBuddyColors.Danger,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { startupError = null }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
        }

        // 3. Backup & Restore (.boardbuddy) Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Data & Portable Backup (.boardbuddy)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Export a single .boardbuddy ZIP containing your SQLite database and saved attachments for safekeeping or moving across Windows and Android.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (platformCapabilities.supportsOpenFolder) {
                        Spacer(modifier = Modifier.width(12.dp))
                        OutlinedButton(
                            onClick = {
                                if (!PlatformFiles.openDirectoryInExplorer(AppPaths.rootDir)) {
                                    backupBanner = true to "Could not open ${AppPaths.rootDir} in Explorer."
                                }
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Data Folder")
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BoardBuddyColors.SurfaceMuted,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (platformCapabilities.supportsOpenFolder) {
                            Text("Storage Root: ${AppPaths.rootDir}", style = MaterialTheme.typography.bodyMedium)
                            Text("Safety Snapshots: ${AppPaths.backupsDir}", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text("Storage: Private offline app storage", style = MaterialTheme.typography.bodyMedium)
                            Text("Safety Snapshots: Saved automatically before any restore", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = if (settings.lastBackupEpochMillis != null) {
                                "Last Backup: Saved locally"
                            } else {
                                "Last Backup: Never exported yet"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = BoardBuddyColors.TextPrimary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isBackupBusy,
                        onClick = {
                            if (isBackupBusy) return@Button
                            isBackupBusy = true
                            coroutineScope.launch {
                                try {
                                    val today = PlatformUtil.todayLocalDate()
                                    val targetPath = PlatformFiles.pickBackupExportPath("BoardBuddy-$today.boardbuddy")
                                        ?: return@launch
                                    val res = onExportBackup(targetPath)
                                    backupBanner = when (res) {
                                        is BackupExportResult.Success -> {
                                            val displayTarget = if (res.outputPath.startsWith("content://", ignoreCase = true)) {
                                                withContext(Dispatchers.IO) {
                                                    PlatformFiles.displayNameForPath(res.outputPath)
                                                }
                                            } else {
                                                res.outputPath
                                            }
                                            false to "Exported backup (${AttachmentConstants.formatFileSize(res.sizeBytes)}, ${res.attachmentCount} file(s)) to $displayTarget"
                                        }
                                        is BackupExportResult.Failure -> true to "Export failed: ${res.reason}"
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    backupBanner = true to "Export failed: ${t.message ?: "Unexpected error"}"
                                } finally {
                                    isBackupBusy = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        )
                    ) {
                        Text("Export .boardbuddy Backup", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        enabled = !isBackupBusy,
                        onClick = {
                            if (isBackupBusy) return@OutlinedButton
                            isBackupBusy = true
                            coroutineScope.launch {
                                try {
                                    val selected = PlatformFiles.pickBackupImportPath() ?: return@launch
                                    val displayName = if (selected.startsWith("content://", ignoreCase = true)) {
                                        withContext(Dispatchers.IO) {
                                            PlatformFiles.displayNameForPath(selected)
                                        }
                                    } else {
                                        selected
                                    }
                                    pendingRestoreTarget = selected to displayName
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    backupBanner = true to "Could not open backup picker: ${t.message ?: "Unexpected error"}"
                                } finally {
                                    isBackupBusy = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Import & Restore Backup")
                    }
                }

                backupBanner?.let { (isError, msg) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isError) BoardBuddyColors.DangerSoft else BoardBuddyColors.SuccessSoft,
                        border = BorderStroke(
                            1.dp,
                            if (isError) BoardBuddyColors.Danger.copy(alpha = 0.4f)
                            else BoardBuddyColors.Success.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = msg,
                                color = if (isError) BoardBuddyColors.Danger else BoardBuddyColors.Success,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { backupBanner = null }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "99% vibecoded - roy",
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.sp,
                color = BoardBuddyColors.TextMuted.copy(alpha = 0.32f)
            )
        }
    }

    pendingRestoreTarget?.let { (zipPath, displayZipName) ->
        AlertDialog(
            onDismissRequest = { pendingRestoreTarget = null },
            title = { Text("Restore from .boardbuddy backup?") },
            text = {
                Text(
                    "Replace Restore will replace your current subjects, schedule, deadlines, notes, and saved files with the contents of:\n$displayZipName\n\nBoardBuddy will automatically save a pre-restore safety snapshot to your backups folder first.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isBackupBusy) return@Button
                        pendingRestoreTarget = null
                        isBackupBusy = true
                        coroutineScope.launch {
                            try {
                                val res = onRestoreBackup(zipPath)
                                backupBanner = when (res) {
                                    is BackupRestoreResult.Success -> false to if (platformCapabilities.supportsOpenFolder) {
                                        "Restore complete (${res.restoredAttachmentCount} file(s) restored). Safety snapshot saved at ${res.safetyBackupPath ?: AppPaths.backupsDir}."
                                    } else {
                                        "Restore complete (${res.restoredAttachmentCount} file(s) restored). A safety snapshot was saved locally."
                                    }
                                    is BackupRestoreResult.Failure -> true to "Restore failed: ${res.reason}"
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (t: Throwable) {
                                backupBanner = true to "Restore failed: ${t.message ?: "Unexpected error"}"
                            } finally {
                                isBackupBusy = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BoardBuddyColors.Danger,
                        contentColor = BoardBuddyColors.OnDanger
                    )
                ) {
                    Text("Save Safety Snapshot & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
