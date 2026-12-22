package com.boardbuddy.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset

/**
 * Full semantic palette resolved for a `(ThemePreset, ThemeMode)` pair.
 */
@Immutable
data class BoardBuddyPalette(
    val isDark: Boolean,
    val railBg: Color,
    val railHover: Color,
    val railActive: Color,
    val railAccent: Color,
    val railTextPrimary: Color,
    val railTextMuted: Color,
    val railDivider: Color,
    val workspaceBg: Color,
    val surfaceCard: Color,
    val surfaceMuted: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val brandPrimary: Color,
    val brandPrimaryHover: Color,
    val brandPrimarySoft: Color,
    val onBrandPrimary: Color,
    val success: Color,
    val successSoft: Color,
    val onSuccess: Color,
    val warning: Color,
    val warningSoft: Color,
    val warningBorder: Color,
    val danger: Color,
    val dangerSoft: Color,
    val onDanger: Color,
    val scrim: Color,
    val noteTag: Color,
    val attachmentTag: Color,
    val whiteboardCanvasBg: Color,
    val whiteboardGridDot: Color,
    val whiteboardDefaultInk: Color
)

private data class PresetAccentSpec(
    val railBgLight: Color,
    val railHoverLight: Color,
    val railActiveLight: Color,
    val railDividerLight: Color,
    val railBgDark: Color,
    val railHoverDark: Color,
    val railActiveDark: Color,
    val railDividerDark: Color,
    val railAccent: Color,
    val railTextPrimary: Color,
    val railTextMuted: Color,
    val workspaceBgLight: Color,
    val surfaceCardLight: Color,
    val surfaceMutedLight: Color,
    val borderSubtleLight: Color,
    val borderStrongLight: Color,
    val textPrimaryLight: Color,
    val textSecondaryLight: Color,
    val textMutedLight: Color,
    val brandPrimaryLight: Color,
    val brandPrimaryHoverLight: Color,
    val brandPrimarySoftLight: Color,
    val workspaceBgDark: Color,
    val surfaceCardDark: Color,
    val surfaceMutedDark: Color,
    val borderSubtleDark: Color,
    val borderStrongDark: Color,
    val textPrimaryDark: Color,
    val textSecondaryDark: Color,
    val textMutedDark: Color,
    val brandPrimaryDark: Color,
    val brandPrimaryHoverDark: Color,
    val brandPrimarySoftDark: Color,
    val onBrandPrimaryDark: Color,
    val whiteboardCanvasLight: Color,
    val whiteboardDotLight: Color,
    val whiteboardInkLight: Color,
    val whiteboardCanvasDark: Color,
    val whiteboardDotDark: Color,
    val whiteboardInkDark: Color
)

