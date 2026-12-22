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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.resolveBoardBuddyPalette

@Composable
internal fun SettingToggleRow(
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
internal fun AndroidNotificationStatusRow(
    isCompact: Boolean,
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

    val actionButton: @Composable () -> Unit = {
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

    if (isCompact) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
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
            actionButton()
        }
    } else {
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
            actionButton()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSettingsCard(
    isCompact: Boolean,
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
            modifier = Modifier.padding(if (isCompact) 18.dp else 22.dp),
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

            if (isCompact) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "Also toggleable anytime via the Sun/Moon button in the navigation bar.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
            } else {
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
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Color Preset", style = MaterialTheme.typography.labelLarge)
                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemePreset.entries.chunked(2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    ThemePresetSwatchCard(
                                        preset = preset,
                                        themeMode = themeMode,
                                        selected = themePreset == preset,
                                        onClick = { onSelectPreset(preset) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPresets.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            ThemePresetSwatchCard(
                                preset = preset,
                                themeMode = themeMode,
                                selected = themePreset == preset,
                                onClick = { onSelectPreset(preset) },
                                modifier = Modifier.width(196.dp)
                            )
                        }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = resolveBoardBuddyPalette(preset, themeMode)
    val borderColor = if (selected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.BorderSubtle
    val cardBg = if (selected) BoardBuddyColors.BrandPrimarySoft.copy(alpha = 0.45f) else BoardBuddyColors.SurfaceMuted

    Surface(
        modifier = modifier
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
