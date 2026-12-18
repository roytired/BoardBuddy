package com.boardbuddy.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import kotlinx.datetime.LocalDate

/**
 * Resolves platform-specific local storage directories for BoardBuddy.
 */
expect object AppPaths {
    val rootDir: String
    val dataDir: String
    val attachmentsDir: String
    val backupsDir: String
    fun databasePath(): String
    fun ensureDirectories()
}

/**
 * Creates a configured SQLite driver, initializing or migrating the schema when needed.
 */
expect class DatabaseDriverFactory() {
    fun createDriver(dbPath: String? = null): SqlDriver
}

/**
 * Cross-platform identity and clock helpers.
 */
expect object PlatformUtil {
    fun generateUuid(): String
    fun currentTimeMillis(): Long
    fun todayLocalDate(): LocalDate
    fun currentMinuteOfDay(): Int
    fun currentDateAndMinute(): Pair<LocalDate, Int>
}

/**
 * Intercepts system/predictive Back gestures on mobile targets (no-op on Desktop JVM).
 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