private fun buildPalette(spec: PresetAccentSpec, mode: ThemeMode): BoardBuddyPalette {
    val isDark = mode == ThemeMode.DARK
    return if (!isDark) {
        BoardBuddyPalette(
            isDark = false,
            railBg = spec.railBgLight,
            railHover = spec.railHoverLight,
            railActive = spec.railActiveLight,
            railAccent = spec.railAccent,
            railTextPrimary = spec.railTextPrimary,
            railTextMuted = spec.railTextMuted,
            railDivider = spec.railDividerLight,
            workspaceBg = spec.workspaceBgLight,
            surfaceCard = spec.surfaceCardLight,
            surfaceMuted = spec.surfaceMutedLight,
            borderSubtle = spec.borderSubtleLight,
            borderStrong = spec.borderStrongLight,
            textPrimary = spec.textPrimaryLight,
            textSecondary = spec.textSecondaryLight,
            textMuted = spec.textMutedLight,
            brandPrimary = spec.brandPrimaryLight,
            brandPrimaryHover = spec.brandPrimaryHoverLight,
            brandPrimarySoft = spec.brandPrimarySoftLight,
            onBrandPrimary = Color.White,
            success = Color(0xFF166534),
            successSoft = Color(0xFFDCFCE7),
            onSuccess = Color.White,
            warning = Color(0xFF92400E),
            warningSoft = Color(0xFFFEF3C7),
            warningBorder = Color(0xFFF59E0B),
            danger = Color(0xFFC62828),
            dangerSoft = Color(0xFFFEE2E2),
            onDanger = Color.White,
            scrim = Color(0xFF0F172A),
            noteTag = Color(0xFF00796B),
            attachmentTag = Color(0xFF455A64),
            whiteboardCanvasBg = spec.whiteboardCanvasLight,
            whiteboardGridDot = spec.whiteboardDotLight,
            whiteboardDefaultInk = spec.whiteboardInkLight
        )
    } else {
        BoardBuddyPalette(
            isDark = true,
            railBg = spec.railBgDark,
            railHover = spec.railHoverDark,
            railActive = spec.railActiveDark,
            railAccent = spec.railAccent,
            railTextPrimary = spec.railTextPrimary,
            railTextMuted = spec.railTextMuted,
            railDivider = spec.railDividerDark,
            workspaceBg = spec.workspaceBgDark,
            surfaceCard = spec.surfaceCardDark,
            surfaceMuted = spec.surfaceMutedDark,
            borderSubtle = spec.borderSubtleDark,
            borderStrong = spec.borderStrongDark,
            textPrimary = spec.textPrimaryDark,
            textSecondary = spec.textSecondaryDark,
            textMuted = spec.textMutedDark,
            brandPrimary = spec.brandPrimaryDark,
            brandPrimaryHover = spec.brandPrimaryHoverDark,
            brandPrimarySoft = spec.brandPrimarySoftDark,
            onBrandPrimary = spec.onBrandPrimaryDark,
            success = Color(0xFF4ADE80),
            successSoft = Color(0xFF122C1F),
            onSuccess = Color(0xFF052E16),
            warning = Color(0xFFFBBF24),
            warningSoft = Color(0xFF2F230D),
            warningBorder = Color(0xFFD97706),
            danger = Color(0xFFF87171),
            dangerSoft = Color(0xFF33181C),
            onDanger = Color(0xFF2D0A0A),
            scrim = Color(0xFF05070B),
            noteTag = Color(0xFF2DD4BF),
            attachmentTag = Color(0xFF94A3B8),
            whiteboardCanvasBg = spec.whiteboardCanvasDark,
            whiteboardGridDot = spec.whiteboardDotDark,
            whiteboardDefaultInk = spec.whiteboardInkDark
        )
    }
}

private val SlateSpec = PresetAccentSpec(
    railBgLight = Color(0xFF1F2124),
    railHoverLight = Color(0xFF2A2D32),
    railActiveLight = Color(0xFF31353C),
    railDividerLight = Color(0xFF32363E),
    railBgDark = Color(0xFF121417),
    railHoverDark = Color(0xFF1C1F24),
    railActiveDark = Color(0xFF252930),
    railDividerDark = Color(0xFF282C34),
    railAccent = Color(0xFF4F8CFF),
    railTextPrimary = Color(0xFFF3F4F6),
    railTextMuted = Color(0xFFA1A8B3),
    workspaceBgLight = Color(0xFFF4F5F7),
    surfaceCardLight = Color(0xFFFFFFFF),
    surfaceMutedLight = Color(0xFFF9FAFB),
    borderSubtleLight = Color(0xFFE2E5EA),
    borderStrongLight = Color(0xFFCBD2DC),
    textPrimaryLight = Color(0xFF111827),
    textSecondaryLight = Color(0xFF4B5563),
    textMutedLight = Color(0xFF6B7280),
    brandPrimaryLight = Color(0xFF1F5FD6),
    brandPrimaryHoverLight = Color(0xFF194EB5),
    brandPrimarySoftLight = Color(0xFFEBF2FF),
    workspaceBgDark = Color(0xFF111318),
    surfaceCardDark = Color(0xFF181C24),
    surfaceMutedDark = Color(0xFF1F242E),
    borderSubtleDark = Color(0xFF2B313D),
    borderStrongDark = Color(0xFF3B4354),
    textPrimaryDark = Color(0xFFF1F5F9),
    textSecondaryDark = Color(0xFFCBD5E1),
    textMutedDark = Color(0xFF94A3B8),
    brandPrimaryDark = Color(0xFF60A5FA),
    brandPrimaryHoverDark = Color(0xFF93C5FD),
    brandPrimarySoftDark = Color(0xFF1A2942),
    onBrandPrimaryDark = Color(0xFF0A1426),
    whiteboardCanvasLight = Color(0xFFFFFFFF),
    whiteboardDotLight = Color(0xFFD1D5DB),
    whiteboardInkLight = Color(0xFF111827),
    whiteboardCanvasDark = Color(0xFF161920),
    whiteboardDotDark = Color(0xFF2E3544),
    whiteboardInkDark = Color(0xFFF1F5F9)
)

