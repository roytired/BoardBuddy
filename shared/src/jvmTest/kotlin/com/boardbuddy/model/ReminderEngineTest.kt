package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        assertEquals(skippedHourTask.id, caughtWithDstLookback.first().targetId)
    }

    @Test
    fun findNextReminderTriggerSelectsEarliestAcrossClassesAssignmentsOverridesAndMutedState() {
        val recurringClass = ScheduleBlock(
            id = "blk-wed",
            subjectId = subjectCs.id,
            title = "Wednesday Seminar",
            location = "Room 101",
            isRecurring = true,
            dayOfWeek = 3, // Wednesday 2026-12-16
            specificDate = null,
            startMinute = 14 * 60, // 2:00 PM -> 15m lead triggers at 1:45 PM
            endMinute = 15 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = 15,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )
        val earlierAssignment = Assignment(
            id = "asg-early",
            subjectId = subjectCs.id,
            title = "Quiz Prep",
            description = "",
            dueDate = today,
            dueMinute = 12 * 60, // 12:00 PM -> 60m offset triggers at 11:00 AM
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.HIGH,
            reminderOffsetsMinutes = listOf(60),
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )

        val settings = AppSettings()
        val earliest = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(recurringClass),
            overrides = emptyList(),
            assignments = listOf(earlierAssignment),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60,
            firedKeys = emptySet()
        )
        assertNotNull(earliest)
        assertEquals(ReminderKind.ASSIGNMENT_DEADLINE, earliest.kind)
        assertEquals(today, earliest.triggerDate)
        assertEquals(11 * 60, earliest.triggerMinute)

        // Once the earlier assignment key has fired, next trigger advances to Wednesday Seminar
        val afterFirstFired = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(recurringClass),
            overrides = emptyList(),
            assignments = listOf(earlierAssignment),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60,
            firedKeys = setOf(earliest.dedupKey)
        )
        assertNotNull(afterFirstFired)
        assertEquals(ReminderKind.CLASS_SESSION, afterFirstFired.kind)
        assertEquals(13 * 60 + 45, afterFirstFired.triggerMinute)

        // Canceling today's class occurrence skips it to next week's occurrence
        val cancelToday = ScheduleOverride(
            id = "ov-wed",
            blockId = recurringClass.id,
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
        val afterCancel = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(recurringClass),
            overrides = listOf(cancelToday),
            assignments = listOf(earlierAssignment),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60,
            firedKeys = setOf(earliest.dedupKey)
        )
        assertNotNull(afterCancel)
        assertEquals(LocalDate(2026, 12, 23), afterCancel.triggerDate)

        // Muting global reminders returns null
        assertNull(
            ReminderEngine.findNextReminderTrigger(
                blocks = listOf(recurringClass),
                overrides = emptyList(),
                assignments = listOf(earlierAssignment),
                subjectsById = mapOf(subjectCs.id to subjectCs),
                settings = settings.copy(remindersMuted = true),
                today = today,
                currentMinute = 9 * 60,
                firedKeys = emptySet()
            )
        )
    }

    @Test
    fun findNextReminderTriggerCatchesDozeDelayedTriggerAndPopulatesClassDeepLinkFields() {
        val classSoon = ScheduleBlock(
            id = "blk-soon",
            subjectId = subjectCs.id,
            title = "Algorithm Lab",
            location = "Lab 2",
            isRecurring = false,
            dayOfWeek = null,
            specificDate = today,
            startMinute = 10 * 60, // 10:00 AM -> 30m lead triggers at 9:30 AM
            endMinute = 11 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = 30,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )

        val dueList = ReminderEngine.evaluateDueReminders(
            blocks = listOf(classSoon),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 9 * 60 + 40, // 9:40 AM -> 10 min after 9:30 trigger, still before 10:00 start
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertEquals(1, dueList.size)
        assertEquals(classSoon.id, dueList.first().targetId)
        assertEquals(today, dueList.first().occurrenceDate)

        val next = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(classSoon),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 9 * 60 + 40,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertNotNull(next)
        assertEquals(9 * 60 + 30, next.triggerMinute)
    }

    @Test
    fun excludingAttemptedDueKeysAdvancesNextTriggerInsteadOfSpinningOnUnhandledReminder() {
        val overdueTriggerTask = Assignment(
            id = "asg-unhandled",
            subjectId = subjectCs.id,
            title = "Lab 1",
            description = "",
            dueDate = today,
            dueMinute = 11 * 60, // 11:00 AM -> 60m offset triggered at 10:00 AM
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.HIGH,
            reminderOffsetsMinutes = listOf(60),
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val futureTask = Assignment(
            id = "asg-future",
            subjectId = subjectCs.id,
            title = "Lab 2",
            description = "",
            dueDate = today,
            dueMinute = 18 * 60, // 6:00 PM -> 60m offset triggers at 5:00 PM
            status = AssignmentStatus.TODO,
            priority = AssignmentPriority.MEDIUM,
            reminderOffsetsMinutes = listOf(60),
            reminderMuted = false,
            completedAt = null,
            createdAt = 1L,
            updatedAt = 1L
        )

        val due = ReminderEngine.evaluateDueReminders(
            blocks = emptyList(),
            overrides = emptyList(),
            assignments = listOf(overdueTriggerTask, futureTask),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 10 * 60 + 10, // 10:10 AM -> Lab 1 reminder is due in 65m lookback
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertEquals(1, due.size)
        assertEquals(overdueTriggerTask.id, due.first().targetId)

        // When notification permission is denied, ReminderWorker does not persist dedupKey to DB,
        // but must exclude attempted due keys from findNextReminderTrigger so it advances to Lab 2
        // instead of rescheduling itself every 15s for 65 minutes.
        val next = ReminderEngine.findNextReminderTrigger(
            blocks = emptyList(),
            overrides = emptyList(),
            assignments = listOf(overdueTriggerTask, futureTask),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = AppSettings(),
            today = today,
            currentMinute = 10 * 60 + 10,
            firedKeys = due.map { it.dedupKey }.toSet(),
            lookbackMinutes = 65
        )
        assertNotNull(next)
        assertEquals(17 * 60, next.triggerMinute)
    }

    @Test
    fun zeroLeadAndDelayedClassRemindersFireWhileInProgressAndStopOnceEnded() {
        val zeroLeadClass = ScheduleBlock(
            id = "blk-zero",
            subjectId = subjectCs.id,
            title = "Morning Standup",
            location = "Room 1",
            isRecurring = false,
            dayOfWeek = null,
            specificDate = today,
            startMinute = 9 * 60, // 09:00
            endMinute = 10 * 60,  // 10:00
            colorHex = "#1565C0",
            reminderMinutesBefore = 0,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )
        val settings = AppSettings()

        // 1 minute past start -> still in progress, must still fire and be scheduled
        val dueAt901 = ReminderEngine.evaluateDueReminders(
            blocks = listOf(zeroLeadClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60 + 1,
            firedKeys = emptySet(),
            lookbackMinutes = 5
        )
        assertEquals(1, dueAt901.size)
        assertEquals(zeroLeadClass.id, dueAt901.first().targetId)
        assertTrue(dueAt901.first().title.contains("Starting now"))

        val nextAt901 = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(zeroLeadClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60 + 1,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertNotNull(nextAt901)
        assertEquals(9 * 60, nextAt901.triggerMinute)

        // Short-lead class (09:00–09:30, 5m lead -> trigger 08:55) delayed by Doze to 09:10 vs ended at 09:30
        val shortClass = zeroLeadClass.copy(
            id = "blk-short",
            title = "Quick Quiz",
            endMinute = 9 * 60 + 30,
            reminderMinutesBefore = 5
        )

        val dueAt910 = ReminderEngine.evaluateDueReminders(
            blocks = listOf(shortClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60 + 10,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertEquals(1, dueAt910.size)
        assertEquals(shortClass.id, dueAt910.first().targetId)

        val dueAt930 = ReminderEngine.evaluateDueReminders(
            blocks = listOf(shortClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60 + 30,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertTrue(dueAt930.isEmpty())

        val nextAt930 = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(shortClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60 + 30,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertNull(nextAt930)
    }

    @Test
    fun multiDayClassLeadTimeAgreesBetweenFindNextAndEvaluateDueAndExtendsHorizon() {
        // Class 3 days ahead (Saturday 2026-12-19) with a 3-day (4320 min) lead time -> triggers today (Wed 2026-12-16) at 10:00
        val threeDayLeadClass = ScheduleBlock(
            id = "blk-3day",
            subjectId = subjectCs.id,
            title = "Major Lab Presentation",
            location = "Auditorium",
            isRecurring = false,
            dayOfWeek = null,
            specificDate = LocalDate(2026, 12, 19),
            startMinute = 10 * 60,
            endMinute = 11 * 60,
            colorHex = "#1565C0",
            reminderMinutesBefore = 3 * 1440,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )
        val settings = AppSettings()

        val next = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(threeDayLeadClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 10 * 60 + 5,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertNotNull(next)
        assertEquals(today, next.triggerDate)
        assertEquals(10 * 60, next.triggerMinute)

        val due = ReminderEngine.evaluateDueReminders(
            blocks = listOf(threeDayLeadClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 10 * 60 + 5,
            firedKeys = emptySet(),
            lookbackMinutes = 65
        )
        assertEquals(1, due.size)
        assertEquals(next.dedupKey, due.first().dedupKey)

        // Class at horizonDays + 2 (16 days ahead) with a 3-day lead time triggers at day 13 (inside 14-day horizon)
        val beyondHorizonClass = threeDayLeadClass.copy(
            id = "blk-horizon",
            specificDate = LocalDate(2027, 1, 1) // 16 days after 2026-12-16
        )
        val horizonTrigger = ReminderEngine.findNextReminderTrigger(
            blocks = listOf(beyondHorizonClass),
            overrides = emptyList(),
            assignments = emptyList(),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            settings = settings,
            today = today,
            currentMinute = 9 * 60,
            firedKeys = emptySet(),
            horizonDays = 14
        )
        assertNotNull(horizonTrigger)
        assertEquals(LocalDate(2026, 12, 29), horizonTrigger.triggerDate)
        assertEquals(10 * 60, horizonTrigger.triggerMinute)
    }
}
