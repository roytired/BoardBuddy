package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssignmentEngineTest {

    private val today = LocalDate(2026, 12, 16) // Wednesday
    private val currentMinute = 10 * 60 // 10:00 AM

    private val subjectCs = Subject(
        id = "sub-cs",
        code = "CS 101",
        name = "Data Structures",
        instructor = "Prof. Reyes",
        room = "Lab 302",
        colorHex = "#1565C0",
        description = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun assignment(
        id: String,
        subjectId: String? = subjectCs.id,
        title: String = "Task $id",
        dueDate: LocalDate = today,
        dueMinute: Int = 23 * 60 + 59,
        status: AssignmentStatus = AssignmentStatus.TODO,
        priority: AssignmentPriority = AssignmentPriority.MEDIUM
    ) = Assignment(
        id = id,
        subjectId = subjectId,
        title = title,
        description = "",
        dueDate = dueDate,
        dueMinute = dueMinute,
        status = status,
        priority = priority,
        reminderOffsetsMinutes = null,
        reminderMuted = false,
        completedAt = null,
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun classifyBucketHandlesOverdueSameDayDueTodayUpcomingAndDone() {
        val pastDate = assignment("1", dueDate = LocalDate(2026, 12, 15))
        val earlierToday = assignment("2", dueDate = today, dueMinute = 9 * 60)
        val laterToday = assignment("3", dueDate = today, dueMinute = 17 * 60)
        val futureDate = assignment("4", dueDate = LocalDate(2026, 12, 18))
        val donePastDate = assignment("5", dueDate = LocalDate(2026, 12, 10), status = AssignmentStatus.DONE)

        assertEquals(DeadlineBucket.OVERDUE, AssignmentEngine.classifyBucket(pastDate, today, currentMinute))
        assertEquals(DeadlineBucket.OVERDUE, AssignmentEngine.classifyBucket(earlierToday, today, currentMinute))
        assertEquals(DeadlineBucket.DUE_TODAY, AssignmentEngine.classifyBucket(laterToday, today, currentMinute))
        assertEquals(DeadlineBucket.UPCOMING, AssignmentEngine.classifyBucket(futureDate, today, currentMinute))
        assertEquals(DeadlineBucket.COMPLETED, AssignmentEngine.classifyBucket(donePastDate, today, currentMinute))
    }

    @Test
    fun filterAndSortAppliesSubjectStandalonePriorityAndOrdering() {
        val items = listOf(
            assignment("done", dueDate = LocalDate(2026, 12, 14), status = AssignmentStatus.DONE),
            assignment("low", dueDate = LocalDate(2026, 12, 17), dueMinute = 17 * 60, priority = AssignmentPriority.LOW),
            assignment("high", dueDate = LocalDate(2026, 12, 17), dueMinute = 17 * 60, priority = AssignmentPriority.HIGH),
            assignment("solo", subjectId = null, title = "Renew Library Card", dueDate = LocalDate(2026, 12, 19))
        )
        val subjects = mapOf(subjectCs.id to subjectCs)

        val sortedAll = AssignmentEngine.filterAndSort(items, subjects, today, currentMinute)
        assertEquals(listOf("high", "low", "solo", "done"), sortedAll.map { it.id })

        val standaloneOnly = AssignmentEngine.filterAndSort(
            assignments = items,
            subjectsById = subjects,
            today = today,
            currentMinute = currentMinute,
            subjectFilter = AssignmentEngine.STANDALONE_FILTER_KEY
        )
        assertEquals(listOf("solo"), standaloneOnly.map { it.id })

        val searchBySubjectCode = AssignmentEngine.filterAndSort(
            assignments = items,
            subjectsById = subjects,
            today = today,
            currentMinute = currentMinute,
            searchQuery = "cs 101"
        )
        assertEquals(3, searchBySubjectCode.size)
    }

    @Test
    fun buildTodayStreamPullsLiveScheduleOverridesAndCancellationsAndBucketsDeadlines() {
        val wedLecture = ScheduleBlock(
            id = "blk-wed",
            subjectId = subjectCs.id,
            title = "CS 101 Lecture",
            location = "Lab 302",
            isRecurring = true,
            dayOfWeek = 3, // Wednesday
            specificDate = null,
            startMinute = 9 * 60,
            endMinute = 10 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = null,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )
        val canceledWedLab = ScheduleBlock(
            id = "blk-canceled",
            subjectId = subjectCs.id,
            title = "CS 101 Lab",
            location = "Lab 101",
            isRecurring = true,
            dayOfWeek = 3,
            specificDate = null,
            startMinute = 13 * 60,
            endMinute = 15 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = null,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )

        val overrides = listOf(
            // Move lecture to 11:00 AM today with updated room
            ScheduleOverride(
                id = "ov-1",
                blockId = "blk-wed",
                occurrenceDate = today,
                isCanceled = false,
                overrideDate = today,
                overrideTitle = "CS 101 Review",
                overrideLocation = "Hall A",
                overrideStartMinute = 11 * 60,
                overrideEndMinute = 12 * 60,
                createdAt = 1L,
                updatedAt = 1L
            ),
            // Cancel the afternoon lab today
            ScheduleOverride(
                id = "ov-2",
                blockId = "blk-canceled",
                occurrenceDate = today,
                isCanceled = true,
                overrideDate = null,
                overrideTitle = null,
                overrideLocation = null,
                overrideStartMinute = null,
                overrideEndMinute = null,
                createdAt = 1L,
                updatedAt = 1L
            )
        )

        val assignments = listOf(
            assignment("a-overdue", dueDate = LocalDate(2026, 12, 15)),
            assignment("a-today", dueDate = today, dueMinute = 18 * 60),
            assignment("a-soon", dueDate = LocalDate(2026, 12, 20)),
            assignment("a-far", dueDate = LocalDate(2026, 12, 30)),
            assignment("a-done", dueDate = today, status = AssignmentStatus.DONE)
        )

        val stream = AssignmentEngine.buildTodayStream(
            blocks = listOf(wedLecture, canceledWedLab),
            overrides = overrides,
            assignments = assignments,
            subjectsById = mapOf(subjectCs.id to subjectCs),
            today = today,
            currentMinute = currentMinute
        )

        assertEquals(1, stream.todayClasses.size)
        assertEquals("CS 101 Review", stream.todayClasses.first().title)
        assertEquals("Hall A", stream.todayClasses.first().location)
        assertEquals("CS 101 Review", stream.nextClass?.title)

        assertEquals(listOf("a-overdue"), stream.overdueAssignments.map { it.id })
        assertEquals(listOf("a-today"), stream.dueTodayAssignments.map { it.id })
        assertEquals(listOf("a-soon"), stream.upcomingAssignments.map { it.id }) // excludes a-far beyond 7 days
        assertEquals(1, stream.completedCount)
    }

    @Test
    fun reminderCsvAndRelativeLabelsFormatCleanly() {
        assertEquals("1440,60", AssignmentEngine.formatReminderOffsetsCsv(listOf(60, 1440, 60)))
        assertEquals(listOf(1440, 60), AssignmentEngine.parseReminderOffsetsCsv(" 60 , 1440 "))
        assertNull(AssignmentEngine.parseReminderOffsetsCsv("   "))

        val tomorrow = assignment("t", dueDate = LocalDate(2026, 12, 17), dueMinute = 17 * 60)
        assertTrue(AssignmentEngine.relativeDueLabel(tomorrow, today, currentMinute).startsWith("Due tomorrow"))
    }
}
