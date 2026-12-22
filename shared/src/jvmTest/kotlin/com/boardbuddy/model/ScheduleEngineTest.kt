package com.boardbuddy.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleEngineTest {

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

    private fun recurringBlock(
        id: String = "blk-1",
        dayOfWeek: Int = 1,
        startMinute: Int = 9 * 60,
        endMinute: Int = 10 * 60 + 30,
        title: String = "CS 101 Lecture"
    ) = ScheduleBlock(
        id = id,
        subjectId = subjectCs.id,
        title = title,
        location = "Lab 302",
        isRecurring = true,
        dayOfWeek = dayOfWeek,
        specificDate = null,
        startMinute = startMinute,
        endMinute = endMinute,
        colorHex = "#1565C0",
        reminderMinutesBefore = null,
        reminderMuted = false,
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun weekStartMondayResolvesAcrossWeekdaysAndYearBoundary() {
        assertEquals(LocalDate(2026, 12, 14), ScheduleEngine.weekStartMonday(LocalDate(2026, 12, 14))) // Mon
        assertEquals(LocalDate(2026, 12, 14), ScheduleEngine.weekStartMonday(LocalDate(2026, 12, 16))) // Wed
        assertEquals(LocalDate(2026, 12, 14), ScheduleEngine.weekStartMonday(LocalDate(2026, 12, 20))) // Sun
        assertEquals(LocalDate(2025, 12, 29), ScheduleEngine.weekStartMonday(LocalDate(2026, 1, 1)))   // Thu Jan 1
    }

    @Test
    fun expandRangeAppliesPerDateOverrideAndCrossWeekMoveWithoutChangingOtherWeeks() {
        val monBlock = recurringBlock(id = "blk-mon", dayOfWeek = 1, startMinute = 9 * 60, endMinute = 10 * 60)
        val sunBlock = recurringBlock(id = "blk-sun", dayOfWeek = 7, startMinute = 14 * 60, endMinute = 15 * 60, title = "Sunday Lab")
        val oneOff = ScheduleBlock(
            id = "blk-once",
            subjectId = null,
            title = "Study Group",
            location = "Library",
            isRecurring = false,
            dayOfWeek = null,
            specificDate = LocalDate(2026, 12, 17),
            startMinute = 13 * 60,
            endMinute = 14 * 60,
            colorHex = "#00796B",
            reminderMinutesBefore = 15,
            reminderMuted = false,
            createdAt = 1L,
            updatedAt = 1L
        )

        val overrides = listOf(
            // Adjust Monday Dec 14 only
            ScheduleOverride(
                id = "ov-1",
                blockId = "blk-mon",
                occurrenceDate = LocalDate(2026, 12, 14),
                isCanceled = false,
                overrideDate = LocalDate(2026, 12, 14),
                overrideTitle = "CS 101 Midterm Review",
                overrideLocation = "Hall A",
                overrideStartMinute = 10 * 60,
                overrideEndMinute = 11 * 60 + 30,
                createdAt = 1L,
                updatedAt = 1L
            ),
            // Move Sunday Dec 13 session into Monday Dec 14 (cross-week boundary!)
            ScheduleOverride(
                id = "ov-2",
                blockId = "blk-sun",
                occurrenceDate = LocalDate(2026, 12, 13),
                isCanceled = false,
                overrideDate = LocalDate(2026, 12, 14),
                overrideTitle = "Moved Sunday Lab",
                overrideLocation = "Lab 101",
                overrideStartMinute = 16 * 60,
                overrideEndMinute = 17 * 60,
                createdAt = 1L,
                updatedAt = 1L
            )
        )

        val subjectsById = mapOf(subjectCs.id to subjectCs)
        val week1 = ScheduleEngine.expandRange(
            blocks = listOf(monBlock, sunBlock, oneOff),
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = LocalDate(2026, 12, 14),
            endDate = LocalDate(2026, 12, 20)
        )

        val dec14 = week1.filter { it.effectiveDate == LocalDate(2026, 12, 14) }
        assertEquals(2, dec14.size)
        assertEquals("CS 101 Midterm Review", dec14[0].title)
        assertEquals("Hall A", dec14[0].location)
        assertTrue(dec14[0].isOverridden)
        assertEquals("Moved Sunday Lab", dec14[1].title)
        assertEquals(LocalDate(2026, 12, 13), dec14[1].originalOccurrenceDate)

        assertTrue(week1.any { it.blockId == "blk-once" && it.effectiveDate == LocalDate(2026, 12, 17) })

        // Next week (Dec 21..27) should have the original untouched Monday series
        val week2 = ScheduleEngine.expandRange(
            blocks = listOf(monBlock, sunBlock, oneOff),
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = LocalDate(2026, 12, 21),
            endDate = LocalDate(2026, 12, 27)
        )
        val dec21 = week2.first { it.blockId == "blk-mon" }
        assertFalse(dec21.isOverridden)
        assertEquals("CS 101 Lecture", dec21.title)
        assertEquals(9 * 60, dec21.startMinute)
        assertFalse(week2.any { it.blockId == "blk-once" })
    }

    @Test
    fun canceledOccurrenceIsOmittedFromActiveAndReturnedInCanceledList() {
        val block = recurringBlock(dayOfWeek = 3) // Wednesday
        val cancel = ScheduleOverride(
            id = "ov-cancel",
            blockId = block.id,
            occurrenceDate = LocalDate(2026, 12, 16),
            isCanceled = true,
            overrideDate = null,
            overrideTitle = null,
            overrideLocation = null,
            overrideStartMinute = null,
            overrideEndMinute = null,
            createdAt = 1L,
            updatedAt = 1L
        )

        val active = ScheduleEngine.expandRange(
            blocks = listOf(block),
            overrides = listOf(cancel),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            startDate = LocalDate(2026, 12, 14),
            endDate = LocalDate(2026, 12, 20)
        )
        assertTrue(active.isEmpty())

        val canceled = ScheduleEngine.canceledOccurrencesInRange(
            blocks = listOf(block),
            overrides = listOf(cancel),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            startDate = LocalDate(2026, 12, 14),
            endDate = LocalDate(2026, 12, 20)
        )
        assertEquals(1, canceled.size)
        assertTrue(canceled.first().isCanceled)
        assertEquals(LocalDate(2026, 12, 16), canceled.first().originalOccurrenceDate)
    }

    @Test
    fun overlapDetectionDistinguishesAdjacentVsOverlappingIntervals() {
        val date = LocalDate(2026, 12, 16)
        val existing = listOf(
            ScheduleInstance(
                blockId = "b1",
                subjectId = null,
                subjectCode = null,
                originalOccurrenceDate = date,
                effectiveDate = date,
                title = "Morning Class",
                location = "",
                startMinute = 9 * 60,
                endMinute = 10 * 60,
                colorHex = "#1565C0",
                isRecurring = true,
                isOverridden = false,
                isCanceled = false,
                reminderMinutesBefore = null,
                reminderMuted = false
            )
        )

        // Back-to-back 10:00-11:00 must NOT overlap 9:00-10:00
        assertTrue(ScheduleEngine.findOverlaps(date, 10 * 60, 11 * 60, existing).isEmpty())
        // 9:30-10:30 DOES overlap
        assertEquals(1, ScheduleEngine.findOverlaps(date, 9 * 60 + 30, 10 * 60 + 30, existing).size)
        // Self-ignore excludes the same occurrence
        assertTrue(
            ScheduleEngine.findOverlaps(
                candidateDate = date,
                startMinute = 9 * 60 + 30,
                endMinute = 10 * 60 + 30,
                existingInstances = existing,
                ignoreBlockId = "b1",
                ignoreOriginalDate = date
            ).isEmpty()
        )
    }

    @Test
    fun computeColumnLayoutAssignsNonCollidingColumns() {
        val date = LocalDate(2026, 12, 16)
        fun inst(id: String, start: Int, end: Int) = ScheduleInstance(
            blockId = id,
            subjectId = null,
            subjectCode = null,
            originalOccurrenceDate = date,
            effectiveDate = date,
            title = id,
            location = "",
            startMinute = start,
            endMinute = end,
            colorHex = "#1565C0",
            isRecurring = true,
            isOverridden = false,
            isCanceled = false,
            reminderMinutesBefore = null,
            reminderMuted = false
        )

        val positioned = ScheduleEngine.computeColumnLayout(
            listOf(
                inst("A", 9 * 60, 11 * 60),
                inst("B", 9 * 60 + 30, 10 * 60 + 30),
                inst("C", 10 * 60 + 30, 11 * 60 + 30),
                inst("D", 14 * 60, 15 * 60)
            )
        )

        val byId = positioned.associateBy { it.instance.blockId }
        assertEquals(2, byId.getValue("A").totalColumns)
        assertEquals(0, byId.getValue("A").columnIndex)
        assertEquals(1, byId.getValue("B").columnIndex)
        assertEquals(1, byId.getValue("C").columnIndex) // Reuses B's column after 10:30
        assertEquals(1, byId.getValue("D").totalColumns) // Separate cluster stays full-width
    }

    @Test
    fun nudgeAndShiftClampBoundsAndFormatTimesCleanly() {
        // Clamps to midnight 0 and 1440 and enforces >= 15m duration
        assertEquals(0 to 60, ScheduleEngine.nudgeRange(0, 60, startDelta = -15))
        assertEquals(1380 to 1440, ScheduleEngine.nudgeRange(1380, 1440, endDelta = 15))
        assertEquals(540 to 555, ScheduleEngine.nudgeRange(540, 555, endDelta = -15))
        assertEquals(1380 to 1440, ScheduleEngine.shiftRange(1365, 1425, delta = 30))

        assertEquals("12:00 AM", ScheduleEngine.formatMinuteOfDay(0))
        assertEquals("9:00 AM", ScheduleEngine.formatMinuteOfDay(540))
        assertEquals("12:00 PM", ScheduleEngine.formatMinuteOfDay(720))
        assertEquals("1:30 PM", ScheduleEngine.formatMinuteOfDay(810))
        assertEquals("12:00 AM", ScheduleEngine.formatMinuteOfDay(1440))
    }

    @Test
    fun expandRangeIgnoresStaleOverridesWhoseDayNoLongerMatchesRecurringBlock() {
        val wednesdayBlock = recurringBlock(id = "blk-wed", dayOfWeek = 3, title = "Chem Lab")
        // Stale moved override left over from when the block used to be on Monday 2026-12-14
        val staleMondayOverride = ScheduleOverride(
            id = "ov-stale",
            blockId = wednesdayBlock.id,
            occurrenceDate = LocalDate(2026, 12, 14), // Monday != Wednesday(3)
            isCanceled = false,
            overrideDate = LocalDate(2026, 12, 15), // Moved to Tuesday
            overrideTitle = "Ghost Moved Lab",
            overrideLocation = "Room 9",
            overrideStartMinute = 13 * 60,
            overrideEndMinute = 14 * 60,
            createdAt = 1L,
            updatedAt = 1L
        )

        val instances = ScheduleEngine.expandRange(
            blocks = listOf(wednesdayBlock),
            overrides = listOf(staleMondayOverride),
            subjectsById = mapOf(subjectCs.id to subjectCs),
            startDate = LocalDate(2026, 12, 14),
            endDate = LocalDate(2026, 12, 20)
        )

        assertEquals(1, instances.size)
        assertEquals(LocalDate(2026, 12, 16), instances.single().effectiveDate)
        assertEquals("Chem Lab", instances.single().title)
    }

    @Test
    fun canceledOccurrencesInRangeIncludesMovedCanceledOccurrenceOnBothOriginalAndOverrideWeeks() {
        val monBlock = recurringBlock(id = "blk-mon", dayOfWeek = 1, title = "CS 101 Lecture")
        val movedAndCanceled = ScheduleOverride(
            id = "ov-move-cancel",
            blockId = monBlock.id,
            occurrenceDate = LocalDate(2026, 12, 14), // Week 1 Monday
            isCanceled = true,
            overrideDate = LocalDate(2026, 12, 22),   // Moved to Week 2 Tuesday, then canceled
            overrideTitle = "Makeup Lecture",
            overrideLocation = "Hall B",
            overrideStartMinute = 13 * 60,
            overrideEndMinute = 14 * 60,
            createdAt = 1L,
            updatedAt = 1L
        )
        val subjectsById = mapOf(subjectCs.id to subjectCs)

        val week1Canceled = ScheduleEngine.canceledOccurrencesInRange(
            blocks = listOf(monBlock),
            overrides = listOf(movedAndCanceled),
            subjectsById = subjectsById,
            startDate = LocalDate(2026, 12, 14),
            endDate = LocalDate(2026, 12, 20)
        )
        assertEquals(1, week1Canceled.size)
        assertEquals(LocalDate(2026, 12, 14), week1Canceled.single().originalOccurrenceDate)
        assertEquals(LocalDate(2026, 12, 22), week1Canceled.single().effectiveDate)

        val week2Canceled = ScheduleEngine.canceledOccurrencesInRange(
            blocks = listOf(monBlock),
            overrides = listOf(movedAndCanceled),
            subjectsById = subjectsById,
            startDate = LocalDate(2026, 12, 21),
            endDate = LocalDate(2026, 12, 27)
        )
        assertEquals(1, week2Canceled.size)
        assertEquals(LocalDate(2026, 12, 22), week2Canceled.single().effectiveDate)
    }

    @Test
    fun shiftRangeClampsOverlongDurationWithoutThrowing() {
        assertEquals(0 to 1440, ScheduleEngine.shiftRange(0, 1500, delta = 30))
        assertEquals(0 to 1440, ScheduleEngine.shiftRange(10, 1600, delta = -30))
    }

    @Test
    fun applyDurationPresetPreservesFullDurationNearMidnight() {
        assertEquals(540 to 630, ScheduleEngine.applyDurationPreset(startMinute = 540, durationMinutes = 90))
        assertEquals(1380 to 1440, ScheduleEngine.applyDurationPreset(startMinute = 1410, durationMinutes = 60))
        assertEquals(1320 to 1440, ScheduleEngine.applyDurationPreset(startMinute = 1425, durationMinutes = 120))
    }

    @Test
    fun findActiveOccurrenceDateForBlockSkipsCanceledAndRespectsMaxWeeksCap() {
        val monBlock = recurringBlock(id = "blk-mon", dayOfWeek = 1)
        val week1Mon = LocalDate(2026, 12, 14)
        val week2Mon = LocalDate(2026, 12, 21)

        // Returns current week's occurrence when not canceled
        assertEquals(
            week1Mon,
            ScheduleEngine.findActiveOccurrenceDateForBlock(
                block = monBlock,
                overrides = emptyList(),
                today = LocalDate(2026, 12, 16)
            )
        )

        // Skips canceled week 1 and lands on week 2
        val cancelWeek1 = ScheduleOverride(
            id = "ov-1",
            blockId = monBlock.id,
            occurrenceDate = week1Mon,
            isCanceled = true,
            overrideDate = null,
            overrideTitle = null,
            overrideLocation = null,
            overrideStartMinute = null,
            overrideEndMinute = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        assertEquals(
            week2Mon,
            ScheduleEngine.findActiveOccurrenceDateForBlock(
                block = monBlock,
                overrides = listOf(cancelWeek1),
                today = LocalDate(2026, 12, 16)
            )
        )

        // Stops at maxWeeks (52) and returns null if all occurrences in range are canceled
        val allCanceled = (0 until 52).map { weekOffset ->
            ScheduleOverride(
                id = "ov-all-$weekOffset",
                blockId = monBlock.id,
                occurrenceDate = week1Mon.plus(weekOffset * 7, DateTimeUnit.DAY),
                isCanceled = true,
                overrideDate = null,
                overrideTitle = null,
                overrideLocation = null,
                overrideStartMinute = null,
                overrideEndMinute = null,
                createdAt = 1L,
                updatedAt = 1L
            )
        }
        assertNull(
            ScheduleEngine.findActiveOccurrenceDateForBlock(
                block = monBlock,
                overrides = allCanceled,
                today = LocalDate(2026, 12, 16),
                maxWeeks = 52
            )
        )
    }
}
