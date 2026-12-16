package com.boardbuddy.desktop

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter

/**
 * Self-contained programmatic tray icon painter avoiding external ICO/JNI dependencies.
 */
object BoardBuddyTrayIconPainter : Painter() {
    override val intrinsicSize: Size = Size(64f, 64f)

    override fun DrawScope.onDraw() {
        val corner = size.minDimension * 0.22f
        drawRoundRect(
            color = Color(0xFF1F5FD6),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(corner, corner)
        )
        // Minimalist planner bars inside badge
        val barLeft = size.width * 0.24f
        val barWidth = size.width * 0.52f
        val barHeight = size.height * 0.11f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(barLeft, size.height * 0.26f),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.88f),
            topLeft = Offset(barLeft, size.height * 0.46f),
            size = Size(barWidth * 0.82f, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.72f),
            topLeft = Offset(barLeft, size.height * 0.66f),
            size = Size(barWidth * 0.62f, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )
    }
}
