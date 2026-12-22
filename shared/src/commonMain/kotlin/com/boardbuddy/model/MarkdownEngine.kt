package com.boardbuddy.model

enum class MarkdownToolbarAction(val label: String) {
    HEADING("# Heading"),
    BOLD("**Bold**"),
    BULLET("• List"),
    CHECKBOX("☐ Task")
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class ChecklistItem(val lineIndex: Int, val checked: Boolean, val text: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data object BlankLine : MarkdownBlock
}

/**
 * Lightweight, pure-Kotlin Markdown parser, syntax-inserting toolbar helper,
 * and interactive checklist line-toggler (Guardrail #2).
 */
object MarkdownEngine {

    private val headingRegex = Regex("^(#{1,3})\\s+(.*)$")
    private val checklistRegex = Regex("^\\s*[-*]\\s+\\[([ xX])]\\s*(.*)$")
    private val bulletRegex = Regex("^\\s*[-*]\\s+(.*)$")
    private val checklistPrefixRegex = Regex("^[-*]\\s+\\[[ xX]]\\s*")
    private val bulletPrefixRegex = Regex("^[-*]\\s+")

    fun parseBlocks(markdown: String): List<MarkdownBlock> {
        if (markdown.isEmpty()) return emptyList()
        val lines = markdown.replace("\r\n", "\n").split('\n')
        return lines.mapIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                MarkdownBlock.BlankLine
            } else {
                val checklistMatch = checklistRegex.matchEntire(rawLine)
                if (checklistMatch != null) {
                    val mark = checklistMatch.groupValues[1]
                    val body = checklistMatch.groupValues[2]
                    MarkdownBlock.ChecklistItem(
                        lineIndex = index,
                        checked = mark.equals("x", ignoreCase = true),
                        text = body
                    )
                } else {
                    val headingMatch = headingRegex.matchEntire(trimmed)
                    if (headingMatch != null) {
                        MarkdownBlock.Heading(
                            level = headingMatch.groupValues[1].length,
                            text = headingMatch.groupValues[2]
                        )
                    } else {
                        val bulletMatch = bulletRegex.matchEntire(rawLine)
                        if (bulletMatch != null) {
                            MarkdownBlock.BulletItem(text = bulletMatch.groupValues[1])
                        } else {
                            MarkdownBlock.Paragraph(text = rawLine)
                        }
                    }
                }
            }
        }
    }

    /**
     * Toggles `- [ ]` <-> `- [x]` at [lineIndex] in [markdown], leaving all other lines untouched.
     */
    fun toggleCheckboxAtLine(markdown: String, lineIndex: Int): String {
        val usesCrlf = markdown.contains("\r\n")
        val separator = if (usesCrlf) "\r\n" else "\n"
        val lines = markdown.replace("\r\n", "\n").split('\n').toMutableList()
        if (lineIndex !in lines.indices) return markdown

        val line = lines[lineIndex]
        val match = checklistRegex.matchEntire(line) ?: return markdown
        val currentlyChecked = match.groupValues[1].equals("x", ignoreCase = true)
        val openBracket = line.indexOf('[')
        if (openBracket < 0 || openBracket + 2 >= line.length) return markdown

        val replacementChar = if (currentlyChecked) ' ' else 'x'
        lines[lineIndex] = line.substring(0, openBracket + 1) + replacementChar + line.substring(openBracket + 2)
        return lines.joinToString(separator)
    }

    /**
     * Inserts raw Markdown syntax at the active selection/cursor and returns the updated text
     * paired with the new cursor offset.
     */
    fun insertSyntax(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        action: MarkdownToolbarAction
    ): Pair<String, Int> {
        val safeStart = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val safeEnd = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)

        return when (action) {
            MarkdownToolbarAction.BOLD -> {
                if (safeStart == safeEnd) {
                    val updated = text.substring(0, safeStart) + "****" + text.substring(safeEnd)
                    updated to (safeStart + 2)
                } else {
                    val selected = text.substring(safeStart, safeEnd)
                    val updated = text.substring(0, safeStart) + "**" + selected + "**" + text.substring(safeEnd)
                    updated to (safeEnd + 4)
                }
            }
            MarkdownToolbarAction.HEADING -> insertLinePrefix(text, safeStart, "# ")
            MarkdownToolbarAction.BULLET -> insertLinePrefix(text, safeStart, "- ")
            MarkdownToolbarAction.CHECKBOX -> insertLinePrefix(text, safeStart, "- [ ] ")
        }
    }

    private fun insertLinePrefix(text: String, cursor: Int, prefix: String): Pair<String, Int> {
        val lineStart = if (cursor == 0) 0 else text.lastIndexOf('\n', startIndex = cursor - 1) + 1
        val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
        return updated to (cursor + prefix.length)
    }

    fun checklistProgress(markdown: String): Pair<Int, Int> {
        val items = parseBlocks(markdown).filterIsInstance<MarkdownBlock.ChecklistItem>()
        if (items.isEmpty()) return 0 to 0
        return items.count { it.checked } to items.size
    }

    fun plainPreviewSnippet(markdown: String, maxChars: Int = 120): String {
        val cleaned = markdown
            .replace("\r\n", "\n")
            .split('\n')
            .mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    null
                } else {
                    trimmed
                        .removePrefix("### ")
                        .removePrefix("## ")
                        .removePrefix("# ")
                        .replace(checklistPrefixRegex, "")
                        .replace(bulletPrefixRegex, "")
                        .replace("**", "")
                        .trim()
                        .takeIf { it.isNotEmpty() }
                }
            }
            .joinToString(" • ")

        return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars - 1).trimEnd() + "…"
    }
}
