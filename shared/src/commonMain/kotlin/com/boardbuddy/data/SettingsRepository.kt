package com.boardbuddy.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.boardbuddy.db.App_setting
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AppSettingKeys
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Persistence contract for offline app settings and fired reminder deduplication keys.
 */
interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun getSettings(): AppSettings
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings
    suspend fun setRemindersMuted(muted: Boolean)
    suspend fun recordBackupTimestamp(epochMillis: Long)
    suspend fun getFiredReminderKeys(): Set<String>
    suspend fun recordFiredReminderKeys(keys: Set<String>)
}

class SqlDelightSettingsRepository(
    private val database: BoardBuddyDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val writeMutex: Mutex = Mutex()
) : SettingsRepository {

    private val queries = database.boardBuddyQueries

    override fun observeSettings(): Flow<AppSettings> {
        return queries.selectAllSettings()
            .asFlow()
            .mapToList(ioDispatcher)
            .map(::rowsToSettings)
            .distinctUntilChanged()
    }

    override suspend fun getSettings(): AppSettings = withContext(ioDispatcher) {
        rowsToSettings(queries.selectAllSettings().executeAsList())
    }

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings =
        withContext(ioDispatcher) {
            writeMutex.withLock {
                database.transactionWithResult {
                    val current = rowsToSettings(queries.selectAllSettings().executeAsList())
                    val updated = transform(current)
                    persistSettings(updated)
                    updated
                }
            }
        }

    override suspend fun setRemindersMuted(muted: Boolean) {
        updateSettings { it.copy(remindersMuted = muted) }
    }

    override suspend fun recordBackupTimestamp(epochMillis: Long) {
        updateSettings { it.copy(lastBackupEpochMillis = epochMillis) }
    }

    override suspend fun getFiredReminderKeys(): Set<String> = withContext(ioDispatcher) {
        val raw = queries.selectSetting(AppSettingKeys.FIRED_REMINDER_KEYS).executeAsOneOrNull()
        raw?.split('\n')?.filter { it.isNotBlank() }?.toSet().orEmpty()
    }

    override suspend fun recordFiredReminderKeys(keys: Set<String>) {
        if (keys.isEmpty()) return
        withContext(ioDispatcher) {
            writeMutex.withLock {
                database.transaction {
                    val existingRaw = queries.selectSetting(AppSettingKeys.FIRED_REMINDER_KEYS).executeAsOneOrNull()
                    val merged = LinkedHashSet<String>()
                    existingRaw?.split('\n')?.filterTo(merged) { it.isNotBlank() }
                    merged.addAll(keys.filter { it.isNotBlank() })
                    val capped = if (merged.size > MAX_FIRED_KEYS) {
                        merged.toList().takeLast(MAX_FIRED_KEYS)
                    } else {
                        merged.toList()
                    }
                    queries.upsertSetting(
                        key = AppSettingKeys.FIRED_REMINDER_KEYS,
                        value_ = capped.joinToString("\n")
                    )
                }
            }
        }
    }

    private fun persistSettings(settings: AppSettings) {
        queries.upsertSetting(
            AppSettingKeys.DEFAULT_CLASS_REMINDER_MINUTES,
            settings.defaultClassReminderMinutes.coerceAtLeast(0).toString()
        )
        val offsetsCsv = AssignmentEngine.formatReminderOffsetsCsv(settings.defaultAssignmentReminderOffsets)
            ?: "1440,60"
        queries.upsertSetting(AppSettingKeys.DEFAULT_ASSIGNMENT_REMINDER_OFFSETS, offsetsCsv)
        queries.upsertSetting(AppSettingKeys.REMINDERS_MUTED, settings.remindersMuted.toString())
        queries.upsertSetting(AppSettingKeys.MINIMIZE_TO_TRAY_ON_CLOSE, settings.minimizeToTrayOnClose.toString())
        queries.upsertSetting(AppSettingKeys.LAUNCH_MINIMIZED_ON_STARTUP, settings.launchMinimizedOnStartup.toString())
        if (settings.lastBackupEpochMillis != null) {
            queries.upsertSetting(AppSettingKeys.LAST_BACKUP_EPOCH_MILLIS, settings.lastBackupEpochMillis.toString())
        } else {
            queries.deleteSetting(AppSettingKeys.LAST_BACKUP_EPOCH_MILLIS)
        }
        queries.upsertSetting(AppSettingKeys.THEME_MODE, settings.themeMode.storageKey)
        queries.upsertSetting(AppSettingKeys.THEME_PRESET, settings.themePreset.storageKey)
    }

    private fun rowsToSettings(rows: List<App_setting>): AppSettings {
        val map = rows.associate { it.key to it.value_ }
        val defaults = AppSettings()
        return AppSettings(
            defaultClassReminderMinutes = map[AppSettingKeys.DEFAULT_CLASS_REMINDER_MINUTES]
                ?.toIntOrNull()?.coerceAtLeast(0) ?: defaults.defaultClassReminderMinutes,
            defaultAssignmentReminderOffsets = AssignmentEngine.parseReminderOffsetsCsv(
                map[AppSettingKeys.DEFAULT_ASSIGNMENT_REMINDER_OFFSETS]
            ) ?: defaults.defaultAssignmentReminderOffsets,
            remindersMuted = map[AppSettingKeys.REMINDERS_MUTED]?.toBooleanStrictOrNull()
                ?: defaults.remindersMuted,
            minimizeToTrayOnClose = map[AppSettingKeys.MINIMIZE_TO_TRAY_ON_CLOSE]?.toBooleanStrictOrNull()
                ?: defaults.minimizeToTrayOnClose,
            launchMinimizedOnStartup = map[AppSettingKeys.LAUNCH_MINIMIZED_ON_STARTUP]?.toBooleanStrictOrNull()
                ?: defaults.launchMinimizedOnStartup,
            lastBackupEpochMillis = map[AppSettingKeys.LAST_BACKUP_EPOCH_MILLIS]?.toLongOrNull(),
            themeMode = ThemeMode.fromStorageKey(map[AppSettingKeys.THEME_MODE]),
            themePreset = ThemePreset.fromStorageKey(map[AppSettingKeys.THEME_PRESET])
        )
    }

    companion object {
        const val MAX_FIRED_KEYS = 250
    }
}
