package com.boardbuddy.data

import com.boardbuddy.model.BackupManifest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupArchiveHelperTest {

    @Test
    fun packAndExtractRoundTripPreservesManifestDatabaseAndAttachments() {
        val tempRoot = createTempDirectory("boardbuddy-archive-test").toFile()
        try {
            val snapshotDb = File(tempRoot, "snapshot.db").apply {
                writeBytes(AndroidBackupArchiveHelper.sqliteHeaderBytes + byteArrayOf(1, 2, 3, 4))
            }
            val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
            val att1 = File(attachmentsDir, "a.png").apply { writeBytes(byteArrayOf(10, 20, 30)) }
            val att2 = File(attachmentsDir, "b.pdf").apply { writeBytes(byteArrayOf(40, 50)) }
            val outputZip = File(tempRoot, "export.boardbuddy")

            val count = AndroidBackupArchiveHelper.packArchive(
                snapshotDb = snapshotDb,
                attachmentsDir = attachmentsDir,
                manifest = BackupManifest(
                    formatVersion = 1,
                    schemaVersion = 2L,
                    createdAtEpochMillis = 99_999L,
                    attachmentCount = 0
                ),
                outputZip = outputZip
            )
            assertEquals(2, count)

            val stagingDir = File(tempRoot, "staging")
            val result = FileInputStream(outputZip).use { input ->
                AndroidBackupArchiveHelper.extractAndValidateArchive(
                    zipInput = input,
                    stagingDir = stagingDir,
                    currentSchemaVersion = 2L
                )
            }

            assertTrue(result is AndroidBackupArchiveHelper.ExtractionResult.Success, "Unexpected result: $result")
            assertEquals(2, result.manifest.attachmentCount)
            assertEquals(2L, result.manifest.schemaVersion)
            assertContentEquals(snapshotDb.readBytes(), result.stagedDb.readBytes())
            assertContentEquals(att1.readBytes(), File(stagingDir, "attachments/a.png").readBytes())
            assertContentEquals(att2.readBytes(), File(stagingDir, "attachments/b.pdf").readBytes())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun resolveSafeZipEntryAndExtractionRejectZipSlipTraversalPaths() {
        val tempRoot = createTempDirectory("boardbuddy-zipslip-test").toFile()
        try {
            val stagingDir = File(tempRoot, "staging").apply { mkdirs() }

            assertNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "../evil.txt"))
            assertNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "attachments/../../escape.db"))
            assertNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "..\\windows-escape.txt"))
            assertNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "/absolute/path.txt"))
            assertNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "C:\\drive\\path.txt"))
            assertNotNull(AndroidBackupArchiveHelper.resolveSafeZipEntry(stagingDir, "attachments/ok.pdf"))

            val zipBytes = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":2,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "attachments/../../escape.txt" to "pwn".toByteArray()
            )
            val extraction = AndroidBackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(zipBytes),
                stagingDir = File(tempRoot, "extract"),
                currentSchemaVersion = 2L
            )
            assertTrue(extraction is AndroidBackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(extraction.reason.contains("Unsafe archive entry path", ignoreCase = true))
            assertTrue(!File(tempRoot, "escape.txt").exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun extractAndValidateArchiveRejectsInvalidManifestOrDatabaseHeader() {
        val tempRoot = createTempDirectory("boardbuddy-invalid-archive").toFile()
        try {
            val missingManifest = buildZipBytes(
                "boardbuddy.db" to AndroidBackupArchiveHelper.sqliteHeaderBytes
            )
            val res1 = AndroidBackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(missingManifest),
                stagingDir = File(tempRoot, "s1"),
                currentSchemaVersion = 2L
            )
            assertTrue(res1 is AndroidBackupArchiveHelper.ExtractionResult.Failure)

            val futureSchema = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":99,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "boardbuddy.db" to AndroidBackupArchiveHelper.sqliteHeaderBytes
            )
            val res2 = AndroidBackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(futureSchema),
                stagingDir = File(tempRoot, "s2"),
                currentSchemaVersion = 2L
            )
            assertTrue(res2 is AndroidBackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(res2.reason.contains("newer", ignoreCase = true))

            val badSqliteHeader = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":2,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "boardbuddy.db" to "NOT A SQLITE FILE!!".toByteArray()
            )
            val res3 = AndroidBackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(badSqliteHeader),
                stagingDir = File(tempRoot, "s3"),
                currentSchemaVersion = 2L
            )
            assertTrue(res3 is AndroidBackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(res3.reason.contains("SQLite", ignoreCase = true))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun validateSqliteMetadataEnforcesIntegrityVersionAndRequiredTables() {
        val allTables = AndroidBackupArchiveHelper.requiredTables

        assertNull(
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 2L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "corrupt page 4",
                dbUserVersion = 2L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 0L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 3L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            AndroidBackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 2L,
                tables = allTables - "note",
                currentSchemaVersion = 2L
            )
        )
    }

    private fun buildZipBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
