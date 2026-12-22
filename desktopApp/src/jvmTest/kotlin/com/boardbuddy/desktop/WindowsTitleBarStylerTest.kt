package com.boardbuddy.desktop

import androidx.compose.ui.graphics.toArgb
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import com.boardbuddy.ui.theme.resolveBoardBuddyPalette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsTitleBarStylerTest {

    @Test
    fun argbToWin32ColorRefSwapsRedAndBlueAndClearsAlpha() {
        assertEquals(0x000000FF, WindowsTitleBarStyler.argbToWin32ColorRef(0xFFFF0000.toInt()))
        assertEquals(0x0000FF00, WindowsTitleBarStyler.argbToWin32ColorRef(0xFF00FF00.toInt()))
        assertEquals(0x00FF0000, WindowsTitleBarStyler.argbToWin32ColorRef(0xFF0000FF.toInt()))
        assertEquals(0x00171412, WindowsTitleBarStyler.argbToWin32ColorRef(0xFF121417.toInt()))
        assertEquals(0x00261B0A, WindowsTitleBarStyler.argbToWin32ColorRef(0xFF0A1B26.toInt()))
    }

    @Test
    fun darkPresetRailColorsProduceValidWin32ColorRefs() {
        for (preset in ThemePreset.entries) {
            val palette = resolveBoardBuddyPalette(preset, ThemeMode.DARK)
            val colorRef = WindowsTitleBarStyler.argbToWin32ColorRef(palette.railBg.toArgb())
            assertEquals(0, colorRef and 0xFF000000.toInt(), "Alpha byte must be zero for $preset")
        }
    }

    @Test
    fun applyToZeroHwndReturnsFalseSafely() {
        assertFalse(WindowsTitleBarStyler.applyToHwnd(0L, isDark = true, darkCaptionColorArgb = 0xFF121417.toInt()))
    }

    @Test
    fun ffmBridgeIsSupportedOnWindowsJdk22Plus() {
        val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val javaMajor = Runtime.version().feature()
        if (isWindows && javaMajor >= 22) {
            assertTrue(
                WindowsTitleBarStyler.isSupported(),
                "Expected FFM title bar bridge to initialize on Windows JDK $javaMajor"
            )
        }
    }
}
