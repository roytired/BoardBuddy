package com.boardbuddy.data

import com.boardbuddy.model.BackupManifest
import com.boardbuddy.model.BackupRestoreResult
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupArchiveHelperTest {

    @Test
    fun packAndExtractRoundTripPreservesManifestDatabaseAndAttachments() {
        val tempRoot = createTempDirectory("boardbuddy-archive-test").toFile()
        try {
            val snapshotDb = File(tempRoot, "snapshot.db").apply {
                writeBytes(BackupArchiveHelper.sqliteHeaderBytes + byteArrayOf(1, 2, 3, 4))
            }
            val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
            val att1 = File(attachmentsDir, "a.png").apply { writeBytes(byteArrayOf(10, 20, 30)) }
            val att2 = File(attachmentsDir, "b.pdf").apply { writeBytes(byteArrayOf(40, 50)) }
            val outputZip = File(tempRoot, "export.boardbuddy")

            val count = BackupArchiveHelper.packArchive(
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
                BackupArchiveHelper.extractAndValidateArchive(
                    zipInput = input,
                    stagingDir = stagingDir,
                    currentSchemaVersion = 2L
                )
            }

            assertTrue(result is BackupArchiveHelper.ExtractionResult.Success, "Unexpected result: $result")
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

            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "../evil.txt"))
            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "attachments/../../escape.db"))
            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "..\\windows-escape.txt"))
            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "/absolute/path.txt"))
            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "C:\\drive\\path.txt"))
            assertNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "attachments/bad\u0000.pdf"))
            assertNotNull(BackupArchiveHelper.resolveSafeZipEntry(stagingDir, "attachments/ok.pdf"))

            val zipBytes = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":2,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "attachments/../../escape.txt" to "pwn".toByteArray()
            )
            val extraction = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(zipBytes),
                stagingDir = File(tempRoot, "extract"),
                currentSchemaVersion = 2L
            )
            assertTrue(extraction is BackupArchiveHelper.ExtractionResult.Failure)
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
                "boardbuddy.db" to BackupArchiveHelper.sqliteHeaderBytes
            )
            val res1 = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(missingManifest),
                stagingDir = File(tempRoot, "s1"),
                currentSchemaVersion = 2L
            )
            assertTrue(res1 is BackupArchiveHelper.ExtractionResult.Failure)

            val futureSchema = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":99,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "boardbuddy.db" to BackupArchiveHelper.sqliteHeaderBytes
            )
            val res2 = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(futureSchema),
                stagingDir = File(tempRoot, "s2"),
                currentSchemaVersion = 2L
            )
            assertTrue(res2 is BackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(res2.reason.contains("newer", ignoreCase = true))

            val badSqliteHeader = buildZipBytes(
                "manifest.json" to """{"formatVersion":1,"schemaVersion":2,"createdAtEpochMillis":1,"attachmentCount":0}""".toByteArray(),
                "boardbuddy.db" to "NOT A SQLITE FILE!!".toByteArray()
            )
            val res3 = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(badSqliteHeader),
                stagingDir = File(tempRoot, "s3"),
                currentSchemaVersion = 2L
            )
            assertTrue(res3 is BackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(res3.reason.contains("SQLite", ignoreCase = true))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun validateSqliteMetadataEnforcesIntegrityVersionAndRequiredTables() {
        val allTables = BackupArchiveHelper.requiredTables

        assertNull(
            BackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 2L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            BackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "corrupt page 4",
                dbUserVersion = 2L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            BackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 0L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            BackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 3L,
                tables = allTables,
                currentSchemaVersion = 2L
            )
        )
        assertNotNull(
            BackupArchiveHelper.validateSqliteMetadata(
                integrityResult = "ok",
                dbUserVersion = 2L,
                tables = allTables - "note",
                currentSchemaVersion = 2L
            )
        )
    }

    @Test
    fun executeRestoreSwapGuardsPartialRollbackCopiesAndRollsBackMidSwapFailures() = runTest {
        val manifest = BackupManifest(
            formatVersion = 1,
            schemaVersion = 2L,
            createdAtEpochMillis = 1234L,
            attachmentCount = 2
        )

        // 1. Partial DB rollback copy failure after closeActiveDriver must not overwrite liveDb
        val root1 = createTempDirectory("boardbuddy-android-swap-db-fail").toFile()
        try {
            val liveDb = File(root1, "boardbuddy.db").apply { writeText("LIVE_DB") }
            val stagedDb = File(root1, "staging/boardbuddy.db").apply {
                parentFile?.mkdirs()
                writeText("STAGED_DB")
            }
            val liveAtt = File(root1, "attachments").apply { mkdirs() }
            File(liveAtt, "keep.txt").writeText("keep")
            var closed = false
            var reopened = false

            val res = BackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = File(root1, "staging"),
                rollbackDir = File(root1, "rollback").apply { mkdirs() },
                liveDb = liveDb,
                liveAttachments = liveAtt,
                safetyBackupPath = null,
                closeActiveDriver = { closed = true },
                reopenDriver = { reopened = true },
                copyDbToRollback = { _, rollbackDb ->
                    rollbackDb.writeText("CORRUPT_PARTIAL_DB")
                    throw IOException("Simulated DB rollback copy failure")
                }
            )
            assertTrue(closed)
            assertTrue(reopened)
            assertTrue(res is BackupRestoreResult.Failure)
            assertEquals("LIVE_DB", liveDb.readText())
            assertEquals("keep", File(liveAtt, "keep.txt").readText())
        } finally {
            root1.deleteRecursively()
        }

        // 2. Partial attachment rollback copy failure after closeActiveDriver must not wipe liveAttachments
        val root2 = createTempDirectory("boardbuddy-android-swap-att-fail").toFile()
        try {
            val liveDb = File(root2, "boardbuddy.db").apply { writeText("LIVE_DB") }
            val stagedDb = File(root2, "staging/boardbuddy.db").apply {
                parentFile?.mkdirs()
                writeText("STAGED_DB")
            }
            val liveAtt = File(root2, "attachments").apply { mkdirs() }
            val before = File(liveAtt, "a-before.txt").apply { writeText("before") }
            val middle = File(liveAtt, "m-middle.bin").apply { writeText("middle") }
            val after = File(liveAtt, "z-after.txt").apply { writeText("after") }
            var closed = false
            var reopened = false

            val res = BackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = File(root2, "staging"),
                rollbackDir = File(root2, "rollback").apply { mkdirs() },
                liveDb = liveDb,
                liveAttachments = liveAtt,
                safetyBackupPath = null,
                closeActiveDriver = { closed = true },
                reopenDriver = { reopened = true },
                copyAttachmentsToRollback = { src, dst ->
                    dst.mkdirs()
                    File(src, "a-before.txt").copyTo(File(dst, "a-before.txt"), overwrite = true)
                    throw IOException("Simulated attachment rollback copy failure")
                }
            )
            assertTrue(closed)
            assertTrue(reopened)
            assertTrue(res is BackupRestoreResult.Failure)
            assertEquals("LIVE_DB", liveDb.readText())
            assertEquals("before", before.readText())
            assertEquals("middle", middle.readText())
            assertEquals("after", after.readText())
        } finally {
            root2.deleteRecursively()
        }

        // 3. Mid-swap attachment failure after DB & attachment mutation must roll back both and reopen driver
        val root3 = createTempDirectory("boardbuddy-android-swap-mid-fail").toFile()
        try {
            val liveDb = File(root3, "boardbuddy.db").apply { writeText("LIVE_DB") }
            val stagingDir = File(root3, "staging").apply { mkdirs() }
            val stagedDb = File(stagingDir, "boardbuddy.db").apply { writeText("STAGED_DB") }
            val stagedAttDir = File(stagingDir, "attachments").apply { mkdirs() }
            File(stagedAttDir, "restored-1.txt").writeText("r1")
            File(stagedAttDir, "restored-2.txt").writeText("r2")
            val liveAtt = File(root3, "attachments").apply { mkdirs() }
            File(liveAtt, "a-before.txt").writeText("live-before")
            File(liveAtt, "z-after.txt").writeText("live-after")
            var closed = false
            var reopened = false

            val res = BackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = stagingDir,
                rollbackDir = File(root3, "rollback").apply { mkdirs() },
                liveDb = liveDb,
                liveAttachments = liveAtt,
                safetyBackupPath = null,
                closeActiveDriver = { closed = true },
                reopenDriver = { reopened = true },
                copyRestoredAttachments = { stagedFiles, dst ->
                    val first = stagedFiles.sortedBy { it.name }.first()
                    first.copyTo(File(dst, first.name), overwrite = true)
                    throw IOException("Simulated disk full during swap")
                }
            )
            assertTrue(closed)
            assertTrue(reopened)
            assertTrue(res is BackupRestoreResult.Failure)
            assertEquals("LIVE_DB", liveDb.readText())
            assertEquals("live-before", File(liveAtt, "a-before.txt").readText())
            assertEquals("live-after", File(liveAtt, "z-after.txt").readText())
            assertFalse(File(liveAtt, "restored-1.txt").exists())
            assertFalse(File(liveAtt, "restored-2.txt").exists())
        } finally {
            root3.deleteRecursively()
        }

        // 4. Isolated rollback: if DB rollback encounters a failure (e.g. directory blocking liveDb copy),
        //    attachment rollback must still execute and restore original files.
        val root4 = createTempDirectory("boardbuddy-android-swap-isolated-rollback").toFile()
        try {
            val liveDb = File(root4, "boardbuddy.db").apply { writeText("LIVE_DB") }
            val stagingDir = File(root4, "staging").apply { mkdirs() }
            val stagedDb = File(stagingDir, "boardbuddy.db").apply { writeText("STAGED_DB") }
            val stagedAttDir = File(stagingDir, "attachments").apply { mkdirs() }
            File(stagedAttDir, "new.txt").writeText("new")
            val liveAtt = File(root4, "attachments").apply { mkdirs() }
            File(liveAtt, "orig.txt").writeText("orig")
            var reopenAttempts = 0

            val res = BackupArchiveHelper.executeRestoreSwap(
                manifest = manifest,
                stagedDb = stagedDb,
                stagingDir = stagingDir,
                rollbackDir = File(root4, "rollback").apply { mkdirs() },
                liveDb = liveDb,
                liveAttachments = liveAtt,
                safetyBackupPath = null,
                closeActiveDriver = {},
                reopenDriver = {
                    reopenAttempts++
                    if (reopenAttempts == 1) {
                        // Make rollback DB unreadable/missing to force DB rollback branch to fail
                        File(root4, "rollback/boardbuddy.db").delete()
                        File(root4, "rollback/boardbuddy.db").mkdirs()
                        throw IOException("Simulated lazy SQLite open failure")
                    }
                }
            )
            assertTrue(res is BackupRestoreResult.Failure)
            assertEquals(2, reopenAttempts)
            assertTrue(File(liveAtt, "orig.txt").exists())
            assertEquals("orig", File(liveAtt, "orig.txt").readText())
            assertFalse(File(liveAtt, "new.txt").exists())
        } finally {
            root4.deleteRecursively()
        }
    }

    @Test
    fun extractAndValidateArchiveEnforcesEntryCountAndSizeCaps() {
        val tempRoot = createTempDirectory("boardbuddy-zip-caps-test").toFile()
        try {
            val manifestBytes =
                """{"formatVersion":1,"schemaVersion":2,"createdAtEpochMillis":1,"attachmentCount":1}"""
                    .toByteArray()
            val payload = ByteArray(1024) { 7 }

            val tooManyEntriesZip = buildZipBytes(
                "manifest.json" to manifestBytes,
                "boardbuddy.db" to BackupArchiveHelper.sqliteHeaderBytes,
                "attachments/a.bin" to byteArrayOf(1),
                "attachments/b.bin" to byteArrayOf(2)
            )
            val entryCapRes = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(tooManyEntriesZip),
                stagingDir = File(tempRoot, "cap-entries"),
                currentSchemaVersion = 2L,
                maxEntries = 3
            )
            assertTrue(entryCapRes is BackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(entryCapRes.reason.contains("entry count", ignoreCase = true))

            val oversizedEntryZip = buildZipBytes(
                "manifest.json" to manifestBytes,
                "boardbuddy.db" to BackupArchiveHelper.sqliteHeaderBytes,
                "attachments/big.bin" to payload
            )
            val singleCapRes = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(oversizedEntryZip),
                stagingDir = File(tempRoot, "cap-entry-bytes"),
                currentSchemaVersion = 2L,
                maxEntryBytes = 512L
            )
            assertTrue(singleCapRes is BackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(singleCapRes.reason.contains("maximum allowed size", ignoreCase = true))

            val oversizedTotalZip = buildZipBytes(
                "manifest.json" to manifestBytes,
                "boardbuddy.db" to BackupArchiveHelper.sqliteHeaderBytes,
                "attachments/p1.bin" to ByteArray(400) { 1 },
                "attachments/p2.bin" to ByteArray(400) { 2 }
            )
            val totalCapRes = BackupArchiveHelper.extractAndValidateArchive(
                zipInput = ByteArrayInputStream(oversizedTotalZip),
                stagingDir = File(tempRoot, "cap-total-bytes"),
                currentSchemaVersion = 2L,
                maxEntryBytes = 512L,
                maxTotalBytes = 700L
            )
            assertTrue(totalCapRes is BackupArchiveHelper.ExtractionResult.Failure)
            assertTrue(totalCapRes.reason.contains("extracted size", ignoreCase = true))
        } finally {
            tempRoot.deleteRecursively()
        }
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
