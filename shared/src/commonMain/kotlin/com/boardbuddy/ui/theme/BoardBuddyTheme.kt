package com.boardbuddy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Blackboard Ultra-inspired color tokens: dark charcoal navigation rail paired with a
 * crisp, high-contrast light workspace canvas.
 */
object BoardBuddyColors {
    val RailBg = Color(0xFF1F2124)
    val RailHover = Color(0xFF2A2D32)
    val RailActive = Color(0xFF31353C)
    val RailAccent = Color(0xFF4F8CFF)
    val RailTextPrimary = Color(0xFFF3F4F6)
    val RailTextMuted = Color(0xFF9CA3AF)
    val RailDivider = Color(0xFF32363E)

    val WorkspaceBg = Color(0xFFF4F5F7)
    val SurfaceCard = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF9FAFB)
    val BorderSubtle = Color(0xFFE2E5EA)
    val BorderStrong = Color(0xFFCBD2DC)

    val TextPrimary = Color(0xFF111827)
    val TextSecondary = Color(0xFF4B5563)
    val TextMuted = Color(0xFF6B7280)

    val BrandPrimary = Color(0xFF1F5FD6)
    val BrandPrimaryHover = Color(0xFF194EB5)
    val BrandPrimarySoft = Color(0xFFEBF2FF)

    val Success = Color(0xFF166534)
    val SuccessSoft = Color(0xFFDCFCE7)
    val Danger = Color(0xFFC62828)
    val DangerSoft = Color(0xFFFEE2E2)
    val Scrim = Color(0xFF0F172A)
}

private val LightColorScheme = lightColorScheme(
    primary = BoardBuddyColors.BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = BoardBuddyColors.BrandPrimarySoft,
    onPrimaryContainer = BoardBuddyColors.BrandPrimary,
    secondary = Color(0xFF374151),
    onSecondary = Color.White,
    background = BoardBuddyColors.WorkspaceBg,
    onBackground = BoardBuddyColors.TextPrimary,
    surface = BoardBuddyColors.SurfaceCard,
    onSurface = BoardBuddyColors.TextPrimary,
    surfaceVariant = BoardBuddyColors.SurfaceMuted,
    onSurfaceVariant = BoardBuddyColors.TextSecondary,
    outline = BoardBuddyColors.BorderSubtle,
    outlineVariant = BoardBuddyColors.BorderStrong,
    error = BoardBuddyColors.Danger,
    onError = Color.White,
    errorContainer = BoardBuddyColors.DangerSoft,
    onErrorContainer = BoardBuddyColors.Danger
)

private val BoardBuddyTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        color = BoardBuddyColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = BoardBuddyColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = BoardBuddyColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        color = BoardBuddyColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = BoardBuddyColors.TextSecondary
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
fun BoardBuddyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = BoardBuddyTypography,
        content = content
    )
}
