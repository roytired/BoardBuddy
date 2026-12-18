package com.boardbuddy.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.AttachmentConstants
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import com.boardbuddy.platform.AppPaths
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.resolveBoardBuddyPalette
import kotlinx.coroutines.launch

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
    var pendingRestorePath by remember { mutableStateOf<String?>(null) }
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
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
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

                if (platformCapabilities.showAndroidNotificationCard &&
                    platformCapabilities.notificationPermissionStatus != NotificationPermissionStatus.NOT_APPLICABLE
                ) {
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    AndroidNotificationStatusRow(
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
                                            val displayTarget = if (res.outputPath.startsWith("content://")) {
                                                PlatformFiles.displayNameForPath(res.outputPath)
                                            } else {
                                                res.outputPath
                                            }
                                            false to "Exported backup (${AttachmentConstants.formatFileSize(res.sizeBytes)}, ${res.attachmentCount} file(s)) to $displayTarget"
                                        }
                                        is BackupExportResult.Failure -> true to "Export failed: ${res.reason}"
                                    }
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
                                    pendingRestorePath = selected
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

    pendingRestorePath?.let { zipPath ->
        val displayZipName = if (zipPath.startsWith("content://")) {
            PlatformFiles.displayNameForPath(zipPath)
        } else {
            zipPath
        }
        AlertDialog(
            onDismissRequest = { pendingRestorePath = null },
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
                        pendingRestorePath = null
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
                TextButton(onClick = { pendingRestorePath = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) BoardBuddyColors.TextPrimary else BoardBuddyColors.TextMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) BoardBuddyColors.TextSecondary else BoardBuddyColors.TextMuted
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                uncheckedThumbColor = BoardBuddyColors.TextSecondary,
                uncheckedBorderColor = BoardBuddyColors.BorderStrong,
                uncheckedTrackColor = BoardBuddyColors.SurfaceMuted
            )
        )
    }
}

@Composable
private fun AndroidNotificationStatusRow(
    status: NotificationPermissionStatus,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val (title, subtitle, buttonLabel) = when (status) {
        NotificationPermissionStatus.GRANTED -> Triple(
            "Device Notifications: Enabled",
            "Class and assignment reminders can be delivered locally.",
            "System Settings"
        )
        NotificationPermissionStatus.NEEDS_PERMISSION -> Triple(
            "Notification Permission Needed",
            "Allow BoardBuddy to post local reminders for upcoming classes and deadlines.",
            "Allow"
        )
        NotificationPermissionStatus.DISABLED_IN_SETTINGS -> Triple(
            "Notifications Disabled in Settings",
            "Turn on notifications in Android System Settings so reminders can appear.",
            "Open Settings"
        )
        NotificationPermissionStatus.NOT_APPLICABLE -> return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (status == NotificationPermissionStatus.GRANTED) {
                    BoardBuddyColors.TextPrimary
                } else {
                    BoardBuddyColors.Warning
                }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = BoardBuddyColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (status == NotificationPermissionStatus.NEEDS_PERMISSION) {
            Button(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.BrandPrimary,
                    contentColor = BoardBuddyColors.OnBrandPrimary
                )
            ) {
                Text(buttonLabel)
            }
        } else {
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsCard(
    themeMode: ThemeMode,
    themePreset: ThemePreset,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectPreset: (ThemePreset) -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.Palette,
                    contentDescription = null,
                    tint = BoardBuddyColors.BrandPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Switch between Light and Dark mode or pick a curated color preset with instant live preview.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "Also toggleable anytime via the Sun/Moon button in the navigation bar.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                selectedLabelColor = BoardBuddyColors.BrandPrimary
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Color Preset", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePreset.entries.forEach { preset ->
                        ThemePresetSwatchCard(
                            preset = preset,
                            themeMode = themeMode,
                            selected = themePreset == preset,
                            onClick = { onSelectPreset(preset) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetSwatchCard(
    preset: ThemePreset,
    themeMode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val preview = resolveBoardBuddyPalette(preset, themeMode)
    val borderColor = if (selected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.BorderSubtle
    val cardBg = if (selected) BoardBuddyColors.BrandPrimarySoft.copy(alpha = 0.45f) else BoardBuddyColors.SurfaceMuted

    Surface(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Miniature live layout swatch (rail + canvas + card + accent dots)
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = preview.workspaceBg,
                border = BorderStroke(1.dp, preview.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Mini rail
                    Column(
                        modifier = Modifier
                            .width(26.dp)
                            .fillMaxHeight()
                            .background(preview.railBg)
                            .padding(horizontal = 5.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(preview.railAccent)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(preview.railTextMuted.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .width(11.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(preview.railTextMuted.copy(alpha = 0.35f))
                        )
                    }

                    // Mini workspace card & accent dots
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = preview.surfaceCard,
                            border = BorderStroke(0.8.dp, preview.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(preview.brandPrimary)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .height(3.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(preview.textPrimary.copy(alpha = 0.78f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(30.dp)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(preview.textMuted.copy(alpha = 0.65f))
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(preview.brandPrimary))
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(preview.success))
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(preview.warning))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = BoardBuddyColors.TextPrimary
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(BoardBuddyColors.BrandPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Check,
                            contentDescription = "Selected preset",
                            tint = BoardBuddyColors.OnBrandPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Text(
                text = preset.subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = BoardBuddyColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
