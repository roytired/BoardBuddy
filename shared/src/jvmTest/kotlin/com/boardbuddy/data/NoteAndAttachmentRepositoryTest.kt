package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.NoteDraft
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NoteAndAttachmentRepositoryTest {

    @Test
    fun noteCrudAndSubjectNoteCountWorkCleanly() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            var nextId = 1
            var now = 1_000L
            val subjectRepo = SqlDelightSubjectRepository(
                database = database,
                idProvider = { "sub-${nextId++}" },
                clockProvider = { now += 100L; now }
            )
            val noteRepo = SqlDelightNoteRepository(
                database = database,
                idProvider = { "note-${nextId++}" },
                clockProvider = { now += 100L; now }
            )

            val subject = subjectRepo.createSubject(
                SubjectDraft(code = "BIO 101", name = "Cell Biology", colorHex = "#2E7D32")
            )

            val note = noteRepo.createNote(
                NoteDraft(
                    title = "  Cell Membrane Notes  ",
                    contentMarkdown = "# Phospholipid Bilayer\n- [ ] Review osmosis",
                    subjectId = subject.id
                )
            )
            assertEquals("Cell Membrane Notes", note.title)
            assertEquals(1, subjectRepo.observeSubjectsWithStats().first().first().noteCount)

            val updated = noteRepo.updateNote(
                id = note.id,
                draft = NoteDraft(
                    title = "Cell Membrane Summary",
                    contentMarkdown = "# Phospholipid Bilayer\n- [x] Review osmosis",
                    subjectId = subject.id
                )
            )
            assertNotNull(updated)
            assertTrue(updated.contentMarkdown.contains("[x]"))

            assertTrue(noteRepo.deleteNote(note.id))
            assertEquals(0, subjectRepo.observeSubjectsWithStats().first().first().noteCount)
        } finally {
            driver.close()
        }
    }

    @Test
    fun attachmentGuardrailDeduplicationAndOrphanCleanupWork() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-att-test").toFile()
        val sourceDir = File(tempRoot, "source").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)

        try {
            val database = BoardBuddyDatabase(driver)
            var nextId = 1
            var now = 1_000L
            // Use a 1024-byte cap in test so oversized file rejection is fast and deterministic
            val attachmentRepo = SqlDelightAttachmentRepository(
                database = database,
                attachmentsDir = attachmentsDir.absolutePath,
                maxFileSizeBytes = 1024L,
                idProvider = { "att-${nextId++}" },
                clockProvider = { now += 100L; now }
            )

            val tooBigFile = File(sourceDir, "huge_lecture.pdf").apply {
                writeBytes(ByteArray(1500) { 1 })
            }
            val tooLargeOutcome = attachmentRepo.importAndLinkFile(
                sourcePath = tooBigFile.absolutePath,
                targetType = AttachmentTargetType.NOTE,
                targetId = "note-1"
            )
            assertTrue(tooLargeOutcome is AttachmentImportOutcome.TooLarge)
            assertTrue(attachmentsDir.listFiles().orEmpty().isEmpty())

            val validFile = File(sourceDir, "diagram.png").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
            }
            val firstImport = attachmentRepo.importAndLinkFile(
                sourcePath = validFile.absolutePath,
                targetType = AttachmentTargetType.NOTE,
                targetId = "note-1"
            )
            assertTrue(firstImport is AttachmentImportOutcome.Success)
            assertFalse(firstImport.deduplicated)
            val storedFile = File(attachmentsDir, firstImport.attachment.storedFilename)
            assertTrue(storedFile.exists())

            // Importing the same bytes onto an assignment deduplicates physical storage
            val secondFileSameBytes = File(sourceDir, "diagram_copy.png").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
            }
            val secondImport = attachmentRepo.importAndLinkFile(
                sourcePath = secondFileSameBytes.absolutePath,
                targetType = AttachmentTargetType.ASSIGNMENT,
                targetId = "asg-1"
            )
            assertTrue(secondImport is AttachmentImportOutcome.Success)
            assertTrue(secondImport.deduplicated)
            assertEquals(firstImport.attachment.id, secondImport.attachment.id)
            assertEquals(1, attachmentsDir.listFiles().orEmpty().size)

            // Deleting Note 1 unlinks it, but keeps the file because Assignment 1 still links it
            attachmentRepo.cleanupLinksForDeletedTarget(AttachmentTargetType.NOTE, "note-1")
            assertTrue(storedFile.exists())
            assertEquals(1, attachmentRepo.observeAllAttachments().first().size)

            // Deleting Assignment 1 removes the last link, deleting both DB row and stored file
            attachmentRepo.cleanupLinksForDeletedTarget(AttachmentTargetType.ASSIGNMENT, "asg-1")
            assertFalse(storedFile.exists())
            assertTrue(attachmentRepo.observeAllAttachments().first().isEmpty())
            assertTrue(attachmentRepo.observeAllLinks().first().isEmpty())
        } finally {
            driver.close()
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun reimportingVanishedFileRestoresDiskCopyWithoutUnlinkingExistingTargets() = runTest {
        val tempRoot = createTempDirectory("boardbuddy-att-restore-test").toFile()
        val sourceDir = File(tempRoot, "source").apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)

        try {
            val database = BoardBuddyDatabase(driver)
            var nextId = 1
            val attachmentRepo = SqlDelightAttachmentRepository(
                database = database,
                attachmentsDir = attachmentsDir.absolutePath,
                idProvider = { "att-${nextId++}" },
                clockProvider = { 1_000L }
            )

            val rawBytes = byteArrayOf(9, 8, 7, 6, 5, 4)
            val sourceFile = File(sourceDir, "notes.pdf").apply { writeBytes(rawBytes) }

            val first = attachmentRepo.importAndLinkFile(
                sourcePath = sourceFile.absolutePath,
                targetType = AttachmentTargetType.NOTE,
                targetId = "note-A"
            )
            assertTrue(first is AttachmentImportOutcome.Success)
            val storedFile = File(attachmentsDir, first.attachment.storedFilename)
            assertTrue(storedFile.exists())

            // Simulate the physical file disappearing externally while Note A still links to it
            assertTrue(storedFile.delete())
            assertFalse(storedFile.exists())

            // Re-importing onto Note B must restore the file on disk AND keep Note A's link intact
            val second = attachmentRepo.importAndLinkFile(
                sourcePath = sourceFile.absolutePath,
                targetType = AttachmentTargetType.NOTE,
                targetId = "note-B"
            )
            assertTrue(second is AttachmentImportOutcome.Success)
            assertTrue(second.deduplicated)
            assertEquals(first.attachment.id, second.attachment.id)
            assertTrue(storedFile.exists())
            assertEquals(rawBytes.toList(), storedFile.readBytes().toList())

            val links = attachmentRepo.observeAllLinks().first()
            assertTrue(links.any { it.targetType == AttachmentTargetType.NOTE && it.targetId == "note-A" })
            assertTrue(links.any { it.targetType == AttachmentTargetType.NOTE && it.targetId == "note-B" })
        } finally {
            driver.close()
            tempRoot.deleteRecursively()
        }
    }
}