private val OceanSpec = PresetAccentSpec(
    railBgLight = Color(0xFF102A3A),
    railHoverLight = Color(0xFF17384D),
    railActiveLight = Color(0xFF1E4660),
    railDividerLight = Color(0xFF234B63),
    railBgDark = Color(0xFF0A1B26),
    railHoverDark = Color(0xFF112938),
    railActiveDark = Color(0xFF18364A),
    railDividerDark = Color(0xFF1F3E52),
    railAccent = Color(0xFF38BDF8),
    railTextPrimary = Color(0xFFF0F9FF),
    railTextMuted = Color(0xFF93C5FD),
    workspaceBgLight = Color(0xFFF1F7FA),
    surfaceCardLight = Color(0xFFFFFFFF),
    surfaceMutedLight = Color(0xFFF6FAFC),
    borderSubtleLight = Color(0xFFD8E6EE),
    borderStrongLight = Color(0xFFBCCFDA),
    textPrimaryLight = Color(0xFF0F2430),
    textSecondaryLight = Color(0xFF3F5969),
    textMutedLight = Color(0xFF5D7685),
    brandPrimaryLight = Color(0xFF026894),
    brandPrimaryHoverLight = Color(0xFF035478),
    brandPrimarySoftLight = Color(0xFFE0F2FE),
    workspaceBgDark = Color(0xFF0C161D),
    surfaceCardDark = Color(0xFF13212B),
    surfaceMutedDark = Color(0xFF192B37),
    borderSubtleDark = Color(0xFF243B4B),
    borderStrongDark = Color(0xFF335064),
    textPrimaryDark = Color(0xFFECFEFF),
    textSecondaryDark = Color(0xFFBAE6FD),
    textMutedDark = Color(0xFF7DD3FC),
    brandPrimaryDark = Color(0xFF38BDF8),
    brandPrimaryHoverDark = Color(0xFF7DD3FC),
    brandPrimarySoftDark = Color(0xFF113044),
    onBrandPrimaryDark = Color(0xFF061E2B),
    whiteboardCanvasLight = Color(0xFFFBFEFF),
    whiteboardDotLight = Color(0xFFCBDCE6),
    whiteboardInkLight = Color(0xFF0F2430),
    whiteboardCanvasDark = Color(0xFF101D26),
    whiteboardDotDark = Color(0xFF263E4E),
    whiteboardInkDark = Color(0xFFECFEFF)
)

