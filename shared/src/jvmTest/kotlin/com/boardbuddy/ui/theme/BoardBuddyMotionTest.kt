package com.boardbuddy.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BoardBuddyMotionTest {

    @Test
    fun motionDurationsStayWithinTightBounds() {
        assertTrue(BoardBuddyMotion.DURATION_FAST > 0)
        assertTrue(BoardBuddyMotion.DURATION_FAST < BoardBuddyMotion.DURATION_SCREEN)
        assertTrue(BoardBuddyMotion.DURATION_SCREEN < BoardBuddyMotion.DURATION_PANEL_ENTER)
        assertTrue(BoardBuddyMotion.DURATION_DIALOG_EXIT <= BoardBuddyMotion.DURATION_DIALOG_ENTER)
        assertTrue(BoardBuddyMotion.DURATION_PANEL_EXIT <= BoardBuddyMotion.DURATION_PANEL_ENTER)
        assertTrue(BoardBuddyMotion.DURATION_PANEL_ENTER <= 300)
    }

    @Test
    fun pressScaleHierarchyIsOrderedAndSubtle() {
        assertTrue(BoardBuddyMotion.ICON_PRESSED_SCALE < BoardBuddyMotion.BUTTON_PRESSED_SCALE)
        assertTrue(BoardBuddyMotion.BUTTON_PRESSED_SCALE < BoardBuddyMotion.DEFAULT_CLICKABLE_PRESSED_SCALE)
        assertTrue(BoardBuddyMotion.DEFAULT_CLICKABLE_PRESSED_SCALE < BoardBuddyMotion.CARD_PRESSED_SCALE)
        assertTrue(BoardBuddyMotion.CARD_PRESSED_SCALE < 1f)
        assertTrue(BoardBuddyMotion.ICON_PRESSED_SCALE >= 0.90f)
    }

    @Test
    fun tactileIndicationEqualityAndHashCodeContractsHold() {
        val lightA = BoardBuddyMotion.tactileIndication(isDark = false)
        val lightB = BoardBuddyMotion.tactileIndication(isDark = false)
        val dark = BoardBuddyMotion.tactileIndication(isDark = true)
        val lightTintOnly = BoardBuddyMotion.tintOnlyIndication(isDark = false)
        val railTintOnlyA = BoardBuddyMotion.railTintOnlyIndication()
        val railTintOnlyB = BoardBuddyMotion.railTintOnlyIndication()

        assertEquals(lightA, lightB)
        assertEquals(lightA.hashCode(), lightB.hashCode())
        assertNotEquals(lightA, dark)
        assertNotEquals(lightA, lightTintOnly)
        assertEquals(railTintOnlyA, railTintOnlyB)
        assertEquals(railTintOnlyA.hashCode(), railTintOnlyB.hashCode())
    }
}
