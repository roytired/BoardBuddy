package com.boardbuddy.data

import com.boardbuddy.model.BackupManifest
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object AndroidBackupArchiveHelper {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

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
        if (entryName.isBlank()) return null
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
        currentSchemaVersion: Long
    ): ExtractionResult {
        stagingDir.mkdirs()
        val stagingCanonical = stagingDir.canonicalPath
        var sawEntry = false

        ZipInputStream(zipInput.buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                sawEntry = true
                val outFile = resolveSafeZipEntry(stagingDir, entry.name)
                    ?: return ExtractionResult.Failure("Unsafe archive entry path: ${entry.name}")
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    if (outFile.canonicalPath == stagingCanonical) {
                        return ExtractionResult.Failure("Unsafe archive entry path: ${entry.name}")
                    }
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { out ->
                        zis.copyTo(out, bufferSize = 64 * 1024)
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
}
