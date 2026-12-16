package com.boardbuddy.model

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubjectColorPaletteTest {

    @Test
    fun allSwatchesAreValidAndHaveWcagContrastWithWhiteText() {
        assertEquals(10, SubjectColorPalette.swatches.size)

        SubjectColorPalette.swatches.forEach { swatch ->
            assertTrue(
                SubjectColorPalette.isValidHex(swatch.hex),
                "Swatch ${swatch.name} has invalid hex ${swatch.hex}"
            )
            val color = SubjectColorPalette.parseHexColor(swatch.hex)
            val contrast = SubjectColorPalette.contrastRatio(Color.White, color)
            assertTrue(
                contrast >= 4.5,
                "Swatch ${swatch.name} (${swatch.hex}) contrast $contrast is below 4.5:1"
            )
        }
    }
}
