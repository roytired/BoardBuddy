package com.boardbuddy.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

/**
 * Loads the official Concept 5 BoardBuddy logo bitmap from platform resources, if available.
 */
expect fun loadBoardBuddyLogoBitmap(): ImageBitmap?

/**
 * Creates a high-quality [Painter] for the official BoardBuddy logo, falling back to a
 * minimalist vector emblem if platform bitmap resources are unavailable.
 */
fun createBoardBuddyLogoPainter(): Painter {
    val bitmap = loadBoardBuddyLogoBitmap()
    return if (bitmap != null) {
        BitmapPainter(image = bitmap, filterQuality = FilterQuality.High)
    } else {
        BoardBuddyLogoFallbackPainter
    }
}

/**
 * Displays the official BoardBuddy emblem.
 */
@Composable
fun BoardBuddyLogo(
    modifier: Modifier = Modifier,
    contentDescription: String? = "BoardBuddy logo"
) {
    val painter = remember { createBoardBuddyLogoPainter() }
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

private object BoardBuddyLogoFallbackPainter : Painter() {
    override val intrinsicSize: Size = Size(64f, 64f)

    override fun DrawScope.onDraw() {
        val minDim = size.minDimension
        val corner = minDim * 0.22f
        drawRoundRect(
            color = Color(0xFF16223D),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(corner, corner)
        )
        val inset = minDim * 0.08f
        drawRoundRect(
            color = Color(0xFF334366),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2f, size.height - inset * 2f),
            cornerRadius = CornerRadius(corner * 0.72f, corner * 0.72f),
            style = Stroke(width = (minDim * 0.03f).coerceAtLeast(1f))
        )
        // Cobalt mortarboard accent (top-left)
        drawRoundRect(
            color = Color(0xFF4F8CFF),
            topLeft = Offset(size.width * 0.19f, size.height * 0.24f),
            size = Size(size.width * 0.28f, size.height * 0.14f),
            cornerRadius = CornerRadius(minDim * 0.04f, minDim * 0.04f)
        )
        // Amber bookmark tassel accent
        drawRoundRect(
            color = Color(0xFFF59E0B),
            topLeft = Offset(size.width * 0.21f, size.height * 0.39f),
            size = Size(size.width * 0.08f, size.height * 0.22f),
            cornerRadius = CornerRadius(minDim * 0.03f, minDim * 0.03f)
        )
        // Minimal white monogram bars
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.36f, size.height * 0.42f),
            size = Size(size.width * 0.20f, size.height * 0.32f),
            cornerRadius = CornerRadius(minDim * 0.08f, minDim * 0.08f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.59f, size.height * 0.36f),
            size = Size(size.width * 0.21f, size.height * 0.38f),
            cornerRadius = CornerRadius(minDim * 0.08f, minDim * 0.08f)
        )
    }
}
