package com.boardbuddy.model

/**
 * Field-level validation errors for creating or updating an [Assignment].
 */
data class AssignmentValidationErrors(
    val titleError: String? = null,
    val descriptionError: String? = null,
    val dueDateError: String? = null,
    val dueTimeError: String? = null,
    val reminderError: String? = null
) {
    val isValid: Boolean
        get() = titleError == null &&
            descriptionError == null &&
            dueDateError == null &&
            dueTimeError == null &&
            reminderError == null
}

/**
 * Validates [AssignmentDraft] payloads before SQLite persistence.
 */
object AssignmentValidator {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_DESCRIPTION_LENGTH = 2000
    const val MAX_REMINDER_MINUTES = 43_200 // 30 days

    fun validate(draft: AssignmentDraft): AssignmentValidationErrors {
        val normalized = draft.normalized()

        val titleError = when {
            normalized.title.isEmpty() -> "Assignment title is required."
            normalized.title.length > MAX_TITLE_LENGTH -> "Title must be $MAX_TITLE_LENGTH characters or fewer."
            else -> null
        }

        val descriptionError = if (normalized.description.length > MAX_DESCRIPTION_LENGTH) {
            "Description must be $MAX_DESCRIPTION_LENGTH characters or fewer."
        } else {
            null
        }

        val dueDateError = if (normalized.dueDate == null) {
            "Choose a valid due date (YYYY-MM-DD)."
        } else {
            null
        }

        val dueTimeError = if (normalized.dueMinute !in 0..1439) {
            "Due time must be between 12:00 AM and 11:59 PM."
        } else {
            null
        }

        val reminderError = normalized.reminderOffsetsMinutes?.let { offsets ->
            if (offsets.any { it < 0 || it > MAX_REMINDER_MINUTES }) {
                "Reminder offsets must be between 0 and $MAX_REMINDER_MINUTES minutes."
            } else {
                null
            }
        }

        return AssignmentValidationErrors(
            titleError = titleError,
            descriptionError = descriptionError,
            dueDateError = dueDateError,
            dueTimeError = dueTimeError,
            reminderError = reminderError
        )
    }
}
