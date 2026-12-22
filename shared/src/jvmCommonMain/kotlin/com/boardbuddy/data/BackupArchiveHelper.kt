package com.boardbuddy.data

import com.boardbuddy.model.BackupManifest
import com.boardbuddy.model.BackupRestoreResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object BackupArchiveHelper {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    const val MAX_ARCHIVE_ENTRIES = 10_000
    const val MAX_ARCHIVE_ENTRY_BYTES = 256L * 1024L * 1024L
    const val MAX_ARCHIVE_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L

    val requiredTables = setOf(
        "subject",
        "schedule_block",
        "schedule_override",
        "assignment",
        "note",
        "attachment",
        "attachment_link",
        "app_setting"
    )

    val sqliteHeaderBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    sealed interface ExtractionResult {
        data class Success(val manifest: BackupManifest, val stagedDb: File) : ExtractionResult
        data class Failure(val reason: String) : ExtractionResult
    }

    fun resolveSafeZipEntry(stagingDir: File, entryName: String): File? {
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

    fun packArchive(
        snapshotDb: File,
        attachmentsDir: File,
        manifest: BackupManifest,
        outputZip: File
    ): Int {
        val attachmentFiles = attachmentsDir
            .takeIf { it.exists() && it.isDirectory }
            ?.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name }
            .orEmpty()

        val finalManifest = manifest.copy(attachmentCount = attachmentFiles.size)
        val manifestBytes = json.encodeToString(BackupManifest.serializer(), finalManifest)
            .toByteArray(Charsets.UTF_8)

        outputZip.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(outputZip).buffered()).use { zos ->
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
        return attachmentFiles.size
    }

    fun extractAndValidateArchive(
        zipInput: InputStream,
        stagingDir: File,
        currentSchemaVersion: Long,
        maxEntries: Int = MAX_ARCHIVE_ENTRIES,
        maxEntryBytes: Long = MAX_ARCHIVE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_ARCHIVE_TOTAL_BYTES
    ): ExtractionResult {
        stagingDir.mkdirs()
        val stagingCanonical = stagingDir.canonicalPath
        var sawEntry = false
        var entryCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(64 * 1024)

        ZipInputStream(zipInput.buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                sawEntry = true
                entryCount++
                if (entryCount > maxEntries) {
                    return ExtractionResult.Failure(
                        "Backup archive exceeds maximum allowed entry count ($maxEntries)."
                    )
                }
                val outFile = resolveSafeZipEntry(stagingDir, entry.name)
                    ?: return ExtractionResult.Failure("Unsafe archive entry path: ${entry.name}")
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    if (outFile.canonicalPath == stagingCanonical) {
                        return ExtractionResult.Failure("Unsafe archive entry path: ${entry.name}")
                    }
                    outFile.parentFile?.mkdirs()
                    var entryBytes = 0L
                    FileOutputStream(outFile).use { out ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            entryBytes += read
                            if (entryBytes > maxEntryBytes) {
                                return ExtractionResult.Failure(
                                    "Backup archive entry '${entry.name}' exceeds maximum allowed size ($maxEntryBytes bytes)."
                                )
                            }
                            totalBytes += read
                            if (totalBytes > maxTotalBytes) {
                                return ExtractionResult.Failure(
                                    "Backup archive exceeds maximum allowed extracted size ($maxTotalBytes bytes)."
                                )
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                zis.closeEntry()
            }
        }

        if (!sawEntry) {
            return ExtractionResult.Failure("Backup archive is empty or not a valid ZIP file.")
        }

        val manifestFile = File(stagingDir, "manifest.json")
        if (!manifestFile.exists() || !manifestFile.isFile) {
            return ExtractionResult.Failure("Invalid backup archive: missing manifest.json.")
        }
        val manifest = runCatching {
            json.decodeFromString(BackupManifest.serializer(), manifestFile.readText(Charsets.UTF_8))
        }.getOrElse { err ->
            return ExtractionResult.Failure("Corrupt manifest.json: ${err.message}")
        }

        if (manifest.formatVersion != 1) {
            return ExtractionResult.Failure(
                "Unsupported backup format version ${manifest.formatVersion}."
            )
        }
        if (manifest.schemaVersion < 1L) {
            return ExtractionResult.Failure(
                "Invalid backup schema version (${manifest.schemaVersion})."
            )
        }
        if (manifest.schemaVersion > currentSchemaVersion) {
            return ExtractionResult.Failure(
                "Backup schema version (${manifest.schemaVersion}) is newer than this version of BoardBuddy ($currentSchemaVersion)."
            )
        }

        val stagedDb = File(stagingDir, "boardbuddy.db")
        if (!stagedDb.exists() || !stagedDb.isFile || stagedDb.length() < sqliteHeaderBytes.size) {
            return ExtractionResult.Failure("Invalid backup archive: missing or empty boardbuddy.db.")
        }
        val header = FileInputStream(stagedDb).use { input ->
            ByteArray(sqliteHeaderBytes.size).also { buf ->
                val read = input.read(buf)
                if (read != buf.size) {
                    return ExtractionResult.Failure("Corrupt SQLite header in backup.")
                }
            }
        }
        if (!header.contentEquals(sqliteHeaderBytes)) {
            return ExtractionResult.Failure("Backup database is not a valid SQLite file.")
        }

        return ExtractionResult.Success(manifest = manifest, stagedDb = stagedDb)
    }

    fun validateSqliteMetadata(
        integrityResult: String?,
        dbUserVersion: Long,
        tables: Set<String>,
        currentSchemaVersion: Long
    ): String? {
        if (!integrityResult.equals("ok", ignoreCase = true)) {
            return "Backup database failed integrity check ($integrityResult)."
        }
        if (dbUserVersion < 1L) {
            return "Backup database has an invalid schema version ($dbUserVersion)."
        }
        if (dbUserVersion > currentSchemaVersion) {
            return "Backup database schema version ($dbUserVersion) is newer than this version of BoardBuddy ($currentSchemaVersion)."
        }
        val missing = requiredTables - tables
        if (missing.isNotEmpty()) {
            return "Backup database is missing required BoardBuddy tables: ${missing.joinToString(", ")}."
        }
        return null
    }

    suspend fun executeRestoreSwap(
        manifest: BackupManifest,
        stagedDb: File,
        stagingDir: File,
        rollbackDir: File,
        liveDb: File,
        liveAttachments: File,
        safetyBackupPath: String?,
        closeActiveDriver: suspend () -> Unit,
        reopenDriver: suspend () -> Unit,
        copyDbToRollback: (liveDb: File, rollbackDb: File) -> Unit = ::defaultCopyDbToRollback,
        copyAttachmentsToRollback: (liveAttachments: File, rollbackAttachments: File) -> Unit =
            ::defaultCopyAttachmentsToRollback,
        copyRestoredAttachments: (stagedFiles: List<File>, liveAttachments: File) -> Unit =
            ::defaultCopyRestoredAttachments
    ): BackupRestoreResult = withContext(NonCancellable) {
        var swapped = false
        var rollbackDbReady = false
        var rollbackAttachmentsReady = false
        var dbMutated = false
        var attachmentsMutated = false
        val hadExistingDb = liveDb.exists()
        val hadExistingAttachments = liveAttachments.exists()

        try {
            closeActiveDriver()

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

            dbMutated = true
            deleteSqliteSidecars(liveDb)
            liveDb.parentFile?.mkdirs()
            stagedDb.copyTo(liveDb, overwrite = true)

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

            reopenDriver()
            swapped = true

            BackupRestoreResult.Success(
                manifest = manifest,
                safetyBackupPath = safetyBackupPath,
                restoredAttachmentCount = restoredFiles.size
            )
        } catch (t: Throwable) {
            if (!swapped) {
                if (dbMutated) {
                    runCatching {
                        val rollbackDb = File(rollbackDir, "boardbuddy.db")
                        if (hadExistingDb && rollbackDbReady && rollbackDb.exists()) {
                            deleteSqliteSidecarsBestEffort(liveDb)
                            rollbackDb.copyTo(liveDb, overwrite = true)
                            val rollbackWal = File(rollbackDb.absolutePath + "-wal")
                            if (rollbackWal.exists() && rollbackWal.isFile) {
                                rollbackWal.copyTo(File(liveDb.absolutePath + "-wal"), overwrite = true)
                            }
                        } else if (!hadExistingDb) {
                            deleteSqliteSidecarsBestEffort(liveDb)
                            liveDb.delete()
                        }
                    }
                }

                if (attachmentsMutated) {
                    runCatching {
                        val rollbackAtt = File(rollbackDir, "attachments")
                        if (hadExistingAttachments && rollbackAttachmentsReady && rollbackAtt.exists()) {
                            liveAttachments.deleteRecursively()
                            rollbackAtt.copyRecursively(
                                target = liveAttachments,
                                overwrite = true,
                                onError = { _, _ -> OnErrorAction.SKIP }
                            )
                        } else if (!hadExistingAttachments) {
                            liveAttachments.deleteRecursively()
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

    internal fun deleteSqliteSidecars(dbFile: File) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File(dbFile.absolutePath + suffix)
            if (sidecar.exists() && !sidecar.delete()) {
                error("Could not delete stale SQLite sidecar ${sidecar.name}.")
            }
        }
    }

    private fun deleteSqliteSidecarsBestEffort(dbFile: File) {
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            runCatching { File(dbFile.absolutePath + suffix).delete() }
        }
    }

    internal fun defaultCopyDbToRollback(liveDb: File, rollbackDb: File) {
        liveDb.copyTo(rollbackDb, overwrite = true)
        val liveWal = File(liveDb.absolutePath + "-wal")
        if (liveWal.exists() && liveWal.isFile && liveWal.length() > 0L) {
            liveWal.copyTo(File(rollbackDb.absolutePath + "-wal"), overwrite = true)
        }
    }

    internal fun defaultCopyAttachmentsToRollback(liveAttachments: File, rollbackAttachments: File) {
        liveAttachments.copyRecursively(rollbackAttachments, overwrite = true)
    }

    internal fun defaultCopyRestoredAttachments(stagedFiles: List<File>, liveAttachments: File) {
        for (attFile in stagedFiles) {
            attFile.copyTo(File(liveAttachments, attFile.name), overwrite = true)
        }
    }
}
