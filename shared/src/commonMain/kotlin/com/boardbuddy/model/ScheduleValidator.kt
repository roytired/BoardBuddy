package com.boardbuddy.model

/**
 * Field-level validation errors for creating/editing a [ScheduleBlock] or [ScheduleOverride].
 */
data class ScheduleValidationErrors(
    val titleError: String? = null,
    val locationError: String? = null,
    val dayOrDateError: String? = null,
    val timeError: String? = null,
    val colorError: String? = null,
    val reminderError: String? = null
) {
    val isValid: Boolean
        get() = titleError == null &&
            locationError == null &&
            dayOrDateError == null &&
            timeError == null &&
            colorError == null &&
            reminderError == null
}

/**
 * Validates schedule block and occurrence override drafts prior to persistence.
 */
object ScheduleValidator {
    const val MAX_TITLE_LENGTH = 100
    const val MAX_LOCATION_LENGTH = 80
    const val MIN_DURATION_MINUTES = 15
    const val MAX_REMINDER_MINUTES = 10_080 // 7 days

    fun validateBlock(draft: ScheduleBlockDraft): ScheduleValidationErrors {
        val normalized = draft.normalized()

        val titleError = when {
            normalized.title.isEmpty() -> "Title is required."
            normalized.title.length > MAX_TITLE_LENGTH -> "Title must be $MAX_TITLE_LENGTH characters or fewer."
            else -> null
        }

        val locationError = if (normalized.location.length > MAX_LOCATION_LENGTH) {
            "Location must be $MAX_LOCATION_LENGTH characters or fewer."
        } else {
            null
        }

        val dayOrDateError = if (normalized.isRecurring) {
            if (normalized.dayOfWeek == null || normalized.dayOfWeek !in 1..7) {
                "Select a day of the week (Mon–Sun)."
            } else {
                null
            }
        } else {
            if (normalized.specificDate == null) {
                "Choose a valid date (YYYY-MM-DD)."
            } else {
                null
            }
        }

        val timeError = validateTimeWindow(normalized.startMinute, normalized.endMinute)

        val colorError = if (!SubjectColorPalette.isValidHex(normalized.colorHex)) {
            "Color must be a valid #RRGGBB hex code."
        } else {
            null
        }

        val reminderError = normalized.reminderMinutesBefore?.let { minutes ->
            if (minutes < 0 || minutes > MAX_REMINDER_MINUTES) {
                "Reminder lead time must be between 0 and $MAX_REMINDER_MINUTES minutes."
            } else {
                null
            }
        }

        return ScheduleValidationErrors(
            titleError = titleError,
            locationError = locationError,
            dayOrDateError = dayOrDateError,
            timeError = timeError,
            colorError = colorError,
            reminderError = reminderError
        )
    }

    fun validateOverride(draft: ScheduleOverrideDraft): ScheduleValidationErrors {
        val normalized = draft.normalized()

        val titleError = when {
            normalized.title.isEmpty() -> "Title is required."
            normalized.title.length > MAX_TITLE_LENGTH -> "Title must be $MAX_TITLE_LENGTH characters or fewer."
            else -> null
        }

        val locationError = if (normalized.location.length > MAX_LOCATION_LENGTH) {
            "Location must be $MAX_LOCATION_LENGTH characters or fewer."
        } else {
            null
        }

        val timeError = validateTimeWindow(normalized.startMinute, normalized.endMinute)

        return ScheduleValidationErrors(
            titleError = titleError,
            locationError = locationError,
            timeError = timeError
        )
    }

    private fun validateTimeWindow(startMinute: Int, endMinute: Int): String? = when {
        startMinute !in 0..1425 -> "Start time must be between 12:00 AM and 11:45 PM."
        endMinute !in 15..1440 -> "End time must be between 12:15 AM and 12:00 AM."
        endMinute <= startMinute -> "End time must be after start time."
        endMinute - startMinute < MIN_DURATION_MINUTES -> "Session must be at least $MIN_DURATION_MINUTES minutes."
        else -> null
    }
}
