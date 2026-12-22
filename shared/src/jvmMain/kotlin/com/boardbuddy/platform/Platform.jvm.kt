package com.boardbuddy.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.boardbuddy.db.BoardBuddyDatabase
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

internal fun resolveDesktopDataRoot(
    appData: String?,
    localAppData: String?,
    userHome: String
): File {
    val trimmedAppData = appData?.trim()?.takeIf { it.isNotEmpty() }
    if (trimmedAppData != null) {
        return File(trimmedAppData, "BoardBuddy")
    }
    val trimmedLocalAppData = localAppData?.trim()?.takeIf { it.isNotEmpty() }
    if (trimmedLocalAppData != null) {
        // Avoid colliding with jpackage per-user MSI INSTALLDIR at %LOCALAPPDATA%\BoardBuddy.
        return File(trimmedLocalAppData, "BoardBuddyData")
    }
    return File(File(userHome, ".local/share"), "BoardBuddy")
}

internal fun resolveLegacyDesktopDataRoot(localAppData: String?): File? {
    val trimmedLocalAppData = localAppData?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return File(trimmedLocalAppData, "BoardBuddy")
}

private fun copyDirectoryFilesNonDestructive(sourceDir: File, targetDir: File) {
    if (!sourceDir.exists() || !sourceDir.isDirectory) return
    val files = sourceDir.listFiles()?.filter { it.isFile }.orEmpty()
    for (sourceFile in files) {
        val destFile = File(targetDir, sourceFile.name)
        if (!destFile.exists()) {
            sourceFile.copyTo(destFile, overwrite = false)
        }
    }
}

internal fun migrateLegacyDesktopDataIfNeeded(legacyRoot: File?, targetRoot: File): Boolean {
    if (legacyRoot == null || !legacyRoot.exists() || !legacyRoot.isDirectory) return false
    if (legacyRoot.canonicalFile == targetRoot.canonicalFile) return false

    val targetDataDir = File(targetRoot, "data")
    val targetDb = File(targetDataDir, "boardbuddy.db")
    if (targetDb.exists()) return false

    val legacyDb = File(File(legacyRoot, "data"), "boardbuddy.db")
    if (!legacyDb.exists() || !legacyDb.isFile || legacyDb.length() <= 0L) return false

    val targetAttachmentsDir = File(targetRoot, "attachments")
    val targetBackupsDir = File(targetRoot, "backups")
    targetDataDir.mkdirs()
    targetAttachmentsDir.mkdirs()
    targetBackupsDir.mkdirs()

    copyDirectoryFilesNonDestructive(File(legacyRoot, "attachments"), targetAttachmentsDir)
    copyDirectoryFilesNonDestructive(File(legacyRoot, "backups"), targetBackupsDir)

    val tempDb = File(targetDataDir, "boardbuddy.db.migrating.tmp")
    val copiedSidecars = mutableListOf<File>()
    var committed = false

    return try {
        legacyDb.copyTo(tempDb, overwrite = true)

        listOf("-wal", "-journal").forEach { suffix ->
            val legacySidecar = File(legacyDb.absolutePath + suffix)
            if (legacySidecar.exists() && legacySidecar.isFile && legacySidecar.length() > 0L) {
                val targetSidecar = File(targetDb.absolutePath + suffix)
                legacySidecar.copyTo(targetSidecar, overwrite = true)
                copiedSidecars += targetSidecar
            }
        }

        try {
            Files.move(
                tempDb.toPath(),
                targetDb.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Throwable) {
            tempDb.copyTo(targetDb, overwrite = true)
            tempDb.delete()
        }
        committed = true
        true
    } catch (t: Throwable) {
        if (!committed) {
            runCatching { tempDb.delete() }
            copiedSidecars.forEach { sidecar ->
                runCatching { sidecar.delete() }
            }
        }
        throw t
    }
}

actual object AppPaths {
    private val resolvedRoot: File by lazy {
        resolveDesktopDataRoot(
            appData = System.getenv("APPDATA"),
            localAppData = System.getenv("LOCALAPPDATA"),
            userHome = System.getProperty("user.home")
        )
    }

    private val legacyRoot: File? by lazy {
        resolveLegacyDesktopDataRoot(System.getenv("LOCALAPPDATA"))
    }

    @Volatile
    private var migrationChecked = false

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
        if (!migrationChecked) {
            synchronized(this) {
                if (!migrationChecked) {
                    runCatching {
                        migrateLegacyDesktopDataIfNeeded(legacyRoot, resolvedRoot)
                    }.onFailure { err ->
                        System.err.println("BoardBuddy legacy data migration failed: ${err.message}")
                    }
                    migrationChecked = true
                }
            }
        }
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
