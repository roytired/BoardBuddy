package com.boardbuddy.ui.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlideOverStackTest {

    @Test
    fun stackEnforcesMaxDepthTwoAndPopsCleanly() {
        val empty = SlideOverStack<String>()
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.depth)
        assertNull(empty.top)

        val one = empty.push("Detail")
        assertEquals(1, one.depth)
        assertEquals("Detail", one.top)

        val two = one.push("EditForm")
        assertEquals(2, two.depth)
        assertEquals("EditForm", two.top)
        assertEquals(listOf("Detail", "EditForm"), two.layers)

        // Pushing a 3rd panel replaces the top-most layer rather than exceeding maxDepth = 2
        val capped = two.push("OtherForm")
        assertEquals(2, capped.depth)
        assertEquals(listOf("Detail", "OtherForm"), capped.layers)

        val poppedOnce = capped.pop()
        assertEquals(1, poppedOnce.depth)
        assertEquals("Detail", poppedOnce.top)

        val poppedTwice = poppedOnce.pop()
        assertTrue(poppedTwice.isEmpty)

        // Popping empty stack is a safe no-op
        assertEquals(poppedTwice, poppedTwice.pop())

        val cleared = two.clear()
        assertTrue(cleared.isEmpty)
    }
}
