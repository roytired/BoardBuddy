package com.boardbuddy.model

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A curated subject color swatch with guaranteed white-text contrast.
 */
data class SubjectColorSwatch(
    val name: String,
    val hex: String
)

/**
 * Blackboard Ultra-inspired subject accent colors and WCAG contrast helpers.
 */
object SubjectColorPalette {
    val swatches: List<SubjectColorSwatch> = listOf(
        SubjectColorSwatch("Crimson", "#C62828"),
        SubjectColorSwatch("Cobalt", "#1565C0"),
        SubjectColorSwatch("Teal", "#00796B"),
        SubjectColorSwatch("Plum", "#6A1B9A"),
        SubjectColorSwatch("Amber", "#B45309"),
        SubjectColorSwatch("Forest", "#2E7D32"),
        SubjectColorSwatch("Indigo", "#283593"),
        SubjectColorSwatch("Magenta", "#AD1457"),
        SubjectColorSwatch("Slate", "#455A64"),
        SubjectColorSwatch("Rust", "#BF360C")
    )

    val defaultHex: String = swatches[1].hex

    private val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")

    fun isValidHex(hex: String): Boolean = hexRegex.matches(hex.trim())

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF1565C0)): Color {
        val cleaned = hex.trim()
        if (!isValidHex(cleaned)) return fallback
        val rgb = cleaned.substring(1).toLongOrNull(16) ?: return fallback
        return Color((0xFF000000L or rgb).toInt())
    }

    /**
     * Computes relative WCAG 2.1 luminance in pure Kotlin for JVM and multiplatform unit tests.
     */
    fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble().coerceIn(0.0, 1.0)
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Computes WCAG 2.1 contrast ratio between two opaque colors (1.0 to 21.0).
     */
    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Adjusts a subject accent color so text/badges remain legible against dark surfaces.
     */
    fun readableOnSurface(accent: Color, isDark: Boolean): Color {
        if (!isDark) return accent
        val darkCardReference = Color(0xFF332623)
        if (contrastRatio(accent, darkCardReference) >= 4.5) return accent
        for (step in 1..15) {
            val fraction = step * 0.05f
            val candidate = Color(
                red = accent.red + (1f - accent.red) * fraction,
                green = accent.green + (1f - accent.green) * fraction,
                blue = accent.blue + (1f - accent.blue) * fraction,
                alpha = accent.alpha
            )
            if (contrastRatio(candidate, darkCardReference) >= 4.5) {
                return candidate
            }
        }
        return Color(
            red = accent.red + (1f - accent.red) * 0.75f,
            green = accent.green + (1f - accent.green) * 0.75f,
            blue = accent.blue + (1f - accent.blue) * 0.75f,
            alpha = accent.alpha
        )
    }
}
