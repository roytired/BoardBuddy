package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderEngineTest {

    private val today = LocalDate(2026, 12, 16) // Wednesday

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

    @Test
    fun classRemindersRespectGlobalDefaultCustomLeadOverrideAndMute() {
        val classDefaultLead = ScheduleBlock(
            id = "blk-default",
            subjectId = subjectCs.id,
            title = "CS 101 Lecture",
            location = "Lab 302",
            isRecurring = true,
            dayOfWeek = 3,
            specificDate = null,
            startMinute = 9 * 60, // 9:00 AM -> triggers at 8:45 AM with default 15m
            endMinute = 10 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = null,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )
        val classMuted = classDefaultLead.copy(
            id = "blk-muted",
            title = "Muted Seminar",
            reminderMuted = true
        )
        val classCanceled = classDefaultLead.copy(
            id = "blk-canceled",
            title = "Canceled Lab"
        )
        val cancelOverride = ScheduleOverride(
            id = "ov-cancel",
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

        val settings = AppSettings(defaultClassReminderMinutes = 15)
        val dueAt846 = ReminderEngine.evaluateDueReminders(
            blocks = listOf(classDefaultLead, classMuted, classCanceled),
            overrides = listOf(cancelOverride),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 8 * 60 + 46,
            firedKeys = emptySet()
        )
        assertEquals(1, dueAt846.size)
        assertTrue(dueAt846.first().title.contains("CS 101 Lecture"))

        // Deduplication suppresses the already-fired key
        val afterDedup = ReminderEngine.evaluateDueReminders(
            blocks = listOf(classDefaultLead),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 8 * 60 + 47,
            firedKeys = setOf(dueAt846.first().dedupKey)
        )
        assertTrue(afterDedup.isEmpty())

        // Global mute suppresses everything
        val whenMuted = ReminderEngine.evaluateDueReminders(
            blocks = listOf(classDefaultLead),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings.copy(remindersMuted = true),
            today = today,
            currentMinute = 8 * 60 + 46,
            firedKeys = emptySet()
        )
        assertTrue(whenMuted.isEmpty())
    }

    @Test
    fun assignmentRemindersEvaluateMultipleOffsetsAndIgnoreDoneOrMuted() {
        val openTask = Assignment(
            id = "asg-1",
            subjectId = subjectCs.id,
            title = "Lab Report 4",
            description = "",
            dueDate = today,
            dueMinute = 18 * 60, // 6:00 PM -> 1h reminder fires at 5:00 PM
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.HIGH,
            reminderOffsetsMinutes = listOf(1440, 60),
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val doneTask = openTask.copy(id = "asg-done", status = AssignmentStatus.DONE)
        val mutedTask = openTask.copy(id = "asg-muted", reminderMuted = true)

        val dueAt502 = ReminderEngine.evaluateDueReminders(
            blocks = emptyList(),
            overrides = emptyList(),
            assignments = listOf(openTask, doneTask, mutedTask),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 17 * 60 + 2, // 5:02 PM (within 5m lookback of 5:00 PM)
            firedKeys = emptySet()
        )
        assertEquals(1, dueAt502.size)
        assertEquals(ReminderKind.ASSIGNMENT_DEADLINE, dueAt502.first().kind)
        assertTrue(dueAt502.first().title.contains("CS 101"))
        assertTrue(dueAt502.first().message.contains("1 hour"))
    }

    @Test
    fun widenedLookbackCatchesDstSpringForwardReminders() {
        val skippedHourTask = Assignment(
            id = "asg-dst",
            subjectId = subjectCs.id,
            title = "DST Deadline",
            description = "",
            dueDate = today,
            dueMinute = 3 * 60 + 30, // 3:30 AM -> 60m offset triggers at 2:30 AM
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.MEDIUM,
            reminderOffsetsMinutes = listOf(60),
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )

        val missedDefaultLookback = ReminderEngine.evaluateDueReminders(
            blocks = emptyList(),
            overrides = emptyList(),
            assignments = listOf(skippedHourTask),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 3 * 60, // 3:00 AM right after 01:59 -> 03:00 jump
            firedKeys = emptySet(),
            lookbackMinutes = 5
        )
        assertTrue(missedDefaultLookback.isEmpty())

        val caughtWithDstLookback = ReminderEngine.evaluateDueReminders(
            blocks = emptyList(),
            overrides = emptyList(),
            assignments = listOf(skippedHourTask),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 3 * 60,
            firedKeys = emptySet(),
            lookbackMinutes = 63
        )
        assertEquals(1, caughtWithDstLookback.size)
        assertTrue(caughtWithDstLookback.first().title.contains("DST Deadline"))
    }
}
