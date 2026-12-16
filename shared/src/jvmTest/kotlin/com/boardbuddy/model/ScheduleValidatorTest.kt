package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScheduleValidatorTest {

    @Test
    fun validRecurringAndOneOffDraftsPass() {
        val recurring = ScheduleValidator.validateBlock(
            ScheduleBlockDraft(
                title = "  CS 101 Lecture  ",
                location = " Room 201 ",
                isRecurring = true,
                dayOfWeek = 2,
                startMinute = 9 * 60,
                endMinute = 10 * 60 + 30,
                colorHex = "#1565c0"
            )
        )
        assertTrue(recurring.isValid)

        val oneOff = ScheduleValidator.validateBlock(
            ScheduleBlockDraft(
                title = "Midterm Review",
                isRecurring = false,
                specificDate = LocalDate(2026, 12, 18),
                startMinute = 14 * 60,
                endMinute = 15 * 60,
                colorHex = "#00796B"
            )
        )
        assertTrue(oneOff.isValid)
    }

    @Test
    fun invalidTitleTimeDayDateAndColorFail() {
        val invalid = ScheduleValidator.validateBlock(
            ScheduleBlockDraft(
                title = "   ",
                isRecurring = true,
                dayOfWeek = 9,
                startMinute = 600,
                endMinute = 605, // < 15 minutes
                colorHex = "not-hex"
            )
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.titleError)
        assertNotNull(invalid.dayOrDateError)
        assertNotNull(invalid.timeError)
        assertNotNull(invalid.colorError)

        val missingDate = ScheduleValidator.validateBlock(
            ScheduleBlockDraft(
                title = "Study Block",
                isRecurring = false,
                specificDate = null,
                startMinute = 600,
                endMinute = 660
            )
        )
        assertFalse(missingDate.isValid)
        assertNotNull(missingDate.dayOrDateError)
    }

    @Test
    fun overrideValidatorChecksTitleAndTimeWindow() {
        val valid = ScheduleValidator.validateOverride(
            ScheduleOverrideDraft(
                overrideDate = LocalDate(2026, 12, 16),
                title = "Moved Lab",
                location = "Lab 2",
                startMinute = 600,
                endMinute = 660
            )
        )
        assertTrue(valid.isValid)

        val invalid = ScheduleValidator.validateOverride(
            ScheduleOverrideDraft(
                overrideDate = LocalDate(2026, 12, 16),
                title = "",
                location = "",
                startMinute = 700,
                endMinute = 690
            )
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.titleError)
        assertNotNull(invalid.timeError)
    }
}
