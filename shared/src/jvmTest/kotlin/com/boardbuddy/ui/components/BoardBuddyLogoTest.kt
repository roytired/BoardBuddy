package com.boardbuddy.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class BoardBuddyLogoTest {

    @Test
    fun officialLogoResourceLoadsAt512x512() {
        val bitmap = loadBoardBuddyLogoBitmap()
        assertNotNull(bitmap, "Expected /boardbuddy-logo.png resource to load on JVM")
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)
    }

    @Test
    fun officialLogoPainterHasMatchingIntrinsicSize() {
        val painter = createBoardBuddyLogoPainter()
        assertEquals(512f, painter.intrinsicSize.width)
        assertEquals(512f, painter.intrinsicSize.height)
    }
}
