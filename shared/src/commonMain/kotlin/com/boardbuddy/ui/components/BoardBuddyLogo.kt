package com.boardbuddy.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import kotlin.math.max

/**
 * Creates a crisp, resolution-independent vector [Painter] for the official Concept 5
 * BoardBuddy emblem.
 */
fun createBoardBuddyLogoPainter(intrinsicPx: Float = 256f): Painter =
    BoardBuddyLogoPainter(intrinsicPx)

/**
 * Displays the official Concept 5 BoardBuddy emblem as sharp vector graphics at any DPI/size.
 */
@Composable
fun BoardBuddyLogo(
    modifier: Modifier = Modifier,
    contentDescription: String? = "BoardBuddy logo"
) {
    val painter = remember { BoardBuddyLogoPainter(64f) }
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

/**
 * Pure-vector Compose [Painter] rendering the Concept 5 Academic Board & Monogram Emblem
 * directly in [DrawScope] from a 1024x1024 design space.
 */
class BoardBuddyLogoPainter(
    private val intrinsicPx: Float = 64f
) : Painter() {

    override val intrinsicSize: Size = Size(intrinsicPx, intrinsicPx)

    override fun DrawScope.onDraw() {
        val dim = size.minDimension
        if (dim <= 0f) return

        val s = dim / 1024f
        val offsetX = (size.width - dim) / 2f
        val offsetY = (size.height - dim) / 2f

        translate(left = offsetX, top = offsetY) {
            // Outer navy squircle
            drawRoundRect(
                color = NavyBg,
                topLeft = Offset.Zero,
                size = Size(dim, dim),
                cornerRadius = CornerRadius(214f * s, 214f * s)
            )

            // Inner board frame (clamped stroke width stays solid and crisp even at 36px)
            val borderStroke = max(1.15f, 14f * s)
            drawRoundRect(
                color = BoardFrame,
                topLeft = Offset(36f * s, 36f * s),
                size = Size(952f * s, 952f * s),
                cornerRadius = CornerRadius(182f * s, 182f * s),
                style = Stroke(width = borderStroke)
            )

            // Second 'b'
            drawRect(
                color = Color.White,
                topLeft = Offset(543f * s, 354f * s),
                size = Size(81f * s, 440f * s)
            )
            drawOval(
                color = Color.White,
                topLeft = Offset(543f * s, 460f * s),
                size = Size(304f * s, 334f * s)
            )
            drawOval(
                color = NavyBg,
                topLeft = Offset(625f * s, 541f * s),
                size = Size(140f * s, 172f * s)
            )

            // Interlocking curved separation gap
            drawOval(
                color = NavyBg,
                topLeft = Offset(296f * s, 444f * s),
                size = Size(330f * s, 366f * s)
            )

            // First 'b'
            drawRect(
                color = Color.White,
                topLeft = Offset(310f * s, 400f * s),
                size = Size(80f * s, 394f * s)
            )
            drawOval(
                color = Color.White,
                topLeft = Offset(310f * s, 460f * s),
                size = Size(302f * s, 334f * s)
            )
            drawOval(
                color = NavyBg,
                topLeft = Offset(391f * s, 541f * s),
                size = Size(140f * s, 172f * s)
            )

            // Cap-to-stem navy separation cutout
            drawPath(
                path = polygonPath(s, CAP_TO_STEM_GAP),
                color = NavyBg
            )

            // Mortarboard lower crown
            drawPath(
                path = polygonPath(s, MORTARBOARD_CROWN),
                color = CobaltCap
            )

            // Diamond-to-crown navy separation cutout
            drawPath(
                path = polygonPath(s, DIAMOND_TO_CROWN_GAP),
                color = NavyBg
            )

            // Mortarboard top diamond
            drawPath(
                path = polygonPath(s, MORTARBOARD_DIAMOND),
                color = CobaltCap
            )

            // Amber tassel cord
            val cordPath = Path().apply {
                moveTo(316f * s, 294f * s)
                lineTo(215f * s, 346f * s)
                lineTo(215f * s, 476f * s)
            }
            drawPath(
                path = cordPath,
                color = AmberTassel,
                style = Stroke(
                    width = max(1.4f, 14f * s),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Amber bookmark ribbon
            drawPath(
                path = polygonPath(s, TASSEL_RIBBON),
                color = AmberTassel
            )
        }
    }

    private fun polygonPath(scale: Float, points: FloatArray): Path = Path().apply {
        moveTo(points[0] * scale, points[1] * scale)
        var i = 2
        while (i < points.size) {
            lineTo(points[i] * scale, points[i + 1] * scale)
            i += 2
        }
        close()
    }

    private companion object {
        val NavyBg = Color(0xFF16213E)
        val BoardFrame = Color(0xFF35445E)
        val CobaltCap = Color(0xFF508DFC)
        val AmberTassel = Color(0xFFF59E0B)

        val CAP_TO_STEM_GAP = floatArrayOf(
            230f, 424f,
            342f, 462f,
            448f, 404f,
            438f, 340f,
            225f, 360f
        )

        val MORTARBOARD_CROWN = floatArrayOf(
            234f, 352f,
            334f, 390f,
            426f, 336f,
            436f, 392f,
            342f, 444f,
            242f, 410f
        )

        val DIAMOND_TO_CROWN_GAP = floatArrayOf(
            134f, 326f,
            332f, 370f,
            502f, 258f,
            506f, 276f,
            334f, 388f,
            130f, 344f
        )

        val MORTARBOARD_DIAMOND = floatArrayOf(
            304f, 225f,
            494f, 263f,
            332f, 372f,
            142f, 330f
        )

        val TASSEL_RIBBON = floatArrayOf(
            204f, 474f,
            226f, 474f,
            231f, 492f,
            231f, 598f,
            215f, 580f,
            199f, 598f,
            199f, 492f
        )
    }
}