private val ForestSpec = PresetAccentSpec(
    railBgLight = Color(0xFF162720),
    railHoverLight = Color(0xFF1F352C),
    railActiveLight = Color(0xFF264236),
    railDividerLight = Color(0xFF2B483B),
    railBgDark = Color(0xFF0D1814),
    railHoverDark = Color(0xFF14241E),
    railActiveDark = Color(0xFF1B3028),
    railDividerDark = Color(0xFF233B31),
    railAccent = Color(0xFF34D399),
    railTextPrimary = Color(0xFFECFDF5),
    railTextMuted = Color(0xFF9ACBB6),
    workspaceBgLight = Color(0xFFF3F7F4),
    surfaceCardLight = Color(0xFFFFFFFF),
    surfaceMutedLight = Color(0xFFF7FAF8),
    borderSubtleLight = Color(0xFFDCE6DF),
    borderStrongLight = Color(0xFFC2D2C7),
    textPrimaryLight = Color(0xFF12231B),
    textSecondaryLight = Color(0xFF3F564A),
    textMutedLight = Color(0xFF5D7367),
    brandPrimaryLight = Color(0xFF157A54),
    brandPrimaryHoverLight = Color(0xFF106344),
    brandPrimarySoftLight = Color(0xFFDDF7EB),
    workspaceBgDark = Color(0xFF0E1612),
    surfaceCardDark = Color(0xFF15211C),
    surfaceMutedDark = Color(0xFF1B2B24),
    borderSubtleDark = Color(0xFF273C33),
    borderStrongDark = Color(0xFF375246),
    textPrimaryDark = Color(0xFFECFDF5),
    textSecondaryDark = Color(0xFFBBF7D0),
    textMutedDark = Color(0xFF86EFAC),
    brandPrimaryDark = Color(0xFF34D399),
    brandPrimaryHoverDark = Color(0xFF6EE7B7),
    brandPrimarySoftDark = Color(0xFF123326),
    onBrandPrimaryDark = Color(0xFF052016),
    whiteboardCanvasLight = Color(0xFFFCFEFD),
    whiteboardDotLight = Color(0xFFCFE0D5),
    whiteboardInkLight = Color(0xFF12231B),
    whiteboardCanvasDark = Color(0xFF121C18),
    whiteboardDotDark = Color(0xFF283E35),
    whiteboardInkDark = Color(0xFFECFDF5)
)

private val SunsetSpec = PresetAccentSpec(
    railBgLight = Color(0xFF2B1D1B),
    railHoverLight = Color(0xFF3B2724),
    railActiveLight = Color(0xFF47302C),
    railDividerLight = Color(0xFF4F3733),
    railBgDark = Color(0xFF1A1110),
    railHoverDark = Color(0xFF261917),
    railActiveDark = Color(0xFF33211E),
    railDividerDark = Color(0xFF3B2824),
    railAccent = Color(0xFFFB923C),
    railTextPrimary = Color(0xFFFFF7ED),
    railTextMuted = Color(0xFFD6B5A7),
    workspaceBgLight = Color(0xFFFAF5F2),
    surfaceCardLight = Color(0xFFFFFFFF),
    surfaceMutedLight = Color(0xFFFDF9F7),
    borderSubtleLight = Color(0xFFEBDED7),
    borderStrongLight = Color(0xFFD9C4B9),
    textPrimaryLight = Color(0xFF261714),
    textSecondaryLight = Color(0xFF5D4640),
    textMutedLight = Color(0xFF785E57),
    brandPrimaryLight = Color(0xFFC2410C),
    brandPrimaryHoverLight = Color(0xFF9A3412),
    brandPrimarySoftLight = Color(0xFFFFEDD5),
    workspaceBgDark = Color(0xFF171110),
    surfaceCardDark = Color(0xFF211817),
    surfaceMutedDark = Color(0xFF2A1F1D),
    borderSubtleDark = Color(0xFF3B2C29),
    borderStrongDark = Color(0xFF4E3B37),
    textPrimaryDark = Color(0xFFFFF7ED),
    textSecondaryDark = Color(0xFFFED7AA),
    textMutedDark = Color(0xFFFDBA74),
    brandPrimaryDark = Color(0xFFFB923C),
    brandPrimaryHoverDark = Color(0xFFFDBA74),
    brandPrimarySoftDark = Color(0xFF3D2212),
    onBrandPrimaryDark = Color(0xFF261105),
    whiteboardCanvasLight = Color(0xFFFFFCFA),
    whiteboardDotLight = Color(0xFFE6D5CC),
    whiteboardInkLight = Color(0xFF261714),
    whiteboardCanvasDark = Color(0xFF1D1514),
    whiteboardDotDark = Color(0xFF3E2E2B),
    whiteboardInkDark = Color(0xFFFFF7ED)
)

