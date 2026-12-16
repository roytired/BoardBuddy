package com.boardbuddy.model

import kotlinx.datetime.LocalDate

enum class AssignmentStatus(val dbValue: String, val label: String) {
    TODO("TODO", "To Do"),
    IN_PROGRESS("IN_PROGRESS", "In Progress"),
    DONE("DONE", "Done");

    companion object {
        fun fromDb(raw: String): AssignmentStatus =
            entries.firstOrNull { it.dbValue.equals(raw.trim(), ignoreCase = true) } ?: TODO
    }
}

enum class AssignmentPriority(val dbValue: String, val label: String, val sortWeight: Int) {
    HIGH("HIGH", "High", 0),
    MEDIUM("MEDIUM", "Medium", 1),
    LOW("LOW", "Low", 2);

    companion object {
        fun fromDb(raw: String): AssignmentPriority =
            entries.firstOrNull { it.dbValue.equals(raw.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class DeadlineBucket(val label: String) {
    OVERDUE("Overdue"),
    DUE_TODAY("Due Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed")
}

enum class DeadlineTimeFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    TODAY("Due Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed")
}

/**
 * Assignment / deadline entity stored locally in SQLite.
 */
data class Assignment(
    val id: String,
    val subjectId: String?,
    val title: String,
    val description: String,
    val dueDate: LocalDate,
    val dueMinute: Int,
    val status: AssignmentStatus,
    val priority: AssignmentPriority,
    val reminderOffsetsMinutes: List<Int>?,
    val reminderMuted: Boolean,
    val completedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Editable form payload for creating or updating an [Assignment].
 */
data class AssignmentDraft(
    val subjectId: String? = null,
    val title: String = "",
    val description: String = "",
    val dueDate: LocalDate? = null,
    val dueMinute: Int = 23 * 60 + 59,
    val status: AssignmentStatus = AssignmentStatus.TODO,
    val priority: AssignmentPriority = AssignmentPriority.MEDIUM,
    val reminderOffsetsMinutes: List<Int>? = null,
    val reminderMuted: Boolean = false
) {
    fun normalized(): AssignmentDraft = copy(
        subjectId = subjectId?.trim()?.takeIf { it.isNotEmpty() },
        title = title.trim(),
        description = description.trim(),
        reminderOffsetsMinutes = if (reminderMuted) {
            null
        } else {
            reminderOffsetsMinutes?.distinct()?.sortedDescending()?.takeIf { it.isNotEmpty() }
        }
    )
}
