package com.boardbuddy.model

import kotlinx.datetime.LocalDate

/**
 * Stored weekly recurring class or dated one-off block.
 */
data class ScheduleBlock(
    val id: String,
    val subjectId: String?,
    val title: String,
    val location: String,
    val isRecurring: Boolean,
    val dayOfWeek: Int?,
    val specificDate: LocalDate?,
    val startMinute: Int,
    val endMinute: Int,
    val colorHex: String,
    val reminderMinutesBefore: Int?,
    val reminderMuted: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Single-date exception applied to a recurring [ScheduleBlock] occurrence.
 */
data class ScheduleOverride(
    val id: String,
    val blockId: String,
    val occurrenceDate: LocalDate,
    val isCanceled: Boolean,
    val overrideDate: LocalDate?,
    val overrideTitle: String?,
    val overrideLocation: String?,
    val overrideStartMinute: Int?,
    val overrideEndMinute: Int?,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Resolved renderable schedule session for a specific date after applying any override.
 */
data class ScheduleInstance(
    val blockId: String,
    val subjectId: String?,
    val subjectCode: String?,
    val originalOccurrenceDate: LocalDate,
    val effectiveDate: LocalDate,
    val title: String,
    val location: String,
    val startMinute: Int,
    val endMinute: Int,
    val colorHex: String,
    val isRecurring: Boolean,
    val isOverridden: Boolean,
    val isCanceled: Boolean,
    val reminderMinutesBefore: Int?,
    val reminderMuted: Boolean
)

/**
 * Schedule instance annotated with horizontal column placement for overlapping day intervals.
 */
data class PositionedScheduleInstance(
    val instance: ScheduleInstance,
    val columnIndex: Int,
    val totalColumns: Int
)

/**
 * Form payload for creating or updating a recurring/one-off [ScheduleBlock].
 */
data class ScheduleBlockDraft(
    val subjectId: String? = null,
    val title: String = "",
    val location: String = "",
    val isRecurring: Boolean = true,
    val dayOfWeek: Int? = 1,
    val specificDate: LocalDate? = null,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val colorHex: String = SubjectColorPalette.defaultHex,
    val reminderMinutesBefore: Int? = null,
    val reminderMuted: Boolean = false
) {
    fun normalized(): ScheduleBlockDraft = copy(
        subjectId = subjectId?.trim()?.takeIf { it.isNotEmpty() },
        title = title.trim(),
        location = location.trim(),
        dayOfWeek = if (isRecurring) dayOfWeek else null,
        specificDate = if (isRecurring) null else specificDate,
        colorHex = colorHex.trim().uppercase()
    )
}

/**
 * Form payload for overriding a single occurrence of a recurring [ScheduleBlock].
 */
data class ScheduleOverrideDraft(
    val overrideDate: LocalDate,
    val title: String,
    val location: String,
    val startMinute: Int,
    val endMinute: Int
) {
    fun normalized(): ScheduleOverrideDraft = copy(
        title = title.trim(),
        location = location.trim()
    )
}