private val LavenderSpec = PresetAccentSpec(
    railBgLight = Color(0xFF201D33),
    railHoverLight = Color(0xFF2B2744),
    railActiveLight = Color(0xFF343054),
    railDividerLight = Color(0xFF3A355C),
    railBgDark = Color(0xFF13111F),
    railHoverDark = Color(0xFF1C192E),
    railActiveDark = Color(0xFF25213D),
    railDividerDark = Color(0xFF2E2A4A),
    railAccent = Color(0xFFA78BFA),
    railTextPrimary = Color(0xFFF5F3FF),
    railTextMuted = Color(0xFFB8B0D9),
    workspaceBgLight = Color(0xFFF5F4FA),
    surfaceCardLight = Color(0xFFFFFFFF),
    surfaceMutedLight = Color(0xFFFAF9FD),
    borderSubtleLight = Color(0xFFE3DFF0),
    borderStrongLight = Color(0xFFC9C2DF),
    textPrimaryLight = Color(0xFF1B162D),
    textSecondaryLight = Color(0xFF4E476B),
    textMutedLight = Color(0xFF696187),
    brandPrimaryLight = Color(0xFF6D28D9),
    brandPrimaryHoverLight = Color(0xFF5B21B6),
    brandPrimarySoftLight = Color(0xFFEDE9FE),
    workspaceBgDark = Color(0xFF110F1B),
    surfaceCardDark = Color(0xFF191627),
    surfaceMutedDark = Color(0xFF211E33),
    borderSubtleDark = Color(0xFF2F2A46),
    borderStrongDark = Color(0xFF423B61),
    textPrimaryDark = Color(0xFFF5F3FF),
    textSecondaryDark = Color(0xFFDDD6FE),
    textMutedDark = Color(0xFFC4B5FD),
    brandPrimaryDark = Color(0xFFA78BFA),
    brandPrimaryHoverDark = Color(0xFFC4B5FD),
    brandPrimarySoftDark = Color(0xFF291F47),
    onBrandPrimaryDark = Color(0xFF160D2E),
    whiteboardCanvasLight = Color(0xFFFDFCFF),
    whiteboardDotLight = Color(0xFFD8D2EB),
    whiteboardInkLight = Color(0xFF1B162D),
    whiteboardCanvasDark = Color(0xFF161322),
    whiteboardDotDark = Color(0xFF312B4A),
    whiteboardInkDark = Color(0xFFF5F3FF)
)

private val PaperSpec = PresetAccentSpec(
    railBgLight = Color(0xFF2D2822),
    railHoverLight = Color(0xFF3C352D),
    railActiveLight = Color(0xFF473F35),
    railDividerLight = Color(0xFF50473C),
    railBgDark = Color(0xFF191613),
    railHoverDark = Color(0xFF24201B),
    railActiveDark = Color(0xFF2F2A23),
    railDividerDark = Color(0xFF39322A),
    railAccent = Color(0xFFEAB308),
    railTextPrimary = Color(0xFFFAF6EE),
    railTextMuted = Color(0xFFC8BFB0),
    workspaceBgLight = Color(0xFFF5EFE4),
    surfaceCardLight = Color(0xFFFFFCF6),
    surfaceMutedLight = Color(0xFFFAF5EA),
    borderSubtleLight = Color(0xFFE5DCCB),
    borderStrongLight = Color(0xFFCFC2AC),
    textPrimaryLight = Color(0xFF221D17),
    textSecondaryLight = Color(0xFF574E43),
    textMutedLight = Color(0xFF71675A),
    brandPrimaryLight = Color(0xFF8C5319),
    brandPrimaryHoverLight = Color(0xFF704112),
    brandPrimarySoftLight = Color(0xFFFAECD8),
    workspaceBgDark = Color(0xFF161310),
    surfaceCardDark = Color(0xFF201C17),
    surfaceMutedDark = Color(0xFF28231D),
    borderSubtleDark = Color(0xFF39322A),
    borderStrongDark = Color(0xFF4B4237),
    textPrimaryDark = Color(0xFFFAF6EE),
    textSecondaryDark = Color(0xFFE7DEC8),
    textMutedDark = Color(0xFFC8BCA3),
    brandPrimaryDark = Color(0xFFFBBF24),
    brandPrimaryHoverDark = Color(0xFFFDE047),
    brandPrimarySoftDark = Color(0xFF382B14),
    onBrandPrimaryDark = Color(0xFF241904),
    whiteboardCanvasLight = Color(0xFFFFFDF8),
    whiteboardDotLight = Color(0xFFDED4C1),
    whiteboardInkLight = Color(0xFF221D17),
    whiteboardCanvasDark = Color(0xFF1B1814),
    whiteboardDotDark = Color(0xFF3B342B),
    whiteboardInkDark = Color(0xFFFAF6EE)
)

