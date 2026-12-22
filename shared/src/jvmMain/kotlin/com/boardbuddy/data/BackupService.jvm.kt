package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupManifest
import com.boardbuddy.model.BackupRestoreResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.sql.DriverManager

actual object BackupService {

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

            val manifest = BackupManifest(
                formatVersion = 1,
                schemaVersion = schemaVersion,
                createdAtEpochMillis = nowMillis,
                attachmentCount = 0
            )
            val attachmentCount = BackupArchiveHelper.packArchive(
                snapshotDb = snapshotDb,
                attachmentsDir = File(attachmentsDir),
                manifest = manifest,
                outputZip = tempZip
            )

            val targetFile = File(outputZipPath)
            targetFile.parentFile?.mkdirs()
            Files.move(tempZip.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)

            BackupExportResult.Success(
                outputPath = targetFile.absolutePath,
                attachmentCount = attachmentCount,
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
        copyDbToRollback: (liveDb: File, rollbackDb: File) -> Unit = BackupArchiveHelper::defaultCopyDbToRollback,
        copyAttachmentsToRollback: (liveAttachments: File, rollbackAttachments: File) -> Unit =
            BackupArchiveHelper::defaultCopyAttachmentsToRollback,
        copyRestoredAttachments: (stagedFiles: List<File>, liveAttachments: File) -> Unit =
            BackupArchiveHelper::defaultCopyRestoredAttachments
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val archiveFile = File(zipPath)
        if (!archiveFile.exists() || !archiveFile.isFile) {
            return@withContext BackupRestoreResult.Failure("Backup file does not exist.")
        }

        val stagingDir = Files.createTempDirectory("boardbuddy-restore").toFile()
        val rollbackDir = Files.createTempDirectory("boardbuddy-rollback").toFile()

        try {
            val extraction = FileInputStream(archiveFile).use { stream ->
                BackupArchiveHelper.extractAndValidateArchive(
                    zipInput = stream,
                    stagingDir = stagingDir,
                    currentSchemaVersion = BoardBuddyDatabase.Schema.version
                )
            }
            val (manifest, stagedDb) = when (extraction) {
                is BackupArchiveHelper.ExtractionResult.Success -> extraction.manifest to extraction.stagedDb
                is BackupArchiveHelper.ExtractionResult.Failure ->
                    return@withContext BackupRestoreResult.Failure(extraction.reason)
            }

            val validationError = validateSqliteDatabase(stagedDb)
            if (validationError != null) {
                return@withContext BackupRestoreResult.Failure(validationError)
            }

            // Save automatic pre-restore safety snapshot while live DB is still healthy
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

            BackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = stagingDir,
                rollbackDir = rollbackDir,
                liveDb = liveDb,
                liveAttachments = File(attachmentsDir),
                safetyBackupPath = safetyBackupPath,
                closeActiveDriver = closeActiveDriver,
                reopenDriver = reopenDriver,
                copyDbToRollback = copyDbToRollback,
                copyAttachmentsToRollback = copyAttachmentsToRollback,
                copyRestoredAttachments = copyRestoredAttachments
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            BackupRestoreResult.Failure(t.message ?: "Failed to read backup archive.")
        } finally {
            stagingDir.deleteRecursively()
            rollbackDir.deleteRecursively()
        }
    }

    private fun validateSqliteDatabase(dbFile: File): String? = runCatching {
        DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
            conn.createStatement().use { stmt ->
                val integrity = stmt.executeQuery("PRAGMA integrity_check").use { rs ->
                    if (rs.next()) rs.getString(1) else null
                }
                val userVersion = stmt.executeQuery("PRAGMA user_version").use { rs ->
                    if (rs.next()) rs.getLong(1) else 0L
                }
                val tables = HashSet<String>()
                stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'").use { rs ->
                    while (rs.next()) {
                        tables += rs.getString(1)
                    }
                }
                BackupArchiveHelper.validateSqliteMetadata(
                    integrityResult = integrity,
                    dbUserVersion = userVersion,
                    tables = tables,
                    currentSchemaVersion = BoardBuddyDatabase.Schema.version
                )
            }
        }
    }.getOrElse { err ->
        "Could not validate backup database: ${err.message}"
    }
}
