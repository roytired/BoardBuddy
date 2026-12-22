package com.boardbuddy.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.boardbuddy.ui.theme.boardBuddyTypography
import com.boardbuddy.ui.theme.resolveBoardBuddyPalette
import com.boardbuddy.ui.theme.toMaterialColorScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemeModelsTest {

    @Test
    fun themeModeParsesAndFallsBackSafely() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("dark"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("  DARK  "))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey(""))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("midnight_unknown"))

        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.toggled())
        assertEquals(ThemeMode.LIGHT, ThemeMode.DARK.toggled())
    }

    @Test
    fun themePresetParsesAllPresetsAndFallsBackSafely() {
        ThemePreset.entries.forEach { preset ->
            assertEquals(preset, ThemePreset.fromStorageKey(preset.storageKey))
            assertEquals(preset, ThemePreset.fromStorageKey(" ${preset.storageKey.uppercase()} "))
            assertEquals(preset, ThemePreset.fromStorageKey(preset.name))
        }
        assertEquals(ThemePreset.SLATE, ThemePreset.fromStorageKey(null))
        assertEquals(ThemePreset.SLATE, ThemePreset.fromStorageKey("   "))
        assertEquals(ThemePreset.SLATE, ThemePreset.fromStorageKey("neon_cyberpunk"))
    }

    @Test
    fun allSixPresetsInLightAndDarkMeetContrastGuardrails() {
        ThemePreset.entries.forEach { preset ->
            ThemeMode.entries.forEach { mode ->
                val p = resolveBoardBuddyPalette(preset, mode)
                val label = "${preset.name}/${mode.name}"

                assertTrue(
                    SubjectColorPalette.contrastRatio(p.textPrimary, p.workspaceBg) >= 7.0,
                    "$label textPrimary on workspaceBg"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.textPrimary, p.surfaceCard) >= 7.0,
                    "$label textPrimary on surfaceCard"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.textSecondary, p.surfaceCard) >= 4.5,
                    "$label textSecondary on surfaceCard"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.railTextPrimary, p.railBg) >= 7.0,
                    "$label railTextPrimary on railBg"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.railTextMuted, p.railBg) >= 4.5,
                    "$label railTextMuted on railBg"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.onBrandPrimary, p.brandPrimary) >= 4.5,
                    "$label onBrandPrimary on brandPrimary"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.brandPrimary, p.surfaceCard) >= 4.5,
                    "$label brandPrimary on surfaceCard"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.brandPrimary, p.brandPrimarySoft) >= 4.5,
                    "$label brandPrimary on brandPrimarySoft"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.onSuccess, p.success) >= 4.5,
                    "$label onSuccess on success"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.success, p.successSoft) >= 4.5,
                    "$label success on successSoft"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.warning, p.warningSoft) >= 4.5,
                    "$label warning on warningSoft"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.onDanger, p.danger) >= 4.5,
                    "$label onDanger on danger"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.danger, p.dangerSoft) >= 4.5,
                    "$label danger on dangerSoft"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.whiteboardDefaultInk, p.whiteboardCanvasBg) >= 10.0,
                    "$label whiteboardDefaultInk on whiteboardCanvasBg"
                )

                // Material3 Snackbar / Tooltip / Outline / Switch / Placeholder invariants
                val scheme = toMaterialColorScheme(p)
                assertEquals(p.borderStrong, scheme.outline, "$label scheme.outline")
                assertEquals(p.borderSubtle, scheme.outlineVariant, "$label scheme.outlineVariant")
                assertTrue(
                    SubjectColorPalette.contrastRatio(scheme.inverseOnSurface, scheme.inverseSurface) >= 7.0,
                    "$label inverseOnSurface on inverseSurface"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.textSecondary, p.surfaceMuted) >= 4.5,
                    "$label unchecked Switch thumb (textSecondary on surfaceMuted)"
                )
                assertEquals(
                    Color.Unspecified,
                    boardBuddyTypography(p).bodyLarge.color,
                    "$label bodyLarge must not hardcode color (preserves OutlinedTextField placeholder contrast)"
                )
                val headlineSmall = boardBuddyTypography(p).headlineSmall
                assertEquals(FontWeight.Bold, headlineSmall.fontWeight, "$label headlineSmall must be bold")
                assertEquals(p.textPrimary, headlineSmall.color, "$label headlineSmall must use textPrimary")
                assertTrue(
                    SubjectColorPalette.contrastRatio(p.railTextPrimary, p.railActive) >= 7.0,
                    "$label tooltip railTextPrimary on railActive"
                )
            }
        }
    }

    @Test
    fun subjectReadableOnSurfaceAdaptsForDarkCards() {
        ThemePreset.entries.forEach { preset ->
            val darkPalette = resolveBoardBuddyPalette(preset, ThemeMode.DARK)
            SubjectColorPalette.swatches.forEach { swatch ->
                val raw = SubjectColorPalette.parseHexColor(swatch.hex)
                assertEquals(raw, SubjectColorPalette.readableOnSurface(raw, isDark = false))

                val adapted = SubjectColorPalette.readableOnSurface(raw, isDark = true)
                assertTrue(
                    SubjectColorPalette.contrastRatio(adapted, darkPalette.surfaceCard) >= 4.5,
                    "Expected adapted ${swatch.name} to be readable on ${preset.name} dark surfaceCard"
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(adapted, darkPalette.surfaceMuted) >= 4.5,
                    "Expected adapted ${swatch.name} to be readable on ${preset.name} dark surfaceMuted"
                )
                val tintedCard = Color(
                    red = raw.red * 0.10f + darkPalette.surfaceCard.red * 0.90f,
                    green = raw.green * 0.10f + darkPalette.surfaceCard.green * 0.90f,
                    blue = raw.blue * 0.10f + darkPalette.surfaceCard.blue * 0.90f,
                    alpha = 1f
                )
                assertTrue(
                    SubjectColorPalette.contrastRatio(adapted, tintedCard) >= 4.5,
                    "Expected adapted ${swatch.name} to be readable on ${preset.name} dark 10%-tinted card"
                )
            }
        }
    }
}
