package com.boardbuddy.model

/**
 * Markdown note entity, either standalone or linked to a subject, schedule block, or assignment.
 */
data class Note(
    val id: String,
    val title: String,
    val contentMarkdown: String,
    val subjectId: String?,
    val scheduleBlockId: String?,
    val assignmentId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Editable form payload for creating or updating a [Note].
 */
data class NoteDraft(
    val title: String = "",
    val contentMarkdown: String = "",
    val subjectId: String? = null,
    val scheduleBlockId: String? = null,
    val assignmentId: String? = null
) {
    fun normalized(): NoteDraft = copy(
        title = title.trim(),
        contentMarkdown = contentMarkdown.trimEnd(),
        subjectId = subjectId?.trim()?.takeIf { it.isNotEmpty() },
        scheduleBlockId = scheduleBlockId?.trim()?.takeIf { it.isNotEmpty() },
        assignmentId = assignmentId?.trim()?.takeIf { it.isNotEmpty() }
    )
}

/**
 * Field-level validation errors for creating or updating a [Note].
 */
data class NoteValidationErrors(
    val titleError: String? = null,
    val contentError: String? = null
) {
    val isValid: Boolean
        get() = titleError == null && contentError == null
}

/**
 * Validates [NoteDraft] payloads prior to SQLite persistence.
 */
object NoteValidator {
    const val MAX_TITLE_LENGTH = 140
    const val MAX_CONTENT_LENGTH = 50_000

    fun validate(draft: NoteDraft): NoteValidationErrors {
        val normalized = draft.normalized()

        val titleError = when {
            normalized.title.isEmpty() -> "Note title is required."
            normalized.title.length > MAX_TITLE_LENGTH -> "Title must be $MAX_TITLE_LENGTH characters or fewer."
            else -> null
        }

        val contentError = if (normalized.contentMarkdown.length > MAX_CONTENT_LENGTH) {
            "Note content must be $MAX_CONTENT_LENGTH characters or fewer."
        } else {
            null
        }

        return NoteValidationErrors(
            titleError = titleError,
            contentError = contentError
        )
    }
}
