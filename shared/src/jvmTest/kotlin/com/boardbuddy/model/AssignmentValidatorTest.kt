package com.boardbuddy.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AssignmentValidatorTest {

    @Test
    fun validDraftPassesAfterNormalization() {
        val result = AssignmentValidator.validate(
            AssignmentDraft(
                title = "  Lab Report 3  ",
                description = " Upload PDF ",
                dueDate = LocalDate(2026, 12, 20),
                dueMinute = 23 * 60 + 59,
                status = AssignmentStatus.IN_PROGRESS,
                priority = AssignmentPriority.HIGH,
                reminderOffsetsMinutes = listOf(1440, 60)
            )
        )
        assertTrue(result.isValid)
    }

    @Test
    fun blankTitleMissingDateAndInvalidTimeFail() {
        val result = AssignmentValidator.validate(
            AssignmentDraft(
                title = "   ",
                description = "D".repeat(AssignmentValidator.MAX_DESCRIPTION_LENGTH + 1),
                dueDate = null,
                dueMinute = 1500,
                reminderOffsetsMinutes = listOf(-5)
            )
        )
        assertFalse(result.isValid)
        assertNotNull(result.titleError)
        assertNotNull(result.descriptionError)
        assertNotNull(result.dueDateError)
        assertNotNull(result.dueTimeError)
        assertNotNull(result.reminderError)
    }
}
