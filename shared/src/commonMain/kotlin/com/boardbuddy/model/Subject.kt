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

/**
 * Returns [selectedSubjectId] if it still matches a loaded subject (or equals [preserveValue]),
 * otherwise returns `null` so stale filters clear cleanly after deletion.
 */
fun resolveValidSubjectFilter(
    selectedSubjectId: String?,
    subjects: List<Subject>,
    preserveValue: String? = null
): String? {
    if (selectedSubjectId == null) return null
    if (preserveValue != null && selectedSubjectId == preserveValue) return selectedSubjectId
    return if (subjects.any { it.id == selectedSubjectId }) selectedSubjectId else null
}