/**
 * Resolves the complete [BoardBuddyPalette] for any [ThemePreset] and [ThemeMode].
 * Pure-Kotlin safe for `:shared:jvmTest` contrast assertions and Settings swatch previews.
 */
fun resolveBoardBuddyPalette(
    preset: ThemePreset,
    mode: ThemeMode
): BoardBuddyPalette {
    val spec = when (preset) {
        ThemePreset.SLATE -> SlateSpec
        ThemePreset.OCEAN -> OceanSpec
        ThemePreset.FOREST -> ForestSpec
        ThemePreset.SUNSET -> SunsetSpec
        ThemePreset.LAVENDER -> LavenderSpec
        ThemePreset.PAPER -> PaperSpec
    }
    return buildPalette(spec, mode)
}

val LocalBoardBuddyColors = staticCompositionLocalOf {
    resolveBoardBuddyPalette(ThemePreset.SLATE, ThemeMode.LIGHT)
}

/**
 * Reactive theme tokens backed by [LocalBoardBuddyColors].
 */
object BoardBuddyColors {
    val IsDark: Boolean @Composable get() = LocalBoardBuddyColors.current.isDark

    val RailBg: Color @Composable get() = LocalBoardBuddyColors.current.railBg
    val RailHover: Color @Composable get() = LocalBoardBuddyColors.current.railHover
    val RailActive: Color @Composable get() = LocalBoardBuddyColors.current.railActive
    val RailAccent: Color @Composable get() = LocalBoardBuddyColors.current.railAccent
    val RailTextPrimary: Color @Composable get() = LocalBoardBuddyColors.current.railTextPrimary
    val RailTextMuted: Color @Composable get() = LocalBoardBuddyColors.current.railTextMuted
    val RailDivider: Color @Composable get() = LocalBoardBuddyColors.current.railDivider

    val WorkspaceBg: Color @Composable get() = LocalBoardBuddyColors.current.workspaceBg
    val SurfaceCard: Color @Composable get() = LocalBoardBuddyColors.current.surfaceCard
    val SurfaceMuted: Color @Composable get() = LocalBoardBuddyColors.current.surfaceMuted
    val BorderSubtle: Color @Composable get() = LocalBoardBuddyColors.current.borderSubtle
    val BorderStrong: Color @Composable get() = LocalBoardBuddyColors.current.borderStrong

    val TextPrimary: Color @Composable get() = LocalBoardBuddyColors.current.textPrimary
    val TextSecondary: Color @Composable get() = LocalBoardBuddyColors.current.textSecondary
    val TextMuted: Color @Composable get() = LocalBoardBuddyColors.current.textMuted

    val BrandPrimary: Color @Composable get() = LocalBoardBuddyColors.current.brandPrimary
    val BrandPrimaryHover: Color @Composable get() = LocalBoardBuddyColors.current.brandPrimaryHover
    val BrandPrimarySoft: Color @Composable get() = LocalBoardBuddyColors.current.brandPrimarySoft
    val OnBrandPrimary: Color @Composable get() = LocalBoardBuddyColors.current.onBrandPrimary

