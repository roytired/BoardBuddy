package com.boardbuddy.data

import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupManifest
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.platform.AndroidPlatformContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID

actual object BackupService {

    private fun isContentUri(path: String): Boolean =
        path.startsWith("content://", ignoreCase = true)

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

        val context = AndroidPlatformContext.requireContext()
        val stagingDir = File(context.cacheDir, "boardbuddy-export-${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val tempZip = File(stagingDir, "export.boardbuddy")
        val snapshotDb = File(stagingDir, "boardbuddy.db")

        try {
            createConsistentSnapshot(sourceDb, snapshotDb)
            if (!snapshotDb.exists() || !snapshotDb.isFile) {
                return@withContext BackupExportResult.Failure("Failed to generate SQLite snapshot.")
            }

            val schemaVersion = SQLiteDatabase.openDatabase(
                snapshotDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { db ->
                db.rawQuery("PRAGMA user_version", null).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getLong(0) else BoardBuddyDatabase.Schema.version
                }
            }

            val manifest = BackupManifest(
                formatVersion = 1,
                schemaVersion = schemaVersion,
                createdAtEpochMillis = nowMillis,
                attachmentCount = 0
            )
            val attachmentCount = AndroidBackupArchiveHelper.packArchive(
                snapshotDb = snapshotDb,
                attachmentsDir = File(attachmentsDir),
                manifest = manifest,
                outputZip = tempZip
            )

            val zipSize = tempZip.length()
            if (isContentUri(outputZipPath)) {
                val uri = Uri.parse(outputZipPath)
                val outStream = runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")
                }.getOrNull() ?: context.contentResolver.openOutputStream(uri)
                    ?: return@withContext BackupExportResult.Failure("Unable to open destination URI for backup export.")

                outStream.use { output ->
                    FileInputStream(tempZip).use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                    output.flush()
                }
                BackupExportResult.Success(
                    outputPath = outputZipPath,
                    attachmentCount = attachmentCount,
                    sizeBytes = zipSize
                )
            } else {
                val targetFile = File(outputZipPath)
                val parentDir = targetFile.parentFile?.apply { mkdirs() }
                val siblingTemp = File(parentDir, "${targetFile.name}.${UUID.randomUUID()}.tmp")
                var moved = false
                try {
                    tempZip.copyTo(siblingTemp, overwrite = true)
                    if (!siblingTemp.renameTo(targetFile)) {
                        siblingTemp.copyTo(targetFile, overwrite = true)
                        siblingTemp.delete()
                    }
                    moved = true
                } finally {
                    if (!moved) {
                        siblingTemp.delete()
                    }
                }
                BackupExportResult.Success(
                    outputPath = targetFile.absolutePath,
                    attachmentCount = attachmentCount,
                    sizeBytes = targetFile.length()
                )
            }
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
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        val context = AndroidPlatformContext.requireContext()
        val stagingDir = File(context.cacheDir, "boardbuddy-restore-${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val rollbackDir = File(context.cacheDir, "boardbuddy-rollback-${UUID.randomUUID()}").apply {
            mkdirs()
        }

        try {
            val zipStream = if (isContentUri(zipPath)) {
                context.contentResolver.openInputStream(Uri.parse(zipPath))
                    ?: return@withContext BackupRestoreResult.Failure("Unable to open selected backup archive.")
            } else {
                val file = File(zipPath)
                if (!file.exists() || !file.isFile) {
                    return@withContext BackupRestoreResult.Failure("Backup file does not exist.")
                }
                FileInputStream(file)
            }

            val extraction = zipStream.use { stream ->
                AndroidBackupArchiveHelper.extractAndValidateArchive(
                    zipInput = stream,
                    stagingDir = stagingDir,
                    currentSchemaVersion = BoardBuddyDatabase.Schema.version
                )
            }
            val (manifest, stagedDb) = when (extraction) {
                is AndroidBackupArchiveHelper.ExtractionResult.Success -> extraction.manifest to extraction.stagedDb
                is AndroidBackupArchiveHelper.ExtractionResult.Failure ->
                    return@withContext BackupRestoreResult.Failure(extraction.reason)
            }

            val validationError = validateSqliteDatabase(stagedDb)
            if (validationError != null) {
                return@withContext BackupRestoreResult.Failure(validationError)
            }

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

            AndroidBackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = stagingDir,
                rollbackDir = rollbackDir,
                liveDb = liveDb,
                liveAttachments = File(attachmentsDir),
                safetyBackupPath = safetyBackupPath,
                closeActiveDriver = closeActiveDriver,
                reopenDriver = reopenDriver
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            BackupRestoreResult.Failure(t.message ?: "Failed to read backup archive.")
        } finally {
            stagingDir.deleteRecursively()
            rollbackDir.deleteRecursively()
        }
    }

    private fun createConsistentSnapshot(sourceDb: File, snapshotDb: File) {
        snapshotDb.parentFile?.mkdirs()
        if (snapshotDb.exists()) snapshotDb.delete()
        AndroidBackupArchiveHelper.deleteSqliteSidecars(snapshotDb)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val escapedSnapshotPath = snapshotDb.absolutePath.replace("'", "''")
            SQLiteDatabase.openDatabase(
                sourceDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { db ->
                db.rawQuery("PRAGMA busy_timeout = 5000", null).use { it.moveToFirst() }
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                db.execSQL("VACUUM INTO '$escapedSnapshotPath'")
            }
        } else {
            // Android 8–10 (SQLite < 3.27) does not support VACUUM INTO: attempt a WAL checkpoint,
            // copy the main DB plus any non-empty uncheckpointed -wal file (intentionally omitting
            // the ephemeral -shm file so SQLite cleanly rebuilds the WAL index from -wal on open),
            // then checkpoint & switch the isolated copy to DELETE mode.
            SQLiteDatabase.openDatabase(
                sourceDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { db ->
                db.rawQuery("PRAGMA busy_timeout = 5000", null).use { it.moveToFirst() }
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            }
            sourceDb.copyTo(snapshotDb, overwrite = true)
            val srcWal = File(sourceDb.absolutePath + "-wal")
            if (srcWal.exists() && srcWal.isFile && srcWal.length() > 0L) {
                srcWal.copyTo(File(snapshotDb.absolutePath + "-wal"), overwrite = true)
            }
            SQLiteDatabase.openDatabase(
                snapshotDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { copyDb ->
                copyDb.rawQuery("PRAGMA busy_timeout = 5000", null).use { it.moveToFirst() }
                copyDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                copyDb.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
                val integrity = copyDb.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
                check(integrity.equals("ok", ignoreCase = true)) {
                    "Snapshot database failed integrity check ($integrity)."
                }
            }
            AndroidBackupArchiveHelper.deleteSqliteSidecars(snapshotDb)
        }
    }

    private fun validateSqliteDatabase(dbFile: File): String? = runCatching {
        SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        ).use { db ->
            val integrity = db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            val userVersion = db.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            val tables = HashSet<String>()
            db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
                while (cursor.moveToNext()) {
                    tables += cursor.getString(0)
                }
            }
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = integrity,
                dbUserVersion = userVersion,
                tables = tables,
                currentSchemaVersion = BoardBuddyDatabase.Schema.version
            )
        }
    }.getOrElse { err ->
        "Could not validate backup database: ${err.message}"
    }
}
