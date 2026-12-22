package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupManifest
import com.boardbuddy.model.BackupRestoreResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.sql.DriverManager
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

actual object BackupService {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val requiredTables = setOf(
        "subject",
        "schedule_block",
        "schedule_override",
        "assignment",
        "note",
        "attachment",
        "attachment_link",
        "app_setting"
    )

    private val sqliteHeaderBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    actual suspend fun exportBackup(
        dbPath: String,
        attachmentsDir: String,
        outputZipPath: String,
        nowMillis: Long
    ): BackupExportResult = withContext(Dispatchers.IO) {
        val sourceDb = File(dbPath)
        if (!sourceDb.exists() || !sourceDb.isFile) {
            return@withContext BackupExportResult.Failure("Database file not found at $dbPath")
        }

        val stagingDir = Files.createTempDirectory("boardbuddy-export").toFile()
        val tempZip = File(stagingDir, "export.boardbuddy")
        val snapshotDb = File(stagingDir, "boardbuddy.db")

        try {
            // Create a consistent, self-contained SQLite snapshot without holding locks on the live DB
            val escapedSnapshotPath = snapshotDb.absolutePath.replace("'", "''")
            DriverManager.getConnection("jdbc:sqlite:${sourceDb.absolutePath}").use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.execute("PRAGMA busy_timeout = 5000")
                    stmt.execute("VACUUM INTO '$escapedSnapshotPath'")
                }
            }

            if (!snapshotDb.exists()) {
                return@withContext BackupExportResult.Failure("Failed to generate SQLite snapshot.")
            }

            val schemaVersion = DriverManager.getConnection("jdbc:sqlite:${snapshotDb.absolutePath}").use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("PRAGMA user_version").use { rs ->
                        if (rs.next()) rs.getLong(1) else BoardBuddyDatabase.Schema.version
                    }
                }
            }

            val attachmentFiles = File(attachmentsDir)
                .takeIf { it.exists() && it.isDirectory }
                ?.listFiles()
                ?.filter { it.isFile }
                ?.sortedBy { it.name }
                .orEmpty()

            val manifest = BackupManifest(
                formatVersion = 1,
                schemaVersion = schemaVersion,
                createdAtEpochMillis = nowMillis,
                attachmentCount = attachmentFiles.size
            )
            val manifestBytes = json.encodeToString(BackupManifest.serializer(), manifest)
                .toByteArray(Charsets.UTF_8)

            ZipOutputStream(FileOutputStream(tempZip).buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestBytes)
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("boardbuddy.db"))
                FileInputStream(snapshotDb).use { it.copyTo(zos, bufferSize = 64 * 1024) }
                zos.closeEntry()

                for (attFile in attachmentFiles) {
                    zos.putNextEntry(ZipEntry("attachments/${attFile.name}"))
                    FileInputStream(attFile).use { it.copyTo(zos, bufferSize = 64 * 1024) }
                    zos.closeEntry()
                }
            }

            val targetFile = File(outputZipPath)
            targetFile.parentFile?.mkdirs()
            Files.move(tempZip.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)

            BackupExportResult.Success(
                outputPath = targetFile.absolutePath,
                attachmentCount = attachmentFiles.size,
                sizeBytes = targetFile.length()
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            BackupExportResult.Failure(t.message ?: "Failed to export backup.")
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    actual suspend fun restoreBackup(
        zipPath: String,
        dbPath: String,
        attachmentsDir: String,
        backupsDir: String,
        closeActiveDriver: suspend () -> Unit,
        reopenDriver: suspend () -> Unit,
        nowMillis: Long
    ): BackupRestoreResult = restoreBackupWithHooks(
        zipPath = zipPath,
        dbPath = dbPath,
        attachmentsDir = attachmentsDir,
        backupsDir = backupsDir,
        closeActiveDriver = closeActiveDriver,
        reopenDriver = reopenDriver,
        nowMillis = nowMillis
    )

    internal suspend fun restoreBackupWithHooks(
        zipPath: String,
        dbPath: String,
        attachmentsDir: String,
        backupsDir: String,
        closeActiveDriver: suspend () -> Unit,
        reopenDriver: suspend () -> Unit,
        nowMillis: Long,
        copyDbToRollback: (liveDb: File, rollbackDb: File) -> Unit = ::defaultCopyDbToRollback,
        copyAttachmentsToRollback: (liveAttachments: File, rollbackAttachments: File) -> Unit =
            ::defaultCopyAttachmentsToRollback,
        copyRestoredAttachments: (stagedFiles: List<File>, liveAttachments: File) -> Unit =
            ::defaultCopyRestoredAttachments
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val archiveFile = File(zipPath)
        if (!archiveFile.exists() || !archiveFile.isFile) {
            return@withContext BackupRestoreResult.Failure("Backup file does not exist.")
        }

        val stagingDir = Files.createTempDirectory("boardbuddy-restore").toFile()
        val rollbackDir = Files.createTempDirectory("boardbuddy-rollback").toFile()

        try {
            // 1. Extract ZIP safely with Zip Slip protection
            val stagingCanonical = stagingDir.canonicalPath
            ZipInputStream(FileInputStream(archiveFile).buffered()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val outFile = resolveSafeZipEntry(stagingDir, entry.name)
                        ?: return@withContext BackupRestoreResult.Failure("Unsafe archive entry path: ${entry.name}")
                    val outCanonical = outFile.canonicalPath
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        if (outCanonical == stagingCanonical) {
                            return@withContext BackupRestoreResult.Failure("Unsafe archive entry path: ${entry.name}")
                        }
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out ->
                            zis.copyTo(out, bufferSize = 64 * 1024)
                        }
                    }
                    zis.closeEntry()
                }
            }

            // 2. Validate manifest.json
            val manifestFile = File(stagingDir, "manifest.json")
            if (!manifestFile.exists() || !manifestFile.isFile) {
                return@withContext BackupRestoreResult.Failure("Invalid backup archive: missing manifest.json.")
            }
            val manifest = runCatching {
                json.decodeFromString(BackupManifest.serializer(), manifestFile.readText(Charsets.UTF_8))
            }.getOrElse { err ->
                return@withContext BackupRestoreResult.Failure("Corrupt manifest.json: ${err.message}")
            }

            if (manifest.formatVersion != 1) {
                return@withContext BackupRestoreResult.Failure(
                    "Unsupported backup format version ${manifest.formatVersion}."
                )
            }
            if (manifest.schemaVersion < 1L) {
                return@withContext BackupRestoreResult.Failure(
                    "Invalid backup schema version (${manifest.schemaVersion})."
                )
            }
            if (manifest.schemaVersion > BoardBuddyDatabase.Schema.version) {
                return@withContext BackupRestoreResult.Failure(
                    "Backup schema version (${manifest.schemaVersion}) is newer than this version of BoardBuddy (${BoardBuddyDatabase.Schema.version})."
                )
            }

            // 3. Validate staged SQLite file header, integrity, and core tables BEFORE closing active driver
            val stagedDb = File(stagingDir, "boardbuddy.db")
            if (!stagedDb.exists() || !stagedDb.isFile || stagedDb.length() < sqliteHeaderBytes.size) {
                return@withContext BackupRestoreResult.Failure("Invalid backup archive: missing or empty boardbuddy.db.")
            }
            val header = FileInputStream(stagedDb).use { input ->
                ByteArray(sqliteHeaderBytes.size).also { buf ->
                    val read = input.read(buf)
                    if (read != buf.size) {
                        return@withContext BackupRestoreResult.Failure("Corrupt SQLite header in backup.")
                    }
                }
            }
            if (!header.contentEquals(sqliteHeaderBytes)) {
                return@withContext BackupRestoreResult.Failure("Backup database is not a valid SQLite file.")
            }

            val validationError = validateSqliteDatabase(stagedDb)
            if (validationError != null) {
                return@withContext BackupRestoreResult.Failure(validationError)
            }

            // 4. Save automatic pre-restore safety snapshot while live DB is still healthy
            val liveDb = File(dbPath)
            var safetyBackupPath: String? = null
            if (liveDb.exists() && liveDb.isFile) {
                File(backupsDir).mkdirs()
                val safetyTarget = File(backupsDir, "pre-restore-safety-$nowMillis.boardbuddy").absolutePath
                when (val safetyRes = exportBackup(dbPath, attachmentsDir, safetyTarget, nowMillis)) {
                    is BackupExportResult.Success -> safetyBackupPath = safetyRes.outputPath
                    is BackupExportResult.Failure -> {
                        return@withContext BackupRestoreResult.Failure(
                            "Aborted restore: could not save pre-restore safety backup (${safetyRes.reason})."
                        )
                    }
                }
            }

            // 5. Close active SQLite driver and swap files atomically inside NonCancellable so coroutine cancellation
            //    cannot leave the desktop app with a closed driver or half-restored state.
            withContext(NonCancellable) {
                var swapped = false
                var rollbackDbReady = false
                var rollbackAttachmentsReady = false
                var dbMutated = false
                var attachmentsMutated = false
                val hadExistingDb = liveDb.exists()
                val liveAttachments = File(attachmentsDir)
                val hadExistingAttachments = liveAttachments.exists()
                try {
                    closeActiveDriver()

                    // Keep temporary rollback copies until swap and reopen succeed
                    val rollbackDb = File(rollbackDir, "boardbuddy.db")
                    if (hadExistingDb) {
                        copyDbToRollback(liveDb, rollbackDb)
                        rollbackDbReady = true
                    }
                    val rollbackAttachments = File(rollbackDir, "attachments")
                    if (hadExistingAttachments) {
                        copyAttachmentsToRollback(liveAttachments, rollbackAttachments)
                        rollbackAttachmentsReady = true
                    }

                    // Clear stale SQLite WAL/SHM/Journal sidecars
                    dbMutated = true
                    listOf("-wal", "-shm", "-journal").forEach { suffix ->
                        val sidecar = File(liveDb.absolutePath + suffix)
                        if (sidecar.exists() && !sidecar.delete()) {
                            error("Could not delete stale SQLite sidecar ${sidecar.name}.")
                        }
                    }

                    liveDb.parentFile?.mkdirs()
                    Files.copy(stagedDb.toPath(), liveDb.toPath(), StandardCopyOption.REPLACE_EXISTING)

                    attachmentsMutated = true
                    if (liveAttachments.exists() && !liveAttachments.deleteRecursively()) {
                        error("Could not clear existing attachments directory before restore.")
                    }
                    liveAttachments.mkdirs()

                    val stagedAttachments = File(stagingDir, "attachments")
                    val restoredFiles = stagedAttachments
                        .takeIf { it.exists() && it.isDirectory }
                        ?.listFiles()
                        ?.filter { it.isFile }
                        .orEmpty()

                    copyRestoredAttachments(restoredFiles, liveAttachments)

                    // 6. Reopen fresh SQLite driver so app reloads live state and runs any needed migrations
                    reopenDriver()
                    swapped = true

                    BackupRestoreResult.Success(
                        manifest = manifest,
                        safetyBackupPath = safetyBackupPath,
                        restoredAttachmentCount = restoredFiles.size
                    )
                } catch (t: Throwable) {
                    if (!swapped) {
                        // Best-effort rollback of live DB & attachments (isolated so one failure cannot skip the other)
                        if (dbMutated) {
                            runCatching {
                                val rollbackDb = File(rollbackDir, "boardbuddy.db")
                                if (hadExistingDb && rollbackDbReady && rollbackDb.exists()) {
                                    listOf("-wal", "-shm", "-journal").forEach { suffix ->
                                        runCatching { File(liveDb.absolutePath + suffix).delete() }
                                    }
                                    Files.copy(rollbackDb.toPath(), liveDb.toPath(), StandardCopyOption.REPLACE_EXISTING)
                                    val rollbackWal = File(rollbackDb.absolutePath + "-wal")
                                    if (rollbackWal.exists() && rollbackWal.isFile) {
                                        Files.copy(
                                            rollbackWal.toPath(),
                                            File(liveDb.absolutePath + "-wal").toPath(),
                                            StandardCopyOption.REPLACE_EXISTING
                                        )
                                    }
                                } else if (!hadExistingDb) {
                                    listOf("-wal", "-shm", "-journal").forEach { suffix ->
                                        runCatching { File(liveDb.absolutePath + suffix).delete() }
                                    }
                                    liveDb.delete()
                                }
                            }
                        }
                        if (attachmentsMutated) {
                            runCatching {
                                val rollbackAtt = File(rollbackDir, "attachments")
                                val liveAtt = File(attachmentsDir)
                                if (hadExistingAttachments && rollbackAttachmentsReady && rollbackAtt.exists()) {
                                    liveAtt.deleteRecursively()
                                    rollbackAtt.copyRecursively(
                                        target = liveAtt,
                                        overwrite = true,
                                        onError = { _, _ -> OnErrorAction.SKIP }
                                    )
                                } else if (!hadExistingAttachments) {
                                    liveAtt.deleteRecursively()
                                }
                            }
                        }
                        runCatching {
                            reopenDriver()
                        }
                    }
                    if (t is CancellationException) throw t
                    BackupRestoreResult.Failure(t.message ?: "Failed while restoring backup files.")
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            BackupRestoreResult.Failure(t.message ?: "Failed to read backup archive.")
        } finally {
            stagingDir.deleteRecursively()
            rollbackDir.deleteRecursively()
        }
    }

    private fun defaultCopyDbToRollback(liveDb: File, rollbackDb: File) {
        Files.copy(liveDb.toPath(), rollbackDb.toPath(), StandardCopyOption.REPLACE_EXISTING)
        val liveWal = File(liveDb.absolutePath + "-wal")
        if (liveWal.exists() && liveWal.isFile && liveWal.length() > 0L) {
            Files.copy(
                liveWal.toPath(),
                File(rollbackDb.absolutePath + "-wal").toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    private fun defaultCopyAttachmentsToRollback(liveAttachments: File, rollbackAttachments: File) {
        liveAttachments.copyRecursively(rollbackAttachments, overwrite = true)
    }

    private fun defaultCopyRestoredAttachments(stagedFiles: List<File>, liveAttachments: File) {
        for (attFile in stagedFiles) {
            Files.copy(
                attFile.toPath(),
                File(liveAttachments, attFile.name).toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    private fun resolveSafeZipEntry(stagingDir: File, entryName: String): File? {
        if (entryName.isBlank() || '\u0000' in entryName) return null
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return null
        val segments = entryName.split('/', '\\')
        if (segments.any { it == ".." }) return null
        if (segments.firstOrNull()?.contains(':') == true) return null

        val normalizedRelative = segments.filter { it.isNotEmpty() }.joinToString(File.separator)
        val stagingCanonical = stagingDir.canonicalPath
        val outFile = if (normalizedRelative.isEmpty()) stagingDir else File(stagingDir, normalizedRelative)
        val outCanonical = outFile.canonicalPath
        return if (outCanonical.startsWith(stagingCanonical + File.separator) || outCanonical == stagingCanonical) {
            outFile
        } else {
            null
        }
    }

    private fun validateSqliteDatabase(dbFile: File): String? = runCatching {
        DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.executeQuery("PRAGMA integrity_check").use { rs ->
                    val integrity = if (rs.next()) rs.getString(1) else null
                    if (!integrity.equals("ok", ignoreCase = true)) {
                        return "Backup database failed integrity check ($integrity)."
                    }
                }
                stmt.executeQuery("PRAGMA user_version").use { rs ->
                    val dbVersion = if (rs.next()) rs.getLong(1) else 0L
                    if (dbVersion < 1L) {
                        return "Backup database has an invalid schema version ($dbVersion)."
                    }
                    if (dbVersion > BoardBuddyDatabase.Schema.version) {
                        return "Backup database schema version ($dbVersion) is newer than this version of BoardBuddy (${BoardBuddyDatabase.Schema.version})."
                    }
                }
                val tables = HashSet<String>()
                stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'").use { rs ->
                    while (rs.next()) {
                        tables += rs.getString(1)
                    }
                }
                val missing = requiredTables - tables
                if (missing.isNotEmpty()) {
                    return "Backup database is missing required BoardBuddy tables: ${missing.joinToString(", ")}."
                }
            }
        }
        null
    }.getOrElse { err ->
        "Could not validate backup database: ${err.message}"
    }
}
