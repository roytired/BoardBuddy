package com.boardbuddy.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubjectValidatorTest {

    @Test
    fun validDraftPassesAfterTrimming() {
        val result = SubjectValidator.validate(
            SubjectDraft(
                code = "  IT 204  ",
                name = "  Operating Systems  ",
                instructor = " Prof. Lim ",
                room = " B201 ",
                colorHex = "#1565c0",
                description = " Processes and threads "
            )
        )
        assertTrue(result.isValid)
        assertNull(result.codeError)
        assertNull(result.nameError)
        assertNull(result.colorError)
    }

    @Test
    fun blankCodeAndNameFailValidation() {
        val result = SubjectValidator.validate(
            SubjectDraft(
                code = "   ",
                name = "",
                colorHex = "#1565C0"
            )
        )
        assertFalse(result.isValid)
        assertNotNull(result.codeError)
        assertNotNull(result.nameError)
    }

    @Test
    fun overlyLongFieldsAndInvalidHexFailValidation() {
        val result = SubjectValidator.validate(
            SubjectDraft(
                code = "C".repeat(SubjectValidator.MAX_CODE_LENGTH + 1),
                name = "N".repeat(SubjectValidator.MAX_NAME_LENGTH + 1),
                instructor = "I".repeat(SubjectValidator.MAX_INSTRUCTOR_LENGTH + 1),
                room = "R".repeat(SubjectValidator.MAX_ROOM_LENGTH + 1),
                colorHex = "blue",
                description = "D".repeat(SubjectValidator.MAX_DESCRIPTION_LENGTH + 1)
            )
        )
        assertFalse(result.isValid)
        assertNotNull(result.codeError)
        assertNotNull(result.nameError)
        assertNotNull(result.instructorError)
        assertNotNull(result.roomError)
        assertNotNull(result.colorError)
        assertNotNull(result.descriptionError)
    }

    @Test
    fun resolveValidSubjectFilterClearsDeletedIdsAndRespectsPreserveValue() {
        val subjects = listOf(
            Subject(
                id = "sub-1",
                code = "CS 101",
                name = "Algorithms",
                instructor = "",
                room = "",
                colorHex = "#1565C0",
                description = "",
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        assertNull(resolveValidSubjectFilter(null, subjects))
        assertEquals("sub-1", resolveValidSubjectFilter("sub-1", subjects))
        assertNull(resolveValidSubjectFilter("deleted-id", subjects))
        assertEquals(
            AssignmentEngine.STANDALONE_FILTER_KEY,
            resolveValidSubjectFilter(
                selectedSubjectId = AssignmentEngine.STANDALONE_FILTER_KEY,
                subjects = subjects,
                preserveValue = AssignmentEngine.STANDALONE_FILTER_KEY
            )
        )
        assertNull(resolveValidSubjectFilter("sub-1", emptyList()))
    }
}
