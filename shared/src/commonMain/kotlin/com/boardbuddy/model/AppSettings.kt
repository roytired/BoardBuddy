package com.boardbuddy.model

/**
 * Keys persisted in the SQLite `app_setting` table.
 */
object AppSettingKeys {
    const val DEFAULT_CLASS_REMINDER_MINUTES = "default_class_reminder_minutes"
    const val DEFAULT_ASSIGNMENT_REMINDER_OFFSETS = "default_assignment_reminder_offsets_csv"
    const val REMINDERS_MUTED = "reminders_muted"
    const val MINIMIZE_TO_TRAY_ON_CLOSE = "minimize_to_tray_on_close"
    const val LAUNCH_MINIMIZED_ON_STARTUP = "launch_minimized_on_startup"
    const val LAST_BACKUP_EPOCH_MILLIS = "last_backup_epoch_millis"
    const val FIRED_REMINDER_KEYS = "fired_reminder_keys"
    const val THEME_MODE = "theme_mode"
    const val THEME_PRESET = "theme_preset"
}

/**
 * User-configurable offline preferences stored in SQLite.
 */
data class AppSettings(
    val defaultClassReminderMinutes: Int = 15,
    val defaultAssignmentReminderOffsets: List<Int> = listOf(1440, 60),
    val remindersMuted: Boolean = false,
    val minimizeToTrayOnClose: Boolean = true,
    val launchMinimizedOnStartup: Boolean = false,
    val lastBackupEpochMillis: Long? = null,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val themePreset: ThemePreset = ThemePreset.SLATE
)
