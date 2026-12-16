package com.boardbuddy.model

/**
 * Field-level validation errors for creating or editing a [Subject].
 */
data class SubjectValidationErrors(
    val codeError: String? = null,
    val nameError: String? = null,
    val instructorError: String? = null,
    val roomError: String? = null,
    val colorError: String? = null,
    val descriptionError: String? = null
) {
    val isValid: Boolean
        get() = codeError == null &&
            nameError == null &&
            instructorError == null &&
            roomError == null &&
            colorError == null &&
            descriptionError == null
}

/**
 * Validates and normalizes [SubjectDraft] inputs before persistence.
 */
object SubjectValidator {
    const val MAX_CODE_LENGTH = 20
    const val MAX_NAME_LENGTH = 100
    const val MAX_INSTRUCTOR_LENGTH = 80
    const val MAX_ROOM_LENGTH = 60
    const val MAX_DESCRIPTION_LENGTH = 1000

    fun validate(draft: SubjectDraft): SubjectValidationErrors {
        val normalized = draft.normalized()

        val codeError = when {
            normalized.code.isEmpty() -> "Course code is required."
            normalized.code.length > MAX_CODE_LENGTH -> "Course code must be $MAX_CODE_LENGTH characters or fewer."
            else -> null
        }

        val nameError = when {
            normalized.name.isEmpty() -> "Subject name is required."
            normalized.name.length > MAX_NAME_LENGTH -> "Subject name must be $MAX_NAME_LENGTH characters or fewer."
            else -> null
        }

        val instructorError = if (normalized.instructor.length > MAX_INSTRUCTOR_LENGTH) {
            "Instructor must be $MAX_INSTRUCTOR_LENGTH characters or fewer."
        } else {
            null
        }

        val roomError = if (normalized.room.length > MAX_ROOM_LENGTH) {
            "Room must be $MAX_ROOM_LENGTH characters or fewer."
        } else {
            null
        }

        val colorError = if (!SubjectColorPalette.isValidHex(normalized.colorHex)) {
            "Color must be a valid #RRGGBB hex code."
        } else {
            null
        }

        val descriptionError = if (normalized.description.length > MAX_DESCRIPTION_LENGTH) {
            "Description must be $MAX_DESCRIPTION_LENGTH characters or fewer."
        } else {
            null
        }

        return SubjectValidationErrors(
            codeError = codeError,
            nameError = nameError,
            instructorError = instructorError,
            roomError = roomError,
            colorError = colorError,
            descriptionError = descriptionError
        )
    }
}
