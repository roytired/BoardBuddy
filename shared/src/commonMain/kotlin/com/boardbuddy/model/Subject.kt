package com.boardbuddy.model

/**
 * Core course/subject entity stored locally in SQLite.
 */
data class Subject(
    val id: String,
    val code: String,
    val name: String,
    val instructor: String,
    val room: String,
    val colorHex: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Subject paired with aggregate counts for Blackboard Ultra course cards.
 */
data class SubjectWithStats(
    val subject: Subject,
    val scheduleCount: Int,
    val openAssignmentCount: Int,
    val noteCount: Int
)

/**
 * Editable form payload used when creating or updating a subject.
 */
data class SubjectDraft(
    val code: String = "",
    val name: String = "",
    val instructor: String = "",
    val room: String = "",
    val colorHex: String = SubjectColorPalette.defaultHex,
    val description: String = ""
) {
    fun normalized(): SubjectDraft = copy(
        code = code.trim(),
        name = name.trim(),
        instructor = instructor.trim(),
        room = room.trim(),
        colorHex = colorHex.trim().uppercase(),
        description = description.trim()
    )
}
