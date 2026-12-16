package com.boardbuddy.model

import com.boardbuddy.ui.notes.validatePreviewCheckboxToggle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MarkdownEngineTest {

    @Test
    fun parseBlocksAndToggleCheckboxAtExactLine() {
        val raw = """
            # Study Plan
            - Read Chapter 3
            - [ ] Complete problem set
            - [x] Submit lab outline
            Notes paragraph here.
        """.trimIndent()

        val blocks = MarkdownEngine.parseBlocks(raw)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(1, (blocks[0] as MarkdownBlock.Heading).level)
        assertTrue(blocks[1] is MarkdownBlock.BulletItem)
        val task1 = blocks[2] as MarkdownBlock.ChecklistItem
        assertEquals(2, task1.lineIndex)
        assertEquals(false, task1.checked)
        val task2 = blocks[3] as MarkdownBlock.ChecklistItem
        assertEquals(3, task2.lineIndex)
        assertEquals(true, task2.checked)
        assertTrue(blocks[4] is MarkdownBlock.Paragraph)

        assertEquals(1 to 2, MarkdownEngine.checklistProgress(raw))

        val toggledOnce = MarkdownEngine.toggleCheckboxAtLine(raw, 2)
        assertTrue(toggledOnce.contains("- [x] Complete problem set"))
        assertTrue(toggledOnce.contains("- [x] Submit lab outline"))
        assertEquals(2 to 2, MarkdownEngine.checklistProgress(toggledOnce))

        val toggledBack = MarkdownEngine.toggleCheckboxAtLine(toggledOnce, 3)
        assertTrue(toggledBack.contains("- [ ] Submit lab outline"))
        assertEquals(1 to 2, MarkdownEngine.checklistProgress(toggledBack))
    }

    @Test
    fun insertSyntaxSupportsHeadingBoldBulletAndCheckbox() {
        val (headingText, headingCursor) = MarkdownEngine.insertSyntax(
            text = "Lecture Summary",
            selectionStart = 15,
            selectionEnd = 15,
            action = MarkdownToolbarAction.HEADING
        )
        assertEquals("# Lecture Summary", headingText)
        assertEquals(17, headingCursor)

        val (boldSelected, boldCursor) = MarkdownEngine.insertSyntax(
            text = "Study key terms",
            selectionStart = 6,
            selectionEnd = 9,
            action = MarkdownToolbarAction.BOLD
        )
        assertEquals("Study **key** terms", boldSelected)
        assertEquals(13, boldCursor)

        val (boldEmpty, boldEmptyCursor) = MarkdownEngine.insertSyntax(
            text = "Note ",
            selectionStart = 5,
            selectionEnd = 5,
            action = MarkdownToolbarAction.BOLD
        )
        assertEquals("Note ****", boldEmpty)
        assertEquals(7, boldEmptyCursor)

        val (bulletText, bulletCursor) = MarkdownEngine.insertSyntax(
            text = "Line 1\nSecond",
            selectionStart = 13,
            selectionEnd = 13,
            action = MarkdownToolbarAction.BULLET
        )
        assertEquals("Line 1\n- Second", bulletText)
        assertEquals(15, bulletCursor)

        val (checkText, checkCursor) = MarkdownEngine.insertSyntax(
            text = "Line 1\nTask",
            selectionStart = 11,
            selectionEnd = 11,
            action = MarkdownToolbarAction.CHECKBOX
        )
        assertEquals("Line 1\n- [ ] Task", checkText)
        assertEquals(17, checkCursor)
    }

    @Test
    fun plainPreviewSnippetStripsMarkdownPrefixes() {
        val snippet = MarkdownEngine.plainPreviewSnippet("# Header\n- [ ] Task one\n**Bold** detail")
        assertEquals("Header • Task one • Bold detail", snippet)
    }

    @Test
    fun validatePreviewCheckboxToggleRejectsInvalidDraftWithBlankTitle() {
        val toggledMarkdown = MarkdownEngine.toggleCheckboxAtLine("- [ ] Read Chapter 1", 0)
        val invalidDraft = NoteDraft(title = "   ", contentMarkdown = toggledMarkdown)
        val invalidResult = validatePreviewCheckboxToggle(invalidDraft)
        assertFalse(invalidResult.isValid)
        assertNotNull(invalidResult.titleError)

        val validDraft = NoteDraft(title = "Reading List", contentMarkdown = toggledMarkdown)
        val validResult = validatePreviewCheckboxToggle(validDraft)
        assertTrue(validResult.isValid)
    }
}
