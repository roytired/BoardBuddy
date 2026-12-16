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
}