    val Success: Color @Composable get() = LocalBoardBuddyColors.current.success
    val SuccessSoft: Color @Composable get() = LocalBoardBuddyColors.current.successSoft
    val OnSuccess: Color @Composable get() = LocalBoardBuddyColors.current.onSuccess
    val Warning: Color @Composable get() = LocalBoardBuddyColors.current.warning
    val WarningSoft: Color @Composable get() = LocalBoardBuddyColors.current.warningSoft
    val WarningBorder: Color @Composable get() = LocalBoardBuddyColors.current.warningBorder
    val Danger: Color @Composable get() = LocalBoardBuddyColors.current.danger
    val DangerSoft: Color @Composable get() = LocalBoardBuddyColors.current.dangerSoft
    val OnDanger: Color @Composable get() = LocalBoardBuddyColors.current.onDanger
    val Scrim: Color @Composable get() = LocalBoardBuddyColors.current.scrim

    val NoteTag: Color @Composable get() = LocalBoardBuddyColors.current.noteTag
    val AttachmentTag: Color @Composable get() = LocalBoardBuddyColors.current.attachmentTag

    val WhiteboardCanvasBg: Color @Composable get() = LocalBoardBuddyColors.current.whiteboardCanvasBg
    val WhiteboardGridDot: Color @Composable get() = LocalBoardBuddyColors.current.whiteboardGridDot
    val WhiteboardDefaultInk: Color @Composable get() = LocalBoardBuddyColors.current.whiteboardDefaultInk
}

internal fun toMaterialColorScheme(palette: BoardBuddyPalette): ColorScheme {
    return if (palette.isDark) {
        darkColorScheme(
            primary = palette.brandPrimary,
            onPrimary = palette.onBrandPrimary,
            primaryContainer = palette.brandPrimarySoft,
            onPrimaryContainer = palette.brandPrimary,
            secondary = palette.textSecondary,
            onSecondary = palette.surfaceCard,
            secondaryContainer = palette.surfaceMuted,
            onSecondaryContainer = palette.textPrimary,
            background = palette.workspaceBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.workspaceBg,
            surfaceContainerLow = palette.surfaceMuted,
            surfaceContainer = palette.surfaceCard,
            surfaceContainerHigh = palette.surfaceCard,
            surfaceContainerHighest = palette.surfaceMuted,
            inverseSurface = palette.railActive,
            inverseOnSurface = palette.railTextPrimary,
            inversePrimary = palette.railAccent,
            outline = palette.borderStrong,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = palette.onDanger,
            errorContainer = palette.dangerSoft,
            onErrorContainer = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.brandPrimary,
            onPrimary = palette.onBrandPrimary,
            primaryContainer = palette.brandPrimarySoft,
            onPrimaryContainer = palette.brandPrimary,
            secondary = Color(0xFF374151),
            onSecondary = Color.White,
            secondaryContainer = palette.surfaceMuted,
            onSecondaryContainer = palette.textPrimary,
            background = palette.workspaceBg,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceMuted,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.surfaceCard,
            surfaceContainerLow = palette.surfaceMuted,
            surfaceContainer = palette.surfaceCard,
            surfaceContainerHigh = palette.surfaceCard,
            surfaceContainerHighest = palette.surfaceMuted,
            inverseSurface = palette.railActive,
            inverseOnSurface = palette.railTextPrimary,
            inversePrimary = palette.railAccent,
            outline = palette.borderStrong,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = palette.onDanger,
            errorContainer = palette.dangerSoft,
            onErrorContainer = palette.danger
        )
    }
}

internal fun boardBuddyTypography(palette: BoardBuddyPalette): Typography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = palette.textSecondary
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun BoardBuddyTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    themePreset: ThemePreset = ThemePreset.SLATE,
    content: @Composable () -> Unit
) {
    val palette = resolveBoardBuddyPalette(themePreset, themeMode)
    CompositionLocalProvider(LocalBoardBuddyColors provides palette) {
        MaterialTheme(
            colorScheme = toMaterialColorScheme(palette),
            typography = boardBuddyTypography(palette),
            content = content
        )
    }
}
