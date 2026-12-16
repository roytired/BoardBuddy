package com.boardbuddy.ui.components

import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardBuddyLogoTest {

    @Test
    fun logoPainterExposesRequestedIntrinsicSizes() {
        val defaultPainter = createBoardBuddyLogoPainter()
        assertEquals(Size(256f, 256f), defaultPainter.intrinsicSize)

        val trayPainter = createBoardBuddyLogoPainter(64f)
        assertEquals(Size(64f, 64f), trayPainter.intrinsicSize)

        val railPainter = BoardBuddyLogoPainter(36f)
        assertEquals(Size(36f, 36f), railPainter.intrinsicSize)
        assertTrue(railPainter.intrinsicSize.minDimension > 0f)
    }
}
