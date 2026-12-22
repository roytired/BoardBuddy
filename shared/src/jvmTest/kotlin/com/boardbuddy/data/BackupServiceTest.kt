package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AssignmentDraft
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NoteDraft
import com.boardbuddy.model.ScheduleBlockDraft
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.sql.DriverManager
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BackupServiceTest {

    @Test
    fun fullRoundTripExportModifyWipeAndReplaceRestorePreservesAllDataAndAttachments() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-backup-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val sourceDir = File(tempRoot, "source").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val exportZip = File(tempRoot, "my-semester.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            // 1. Seed rich state across all Milestone 1-5 tables + a real binary attachment
            val db1 = BoardBuddyDatabase(driver)
            val subjectRepo1 = SqlDelightSubjectRepository(db1)
            val scheduleRepo1 = SqlDelightScheduleRepository(db1)
            val assignmentRepo1 = SqlDelightAssignmentRepository(db1)
            val noteRepo1 = SqlDelightNoteRepository(db1)
            val attachmentRepo1 = SqlDelightAttachmentRepository(db1, attachmentsDir.absolutePath)
            val settingsRepo1 = SqlDelightSettingsRepository(db1)

            val subject = subjectRepo1.createSubject(
                SubjectDraft(code = "CS 301", name = "Operating Systems", colorHex = "#1565C0")
            )
            scheduleRepo1.createBlock(
                ScheduleBlockDraft(
                    subjectId = subject.id,
                    title = "OS Lecture",
                    isRecurring = true,
                    dayOfWeek = 1,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60 + 30,
                    colorHex = subject.colorHex
                )
            )
            assignmentRepo1.createAssignment(
                AssignmentDraft(
                    subjectId = subject.id,
                    title = "Scheduler Lab",
                    dueDate = LocalDate(2026, 12, 22)
                )
            )
            val note = noteRepo1.createNote(
                NoteDraft(
                    title = "Kernel Notes",
                    contentMarkdown = "# Threads\n- [ ] Review mutexes",
                    subjectId = subject.id
                )
            )
            val originalBytes = byteArrayOf(10, 20, 30, 40, 50, 60)
            val sourceFile = File(sourceDir, "syllabus.pdf").apply { writeBytes(originalBytes) }
            val importOutcome = attachmentRepo1.importAndLinkFile(
                sourcePath = sourceFile.absolutePath,
                targetType = AttachmentTargetType.NOTE,
                targetId = note.id
            )
            assertTrue(importOutcome is AttachmentImportOutcome.Success)
            val storedFilename = importOutcome.attachment.storedFilename
            settingsRepo1.updateSettings { it.copy(defaultClassReminderMinutes = 30) }

            // 2. Export .boardbuddy backup
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = exportZip.absolutePath,
                nowMillis = 123_456L
            )
            assertTrue(exportRes is BackupExportResult.Success, "Export failed: $exportRes")
            assertEquals(1, exportRes.attachmentCount)
            assertTrue(exportZip.exists() && exportZip.length() > 0L)

            // 3. Wipe/modify live state so we prove Replace Restore brings original data back
            noteRepo1.deleteNote(note.id)
            subjectRepo1.deleteSubject(subject.id)
            attachmentRepo1.cleanupLinksForDeletedTarget(AttachmentTargetType.NOTE, note.id)
            subjectRepo1.createSubject(SubjectDraft(code = "TEMP 999", name = "Temporary Course"))
            assertFalse(File(attachmentsDir, storedFilename).exists())

            // 4. Replace Restore (must close active driver before swap, save safety backup, then reopen)
            var closedCalled = false
            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackup(
                zipPath = exportZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    closedCalled = true
                    driver.close()
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 789_000L
            )

            assertTrue(restoreRes is BackupRestoreResult.Success, "Restore failed: $restoreRes")
            assertTrue(closedCalled)
            assertTrue(reopenedCalled)
            assertEquals(1, restoreRes.restoredAttachmentCount)
            val safetyPath = restoreRes.safetyBackupPath
            assertNotNull(safetyPath)
            assertTrue(File(safetyPath).exists())

            // 5. Assert restored database & attachments match original snapshot
            val db2 = BoardBuddyDatabase(driver)
            val subjectsAfter = SqlDelightSubjectRepository(db2).observeSubjectsWithStats().first()
            assertEquals(1, subjectsAfter.size)
            assertEquals("CS 301", subjectsAfter.first().subject.code)
            assertEquals(1, SqlDelightScheduleRepository(db2).observeAllBlocks().first().size)
            assertEquals(1, SqlDelightAssignmentRepository(db2).observeAllAssignments().first().size)
            assertEquals(1, SqlDelightNoteRepository(db2).observeAllNotes().first().size)
            assertEquals(30, SqlDelightSettingsRepository(db2).getSettings().defaultClassReminderMinutes)

            val restoredFile = File(attachmentsDir, storedFilename)
            assertTrue(restoredFile.exists())
            assertContentEquals(originalBytes, restoredFile.readBytes())
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun invalidBackupArchiveFailsSafelyWithoutClosingActiveDriver() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-bad-backup").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val corruptZip = File(tempRoot, "corrupt.boardbuddy").apply { writeText("not a zip") }

        val driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val subjectRepo = SqlDelightSubjectRepository(BoardBuddyDatabase(driver))
            subjectRepo.createSubject(SubjectDraft(code = "MATH 10", name = "Linear Algebra"))

            var closedCalled = false
            val res = BackupService.restoreBackup(
                zipPath = corruptZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = { closedCalled = true },
                reopenDriver = {}
            )

            assertTrue(res is BackupRestoreResult.Failure)
            assertFalse(closedCalled)
            assertEquals(1, subjectRepo.observeSubjectsWithStats().first().size)
        } finally {
            driver.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun restoreRollbackOnReopenFailureRestoresOriginalDatabaseAndAttachments() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            // 1. Seed initial state & export backupZip
            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            // 2. Replace live state with NEW data & attachment before attempting restore
            val subRepo = SqlDelightSubjectRepository(db1)
            val createdLive = subRepo.createSubject(SubjectDraft(code = "LIVE 99", name = "Active Course"))
            val liveAttFile = File(attachmentsDir, "live-marker.txt").apply { writeText("keep-me") }
            assertTrue(liveAttFile.exists())

            // 3. Simulate failure on first reopenDriver() (swap failure); rollback will reopen second time
            var reopenCalls = 0
            val restoreRes = BackupService.restoreBackup(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    driver.close()
                },
                reopenDriver = {
                    reopenCalls++
                    if (reopenCalls == 1) {
                        error("Simulated driver open failure")
                    }
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L
            )

            assertTrue(restoreRes is BackupRestoreResult.Failure)
            assertEquals(2, reopenCalls)

            // Live data & attachment must still be intact after rollback
            val dbAfterRollback = BoardBuddyDatabase(driver)
            val subjects = SqlDelightSubjectRepository(dbAfterRollback).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == createdLive.id && it.subject.code == "LIVE 99" })
            assertTrue(liveAttFile.exists())
            assertEquals("keep-me", liveAttFile.readText())
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun backupRejectsDatabaseWithInvalidOrNewerPragmaUserVersion() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-version-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val baseZip = File(tempRoot, "base.boardbuddy")
        val zeroVersionZip = File(tempRoot, "zero-ver.boardbuddy")
        val futureVersionZip = File(tempRoot, "future-ver.boardbuddy")

        val driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            SqlDelightSubjectRepository(BoardBuddyDatabase(driver))
                .createSubject(SubjectDraft(code = "CS 101", name = "Intro"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = baseZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            rewriteDbPragmaVersionInZip(baseZip, zeroVersionZip, userVersion = 0, tempRoot)
            rewriteDbPragmaVersionInZip(baseZip, futureVersionZip, userVersion = 99, tempRoot)

            var closedCalled = false
            val zeroRes = BackupService.restoreBackup(
                zipPath = zeroVersionZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = { closedCalled = true },
                reopenDriver = {}
            )
            assertTrue(zeroRes is BackupRestoreResult.Failure)
            assertTrue(
                zeroRes.reason.contains("invalid schema version", ignoreCase = true),
                "Unexpected failure reason for schema 0: ${zeroRes.reason}"
            )
            assertFalse(closedCalled)

            val futureRes = BackupService.restoreBackup(
                zipPath = futureVersionZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = { closedCalled = true },
                reopenDriver = {}
            )
            assertTrue(futureRes is BackupRestoreResult.Failure)
            assertTrue(
                futureRes.reason.contains("newer", ignoreCase = true),
                "Unexpected failure reason for future schema: ${futureRes.reason}"
            )
            assertFalse(closedCalled)
        } finally {
            driver.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun restoreRollbackWithLockedAttachmentReopensDriverAndRestoresUnlockedFiles() = runTest {
        val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        if (!isWindows) return@runTest

        val tempRoot = createTempDirectory("boardbuddy-locked-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        var lockProcess: Process? = null
        try {
            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            val createdLive = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "LIVE 99", name = "Active Course"))

            val beforeFile = File(attachmentsDir, "a-before.txt").apply { writeText("before") }
            val targetLockedFile = File(attachmentsDir, "m-locked.pdf").apply { writeText("locked") }
            val afterFile = File(attachmentsDir, "z-after.txt").apply { writeText("after") }

            // Hold an external Windows read handle with FileShare.Read (no Delete share) so safety backup can read it
            // while deleteRecursively() and overwrite rollback fail on the locked file.
            val process = ProcessBuilder(
                "powershell", "-NoProfile", "-NonInteractive", "-Command",
                "\$fs = [System.IO.File]::Open(\$env:LOCK_TARGET, [System.IO.FileMode]::Open, [System.IO.FileAccess]::Read, [System.IO.FileShare]::Read); " +
                    "try { [Console]::WriteLine('LOCKED'); [Console]::Out.Flush(); [Console]::In.ReadLine() | Out-Null } finally { \$fs.Dispose() }"
            ).apply {
                environment()["LOCK_TARGET"] = targetLockedFile.absolutePath
                redirectErrorStream(true)
            }.start()
            lockProcess = process
            val readyLine = process.inputStream.bufferedReader().readLine()
            assertEquals("LOCKED", readyLine, "Failed to acquire Windows file lock on attachment")

            var closedCalled = false
            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackup(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    closedCalled = true
                    driver.close()
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L
            )

            assertTrue(restoreRes is BackupRestoreResult.Failure, "Expected restore failure, got $restoreRes")
            assertTrue(
                restoreRes.reason.contains("clear existing attachments", ignoreCase = true),
                "Unexpected failure reason: ${restoreRes.reason}"
            )
            assertTrue(closedCalled)
            assertTrue(reopenedCalled)

            val dbAfterRollback = BoardBuddyDatabase(driver)
            val subjects = SqlDelightSubjectRepository(dbAfterRollback).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == createdLive.id && it.subject.code == "LIVE 99" })

            assertTrue(beforeFile.exists())
            assertEquals("before", beforeFile.readText())
            assertTrue(targetLockedFile.exists())
            assertEquals("locked", targetLockedFile.readText())
            assertTrue(afterFile.exists())
            assertEquals("after", afterFile.readText())
        } finally {
            runCatching {
                lockProcess?.outputStream?.close()
                if (lockProcess?.waitFor(5, TimeUnit.SECONDS) == false) {
                    lockProcess.destroyForcibly()
                    lockProcess.waitFor(5, TimeUnit.SECONDS)
                }
            }
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun restoreReopensDriverWhenCloseActiveDriverThrows() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-close-fail-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val db1 = BoardBuddyDatabase(driver)
            val liveSubject = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "LIVE 101", name = "Live Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackup(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    driver.close()
                    throw IllegalStateException("Simulated close failure")
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L
            )

            assertTrue(restoreRes is BackupRestoreResult.Failure)
            assertTrue(reopenedCalled)

            val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(driver)).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == liveSubject.id && it.subject.code == "LIVE 101" })
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun walModeRollbackPreservesCommittedDataWhenReopenFails() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-wal-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            // Switch live DB into WAL mode (matching Android 9+ SQLite defaults)
            DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("PRAGMA journal_mode = WAL").close()
                }
            }

            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            val walLiveSubject = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "WAL 202", name = "WAL Course"))

            var reopenCalls = 0
            val restoreRes = BackupService.restoreBackup(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = { driver.close() },
                reopenDriver = {
                    reopenCalls++
                    if (reopenCalls == 1) error("Simulated reopen failure")
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L
            )

            assertTrue(restoreRes is BackupRestoreResult.Failure)
            assertEquals(2, reopenCalls)
            val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(driver)).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == walLiveSubject.id && it.subject.code == "WAL 202" })
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun restoreRejectsZipSlipEntriesWithoutClosingDriverOrWritingOutsideStaging() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-jvm-zipslip-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)

        try {
            val badEntries = listOf(
                "../evil.txt",
                "..\\win.txt",
                "/abs.txt",
                "C:\\drive.txt",
                "attachments/bad\u0000.pdf"
            )
            for ((index, badEntry) in badEntries.withIndex()) {
                val badZip = File(tempRoot, "bad-$index.boardbuddy")
                ZipOutputStream(FileOutputStream(badZip)).use { zos ->
                    zos.putNextEntry(ZipEntry("manifest.json"))
                    zos.write(
                        """{"formatVersion":1,"schemaVersion":1,"createdAtEpochMillis":1000,"attachmentCount":0}"""
                            .toByteArray()
                    )
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry(badEntry))
                    zos.write("pwn".toByteArray())
                    zos.closeEntry()
                }

                var closedCalled = false
                val res = BackupService.restoreBackup(
                    zipPath = badZip.absolutePath,
                    dbPath = dbFile.absolutePath,
                    attachmentsDir = attachmentsDir.absolutePath,
                    backupsDir = backupsDir.absolutePath,
                    closeActiveDriver = { closedCalled = true },
                    reopenDriver = {}
                )
                assertTrue(res is BackupRestoreResult.Failure, "Expected failure for entry '$badEntry', got $res")
                assertTrue(
                    res.reason.contains("Unsafe archive entry path", ignoreCase = true),
                    "Unexpected reason for entry '$badEntry': ${res.reason}"
                )
                assertFalse(closedCalled, "Driver must not be closed for unsafe entry '$badEntry'")
            }
            assertFalse(File(tempRoot, "evil.txt").exists())
            assertFalse(File(tempRoot, "win.txt").exists())
        } finally {
            driver.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun partialDbRollbackCopyFailureAfterCloseDoesNotOverwriteLiveDbAndReopensDriver() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-partial-db-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            val liveSubject = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "LIVE 55", name = "Live Course"))
            val liveAtt = File(attachmentsDir, "keep.txt").apply { writeText("keep-live") }

            var closedCalled = false
            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackupWithHooks(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    closedCalled = true
                    driver.close()
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L,
                copyDbToRollback = { _, rollbackDb ->
                    rollbackDb.writeText("CORRUPT_PARTIAL_DB")
                    throw IOException("Simulated DB rollback copy failure")
                }
            )

            assertTrue(closedCalled, "Expected closeActiveDriver() to be called")
            assertTrue(reopenedCalled, "Expected reopenDriver() to be called after rollback failure")
            assertTrue(restoreRes is BackupRestoreResult.Failure, "Expected Failure, got $restoreRes")
            assertTrue(restoreRes.reason.contains("Simulated DB rollback copy failure"))

            // Untouched live DB must NOT be overwritten with CORRUPT_PARTIAL_DB
            val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(driver)).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == liveSubject.id && it.subject.code == "LIVE 55" })
            assertTrue(liveAtt.exists())
            assertEquals("keep-live", liveAtt.readText())
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun partialAttachmentRollbackCopyFailureAfterCloseDoesNotWipeLiveAttachmentsAndReopensDriver() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-partial-att-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            val liveSubject = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "LIVE 55", name = "Live Course"))
            val beforeFile = File(attachmentsDir, "a-before.txt").apply { writeText("before") }
            val middleFile = File(attachmentsDir, "m-middle.bin").apply { writeText("middle") }
            val afterFile = File(attachmentsDir, "z-after.txt").apply { writeText("after") }

            var closedCalled = false
            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackupWithHooks(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    closedCalled = true
                    driver.close()
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L,
                copyAttachmentsToRollback = { liveAtt, rollbackAtt ->
                    rollbackAtt.mkdirs()
                    File(liveAtt, "a-before.txt").copyTo(File(rollbackAtt, "a-before.txt"), overwrite = true)
                    throw IOException("Simulated attachment rollback copy failure")
                }
            )

            assertTrue(closedCalled, "Expected closeActiveDriver() to be called")
            assertTrue(reopenedCalled, "Expected reopenDriver() to be called after rollback failure")
            assertTrue(restoreRes is BackupRestoreResult.Failure, "Expected Failure, got $restoreRes")
            assertTrue(restoreRes.reason.contains("Simulated attachment rollback copy failure"))

            // Untouched live attachments must NOT be wiped by the incomplete rollback directory
            assertTrue(beforeFile.exists())
            assertEquals("before", beforeFile.readText())
            assertTrue(middleFile.exists())
            assertEquals("middle", middleFile.readText())
            assertTrue(afterFile.exists())
            assertEquals("after", afterFile.readText())

            val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(driver)).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == liveSubject.id && it.subject.code == "LIVE 55" })
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun midSwapAttachmentCopyFailureAfterMutationRollsBackBothDbAndAttachmentsAndReopensDriver() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-midswap-rollback-test").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "initial.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val db1 = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db1).createSubject(SubjectDraft(code = "OLD 100", name = "Old Course"))
            File(attachmentsDir, "restored-1.txt").writeText("r1")
            File(attachmentsDir, "restored-2.txt").writeText("r2")
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 1000L
            )
            assertTrue(exportRes is BackupExportResult.Success)

            // Replace live attachments & DB state before attempting restore
            attachmentsDir.deleteRecursively()
            attachmentsDir.mkdirs()
            val liveSubject = SqlDelightSubjectRepository(db1)
                .createSubject(SubjectDraft(code = "LIVE 55", name = "Live Course"))
            val beforeFile = File(attachmentsDir, "a-before.txt").apply { writeText("live-before") }
            val afterFile = File(attachmentsDir, "z-after.txt").apply { writeText("live-after") }

            var closedCalled = false
            var reopenedCalled = false
            val restoreRes = BackupService.restoreBackupWithHooks(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = {
                    closedCalled = true
                    driver.close()
                },
                reopenDriver = {
                    reopenedCalled = true
                    driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
                },
                nowMillis = 2000L,
                copyRestoredAttachments = { stagedFiles, liveAtt ->
                    val first = stagedFiles.sortedBy { it.name }.first()
                    first.copyTo(File(liveAtt, first.name), overwrite = true)
                    throw IOException("Simulated disk full during swap")
                }
            )

            assertTrue(closedCalled, "Expected closeActiveDriver() to be called")
            assertTrue(reopenedCalled, "Expected reopenDriver() to be called after rollback")
            assertTrue(restoreRes is BackupRestoreResult.Failure, "Expected Failure, got $restoreRes")
            assertTrue(restoreRes.reason.contains("Simulated disk full during swap"))

            // Both DB and attachments must roll back to live state, removing partial restored-1.txt
            val subjects = SqlDelightSubjectRepository(BoardBuddyDatabase(driver)).observeSubjectsWithStats().first()
            assertTrue(subjects.any { it.subject.id == liveSubject.id && it.subject.code == "LIVE 55" })
            assertTrue(beforeFile.exists())
            assertEquals("live-before", beforeFile.readText())
            assertTrue(afterFile.exists())
            assertEquals("live-after", afterFile.readText())
            assertFalse(File(attachmentsDir, "restored-1.txt").exists())
            assertFalse(File(attachmentsDir, "restored-2.txt").exists())
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }

    private fun rewriteDbPragmaVersionInZip(
        sourceZip: File,
        targetZip: File,
        userVersion: Int,
        tempRoot: File
    ) {
        val scratch = File(tempRoot, "rewrite-$userVersion").apply { mkdirs() }
        val extractedDb = File(scratch, "boardbuddy.db")
        ZipInputStream(FileInputStream(sourceZip)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "boardbuddy.db") {
                    FileOutputStream(extractedDb).use { out -> zis.copyTo(out) }
                }
                entry = zis.nextEntry
            }
        }
        DriverManager.getConnection("jdbc:sqlite:${extractedDb.absolutePath}").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("PRAGMA user_version = $userVersion")
            }
        }
        ZipOutputStream(FileOutputStream(targetZip)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(
                """{"formatVersion":1,"schemaVersion":1,"createdAtEpochMillis":1000,"attachmentCount":0}"""
                    .toByteArray()
            )
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("boardbuddy.db"))
            FileInputStream(extractedDb).use { it.copyTo(zos) }
            zos.closeEntry()
        }
    }

    @Test
    fun jvmRestoreRollbackIsolatesDbAndAttachmentRecoveryOnFailure() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-jvm-isolated-rollback").toFile()
        val dataDir = File(tempRoot, "data").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val backupsDir = File(tempRoot, "backups").apply { mkdirs() }
        val dbFile = File(dataDir, "boardbuddy.db")
        val backupZip = File(tempRoot, "backup.boardbuddy")

        var driver = DatabaseDriverFactory().createDriver(dbFile.absolutePath)
        try {
            val db = BoardBuddyDatabase(driver)
            SqlDelightSubjectRepository(db).createSubject(SubjectDraft(code = "CS 201", name = "Algorithms"))
            val stagedAtt = File(attachmentsDir, "restored.txt").apply { writeText("new-file") }
            val exportRes = BackupService.exportBackup(
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                outputZipPath = backupZip.absolutePath,
                nowMillis = 2000L
            )
            assertTrue(exportRes is BackupExportResult.Success)
            stagedAtt.delete()

            val origFile = File(attachmentsDir, "orig.txt").apply { writeText("orig-data") }
            var reopenCalls = 0
            val res = BackupService.restoreBackup(
                zipPath = backupZip.absolutePath,
                dbPath = dbFile.absolutePath,
                attachmentsDir = attachmentsDir.absolutePath,
                backupsDir = backupsDir.absolutePath,
                closeActiveDriver = { driver.close() },
                reopenDriver = {
                    reopenCalls++
                    if (reopenCalls == 1) {
                        // Force DB rollback copy failure by replacing liveDb with a non-empty directory
                        // while ensuring attachment rollback still runs independently.
                        dbFile.delete()
                        dbFile.mkdirs()
                        File(dbFile, "blocker").writeText("block")
                        throw java.io.IOException("Simulated reopen failure")
                    }
                }
            )
            assertTrue(res is BackupRestoreResult.Failure)
            assertEquals(2, reopenCalls)
            assertTrue(origFile.exists(), "Attachment rollback must still restore orig.txt even if DB rollback fails")
            assertEquals("orig-data", origFile.readText())
            assertFalse(File(attachmentsDir, "restored.txt").exists())
        } finally {
            runCatching { driver.close() }
            tempRoot.deleteRecursively()
        }
    }
}
