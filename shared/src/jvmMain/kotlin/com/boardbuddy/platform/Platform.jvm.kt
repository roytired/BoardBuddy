package com.boardbuddy.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.boardbuddy.db.BoardBuddyDatabase
import java.io.File
import java.util.Properties

actual object AppPaths {
    private val resolvedRoot: File by lazy {
        val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
        if (localAppData != null) {
            File(localAppData, "BoardBuddy")
        } else {
            val userHome = System.getProperty("user.home")
            File(File(userHome, ".local/share"), "BoardBuddy")
        }
    }

    actual val rootDir: String
        get() = resolvedRoot.absolutePath

    actual val dataDir: String
        get() = File(resolvedRoot, "data").absolutePath

    actual val attachmentsDir: String
        get() = File(resolvedRoot, "attachments").absolutePath

    actual val backupsDir: String
        get() = File(resolvedRoot, "backups").absolutePath

    actual fun databasePath(): String = File(dataDir, "boardbuddy.db").absolutePath

    actual fun ensureDirectories() {
        File(dataDir).mkdirs()
        File(attachmentsDir).mkdirs()
        File(backupsDir).mkdirs()
    }
}

actual class DatabaseDriverFactory actual constructor() {
    actual fun createDriver(dbPath: String?): SqlDriver {
        val url = if (dbPath == null) {
            JdbcSqliteDriver.IN_MEMORY
        } else {
            File(dbPath).parentFile?.mkdirs()
            "jdbc:sqlite:$dbPath"
        }
        val properties = Properties().apply {
            put("foreign_keys", "true")
            put("busy_timeout", "5000")
        }
        return JdbcSqliteDriver(
            url = url,
            properties = properties,
            schema = BoardBuddyDatabase.Schema
        )
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop handles Esc via window/root key events.
}
