package com.boardbuddy.platform

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.boardbuddy.db.BoardBuddyDatabase
import java.io.File

actual object AppPaths {
    private val resolvedRoot: File
        get() = File(AndroidPlatformContext.requireContext().filesDir, "boardbuddy")

    actual val rootDir: String
        get() = resolvedRoot.absolutePath

    actual val dataDir: String
        get() = AndroidPlatformContext.requireContext()
            .getDatabasePath("boardbuddy.db")
            .parentFile
            ?.absolutePath
            ?: File(resolvedRoot, "data").absolutePath

    actual val attachmentsDir: String
        get() = File(resolvedRoot, "attachments").absolutePath

    actual val backupsDir: String
        get() = File(resolvedRoot, "backups").absolutePath

    actual fun databasePath(): String =
        AndroidPlatformContext.requireContext()
            .getDatabasePath("boardbuddy.db")
            .absolutePath

    actual fun ensureDirectories() {
        File(dataDir).mkdirs()
        File(attachmentsDir).mkdirs()
        File(backupsDir).mkdirs()
    }
}

actual class DatabaseDriverFactory actual constructor() {
    actual fun createDriver(dbPath: String?): SqlDriver {
        val context = AndroidPlatformContext.requireContext()
        val dbName = dbPath?.let { File(it).name }
        if (dbPath != null) {
            File(dbPath).parentFile?.mkdirs()
        }
        return AndroidSqliteDriver(
            schema = BoardBuddyDatabase.Schema,
            context = context,
            name = dbName,
            callback = object : AndroidSqliteDriver.Callback(BoardBuddyDatabase.Schema) {
                override fun onConfigure(db: SupportSQLiteDatabase) {
                    super.onConfigure(db)
                    db.setForeignKeyConstraintsEnabled(true)
                    db.query("PRAGMA busy_timeout = 5000", emptyArray()).use { it.moveToFirst() }
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.setForeignKeyConstraintsEnabled(true)
                }
            }
        )
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
