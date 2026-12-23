package com.boardbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.animatePressScaleAsState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure-vector animated Sun/Moon dark-mode toggle button with hover tooltip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeModeToggleButton(
    themeMode: ThemeMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = themeMode == ThemeMode.DARK
    val tooltipText = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode"

    val darkProgress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "themeModeMorph"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isDark) Color(0xFFC7D2FE) else Color(0xFFFBBF24),
        animationSpec = tween(durationMillis = 320),
        label = "themeModeTint"
    )

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                containerColor = BoardBuddyColors.RailActive,
                contentColor = BoardBuddyColors.RailTextPrimary
            ) {
                Text(text = tooltipText, fontSize = 12.sp, color = BoardBuddyColors.RailTextPrimary)
            }
        },
        state = rememberTooltipState(),
        modifier = modifier
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val isHovered by interactionSource.collectIsHoveredAsState()
        val pressScale by animatePressScaleAsState(
            interactionSource = interactionSource,
            pressedScale = BoardBuddyMotion.ICON_PRESSED_SCALE
        )
        val borderColor by animateColorAsState(
            targetValue = if (isHovered) {
                BoardBuddyColors.RailAccent.copy(alpha = 0.6f)
            } else {
                BoardBuddyColors.RailDivider
            },
            animationSpec = BoardBuddyMotion.fastColorSpec(),
            label = "themeModeBorder"
        )
        Surface(
            modifier = Modifier
                .size(38.dp)
                .pointerHoverIcon(PointerIcon.Hand)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(RoundedCornerShape(8.dp))
                .semantics { contentDescription = tooltipText }
                .clickable(
                    interactionSource = interactionSource,
                    indication = BoardBuddyMotion.railTintOnlyIndication(),
                    role = Role.Button,
                    onClick = onToggle
                ),
            color = BoardBuddyColors.RailHover,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(7.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    val dim = size.minDimension
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // Core sun/moon disc
                    val discRadius = dim * (0.24f + 0.11f * darkProgress)
                    drawCircle(
                        color = iconTint,
                        radius = discRadius,
                        center = Offset(cx, cy)
                    )

                    // Crescent cutout sliding in smoothly during Dark mode
                    if (darkProgress > 0.02f) {
                        val cutoutShift = (1f - darkProgress) * dim * 0.42f
                        val cutoutCenter = Offset(
                            x = cx + dim * 0.16f + cutoutShift,
                            y = cy - dim * 0.13f - cutoutShift * 0.65f
                        )
                        drawCircle(
                            color = Color.Black,
                            radius = discRadius * (0.68f + 0.18f * darkProgress),
                            center = cutoutCenter,
                            blendMode = BlendMode.Clear
                        )
                    }

                    // 8 radial sun rays shrinking/fading out as Moon forms
                    val rayVisibility = (1f - darkProgress * 1.25f).coerceIn(0f, 1f)
                    if (rayVisibility > 0.01f) {
                        val rayStroke = max(1.3f, dim * 0.085f)
                        val innerRadius = dim * 0.33f
                        val outerRadius = dim * (0.33f + 0.11f * rayVisibility)
                        val angleOffset = darkProgress * (PI / 4.0)
                        for (i in 0 until 8) {
                            val angle = angleOffset + (i * PI / 4.0)
                            val cosA = cos(angle).toFloat()
                            val sinA = sin(angle).toFloat()
                            drawLine(
                                color = iconTint.copy(alpha = rayVisibility),
                                start = Offset(cx + cosA * innerRadius, cy + sinA * innerRadius),
                                end = Offset(cx + cosA * outerRadius, cy + sinA * outerRadius),
                                strokeWidth = rayStroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // 2 delicate 4-point star sparkles appearing in Dark mode
                    val sparkleAlpha = ((darkProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    if (sparkleAlpha > 0.01f) {
                        val starColor = iconTint.copy(alpha = sparkleAlpha)
                        drawFourPointStar(
                            center = Offset(cx + dim * 0.28f, cy - dim * 0.28f),
                            radius = dim * 0.11f * sparkleAlpha,
                            color = starColor
                        )
                        drawFourPointStar(
                            center = Offset(cx + dim * 0.36f, cy + dim * 0.02f),
                            radius = dim * 0.065f * sparkleAlpha,
                            color = starColor
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    if (radius <= 0.2f) return
    val inner = radius * 0.32f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}
