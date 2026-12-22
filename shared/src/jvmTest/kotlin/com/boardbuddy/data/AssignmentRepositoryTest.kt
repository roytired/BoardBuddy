package com.boardbuddy.data

import com.boardbuddy.db.BoardBuddyDatabase
import com.boardbuddy.model.AssignmentDraft
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.platform.DatabaseDriverFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssignmentRepositoryTest {

    @Test
    fun crudStatusTransitionsAndSubjectDeleteSetNullWork() = runTest {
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
            val assignmentRepo = SqlDelightAssignmentRepository(
                database = database,
                idProvider = { "asg-${nextId++}" },
                clockProvider = { now += 100L; now }
            )

            val subject = subjectRepo.createSubject(
                SubjectDraft(
                    code = "CS 101",
                    name = "Data Structures",
                    colorHex = "#1565C0"
                )
            )

            val created = assignmentRepo.createAssignment(
                AssignmentDraft(
                    subjectId = subject.id,
                    title = "  Binary Trees Lab  ",
                    description = " Implement AVL rotations ",
                    dueDate = LocalDate(2026, 12, 20),
                    dueMinute = 23 * 60 + 59,
                    status = AssignmentStatus.TODO,
                    priority = AssignmentPriority.HIGH,
                    reminderOffsetsMinutes = listOf(1440, 60)
                )
            )
            assertEquals("Binary Trees Lab", created.title)
            assertNull(created.completedAt)
            assertEquals(1, subjectRepo.observeSubjectsWithStats().first().first().openAssignmentCount)

            // Mark DONE -> completedAt populated, openAssignmentCount drops to 0
            val completed = assignmentRepo.updateAssignmentStatus(created.id, AssignmentStatus.DONE)
            assertNotNull(completed)
            assertEquals(AssignmentStatus.DONE, completed.status)
            assertNotNull(completed.completedAt)
            assertEquals(0, subjectRepo.observeSubjectsWithStats().first().first().openAssignmentCount)

            // Reopen to IN_PROGRESS -> completedAt cleared, openAssignmentCount returns to 1
            val reopened = assignmentRepo.updateAssignmentStatus(created.id, AssignmentStatus.IN_PROGRESS)
            assertNotNull(reopened)
            assertEquals(AssignmentStatus.IN_PROGRESS, reopened.status)
            assertNull(reopened.completedAt)
            assertEquals(1, subjectRepo.observeSubjectsWithStats().first().first().openAssignmentCount)

            // Full update preserves createdAt and updates fields
            val updated = assignmentRepo.updateAssignment(
                id = created.id,
                draft = AssignmentDraft(
                    subjectId = subject.id,
                    title = "AVL & Red-Black Trees Lab",
                    description = "Updated rubric",
                    dueDate = LocalDate(2026, 12, 21),
                    dueMinute = 17 * 60,
                    status = AssignmentStatus.IN_PROGRESS,
                    priority = AssignmentPriority.MEDIUM
                )
            )
            assertNotNull(updated)
            assertEquals("AVL & Red-Black Trees Lab", updated.title)
            assertEquals(created.createdAt, updated.createdAt)

            // Deleting subject sets assignment.subject_id to NULL rather than deleting the assignment
            assertTrue(subjectRepo.deleteSubject(subject.id))
            val afterSubjectDelete = assignmentRepo.getAssignmentById(created.id)
            assertNotNull(afterSubjectDelete)
            assertNull(afterSubjectDelete.subjectId)

            assertTrue(assignmentRepo.deleteAssignment(created.id))
            assertFalse(assignmentRepo.deleteAssignment(created.id))
            assertTrue(assignmentRepo.observeAllAssignments().first().isEmpty())
        } finally {
            driver.close()
        }
    }

    @Test
    fun malformedDueDateRowIsSkippedWithoutCrashingObserversOrStatusUpdates() = runTest {
        val driver = DatabaseDriverFactory().createDriver(dbPath = null)
        try {
            val database = BoardBuddyDatabase(driver)
            val assignmentRepo = SqlDelightAssignmentRepository(database = database)

            val valid = assignmentRepo.createAssignment(
                AssignmentDraft(
                    title = "Valid Homework",
                    dueDate = LocalDate(2026, 12, 22),
                    dueMinute = 18 * 60
                )
            )
            driver.execute(
                identifier = null,
                sql = """
                    INSERT INTO assignment (
                        id, subject_id, title, description, due_date, due_minute,
                        status, priority, reminder_offsets_csv, reminder_muted,
                        completed_at, created_at, updated_at
                    ) VALUES (
                        'bad-due-date', NULL, 'Corrupt Row', '', 'not-a-date', 600,
                        'TODO', 'MEDIUM', NULL, 0, NULL, 1000, 1000
                    );
                """.trimIndent(),
                parameters = 0
            )

            val observed = assignmentRepo.observeAllAssignments().first()
            assertEquals(listOf(valid.id), observed.map { it.id })
            assertNull(assignmentRepo.getAssignmentById("bad-due-date"))
            assertNull(assignmentRepo.updateAssignmentStatus("bad-due-date", AssignmentStatus.DONE))
            val statusAfter = database.boardBuddyQueries
                .selectAssignmentById("bad-due-date")
                .executeAsOneOrNull()
                ?.status
            assertEquals("TODO", statusAfter)
        } finally {
            driver.close()
        }
    }
}
