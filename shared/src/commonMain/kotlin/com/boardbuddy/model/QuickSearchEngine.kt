package com.boardbuddy.model

enum class SearchResultKind(val label: String) {
    SUBJECT("Subject"),
    ASSIGNMENT("Deadline"),
    NOTE("Note"),
    ATTACHMENT("File")
}

/**
 * Ranked match returned by the global `Ctrl+K` quick search modal.
 */
data class QuickSearchResult(
    val kind: SearchResultKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: String,
    val score: Int,
    val linkedTargetType: AttachmentTargetType? = null,
    val linkedTargetId: String? = null
)

/**
 * Pure offline search engine spanning Subjects, Assignments/Deadlines, Notes, and saved Attachments.
 */
object QuickSearchEngine {

    fun search(
        query: String,
        subjects: List<Subject>,
        assignments: List<Assignment>,
        notes: List<Note>,
        attachments: List<Attachment>,
        attachmentLinks: List<AttachmentLink>,
        maxResults: Int = 24
    ): List<QuickSearchResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val subjectsById = subjects.associateBy { it.id }
        val linksByAttachmentId = attachmentLinks.groupBy { it.attachmentId }
        val results = mutableListOf<QuickSearchResult>()

        // 1. Subjects
        for (subject in subjects) {
            val score = maxOf(
                scoreField(subject.code, q, base = 100),
                scoreField(subject.name, q, base = 90),
                scoreField(subject.instructor, q, base = 50),
                scoreField(subject.room, q, base = 45),
                scoreField(subject.description, q, base = 30)
            )
            if (score > 0) {
                val subtitle = listOfNotNull(
                    subject.code,
                    subject.instructor.takeIf { it.isNotBlank() },
                    subject.room.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                results += QuickSearchResult(
                    kind = SearchResultKind.SUBJECT,
                    id = subject.id,
                    title = subject.name,
                    subtitle = subtitle,
                    accentHex = subject.colorHex,
                    score = score
                )
            }
        }

        // 2. Assignments / Deadlines
        for (assignment in assignments) {
            val subject = assignment.subjectId?.let { subjectsById[it] }
            val score = maxOf(
                scoreField(assignment.title, q, base = 95),
                scoreField(subject?.code.orEmpty(), q, base = 60),
                scoreField(subject?.name.orEmpty(), q, base = 55),
                scoreField(assignment.description, q, base = 35)
            )
            if (score > 0) {
                val due = "${ScheduleEngine.formatShortDate(assignment.dueDate)} at ${ScheduleEngine.formatMinuteOfDay(assignment.dueMinute)}"
                val subtitle = listOfNotNull(
                    subject?.code ?: "Standalone",
                    assignment.status.label,
                    due
                ).joinToString(" • ")
                results += QuickSearchResult(
                    kind = SearchResultKind.ASSIGNMENT,
                    id = assignment.id,
                    title = assignment.title,
                    subtitle = subtitle,
                    accentHex = subject?.colorHex ?: "#455A64",
                    score = score
                )
            }
        }

        // 3. Notes
        for (note in notes) {
            val subject = note.subjectId?.let { subjectsById[it] }
            val score = maxOf(
                scoreField(note.title, q, base = 92),
                scoreField(subject?.code.orEmpty(), q, base = 55),
                scoreField(subject?.name.orEmpty(), q, base = 50),
                scoreField(note.contentMarkdown, q, base = 35)
            )
            if (score > 0) {
                val scope = when {
                    note.assignmentId != null -> "Attached to Deadline"
                    note.scheduleBlockId != null -> "Attached to Class"
                    subject != null -> subject.code
                    else -> "Standalone Note"
                }
                val snippet = MarkdownEngine.plainPreviewSnippet(note.contentMarkdown, maxChars = 70)
                val subtitle = if (snippet.isNotEmpty()) "$scope • $snippet" else scope
                results += QuickSearchResult(
                    kind = SearchResultKind.NOTE,
                    id = note.id,
                    title = note.title,
                    subtitle = subtitle,
                    accentHex = subject?.colorHex ?: "#1F5FD6",
                    score = score
                )
            }
        }

        // 4. Saved Attachments
        for (attachment in attachments) {
            val score = scoreField(attachment.originalName, q, base = 85)
            if (score > 0) {
                val firstLink = linksByAttachmentId[attachment.id]?.firstOrNull()
                val linkHint = when (firstLink?.targetType) {
                    AttachmentTargetType.SUBJECT -> subjectsById[firstLink.targetId]?.code?.let { "In $it" } ?: "In Subject"
                    AttachmentTargetType.NOTE -> "Attached to Note"
                    AttachmentTargetType.ASSIGNMENT -> "Attached to Deadline"
                    AttachmentTargetType.SCHEDULE_BLOCK -> "Attached to Class"
                    null -> "Saved File"
                }
                results += QuickSearchResult(
                    kind = SearchResultKind.ATTACHMENT,
                    id = attachment.id,
                    title = attachment.originalName,
                    subtitle = "${AttachmentConstants.formatFileSize(attachment.sizeBytes)} • $linkHint",
                    accentHex = "#455A64",
                    score = score,
                    linkedTargetType = firstLink?.targetType,
                    linkedTargetId = firstLink?.targetId
                )
            }
        }

        return results
            .sortedWith(compareByDescending<QuickSearchResult> { it.score }.thenBy { it.title.lowercase() })
            .take(maxResults)
    }

    private fun scoreField(value: String, queryLower: String, base: Int): Int {
        if (value.isBlank()) return 0
        val lower = value.lowercase()
        return when {
            lower == queryLower -> base + 30
            lower.startsWith(queryLower) -> base + 15
            lower.contains(queryLower) -> base
            else -> 0
        }
    }
}
