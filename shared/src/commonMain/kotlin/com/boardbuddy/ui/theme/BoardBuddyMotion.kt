package com.boardbuddy.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch

/**
 * Shared tight-and-fluid motion tokens and tactile click-feedback factories
 * for both Windows Desktop and Android targets.
 */
object BoardBuddyMotion {
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val DURATION_FAST = 140
    const val DURATION_SCREEN = 170
    const val DURATION_DIALOG_ENTER = 190
    const val DURATION_DIALOG_EXIT = 120
    const val DURATION_PANEL_ENTER = 250
    const val DURATION_PANEL_EXIT = 190

    const val BUTTON_PRESSED_SCALE = 0.97f
    const val ICON_PRESSED_SCALE = 0.94f
    const val CARD_PRESSED_SCALE = 0.99f
    const val DEFAULT_CLICKABLE_PRESSED_SCALE = 0.985f

    fun <T> panelSlideEnterSpec(): TweenSpec<T> =
        tween(durationMillis = DURATION_PANEL_ENTER, easing = EmphasizedDecelerate)

    fun <T> panelSlideExitSpec(): TweenSpec<T> =
        tween(durationMillis = DURATION_PANEL_EXIT, easing = EmphasizedAccelerate)

    fun <T> fastColorSpec(): TweenSpec<T> =
        tween(durationMillis = DURATION_FAST, easing = StandardEasing)

    fun pressScaleSpec(isPressed: Boolean): SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = if (isPressed) 900f else 650f
    )

    fun itemPlacementSpec(): SpringSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f
    )

    fun itemFadeInSpec(): FiniteAnimationSpec<Float> =
        tween(durationMillis = 160, easing = StandardEasing)

    fun itemFadeOutSpec(): FiniteAnimationSpec<Float> =
        tween(durationMillis = 120, easing = StandardEasing)

    fun tactileIndication(
        isDark: Boolean,
        pressedScale: Float = DEFAULT_CLICKABLE_PRESSED_SCALE
    ): IndicationNodeFactory = if (isDark) {
        BoardBuddyTactileIndication(
            pressedScale = pressedScale,
            tintColor = Color.White,
            hoverAlpha = 0.06f,
            pressAlpha = 0.12f,
            focusAlpha = 0.09f
        )
    } else {
        BoardBuddyTactileIndication(
            pressedScale = pressedScale,
            tintColor = Color(0xFF0F172A),
            hoverAlpha = 0.045f,
            pressAlpha = 0.095f,
            focusAlpha = 0.07f
        )
    }

    /**
     * Tint-only indication for elements that manage their own outer `graphicsLayer`
     * press scale (to prevent double scaling) or should stay stationary (e.g. grid slots).
     */
    fun tintOnlyIndication(isDark: Boolean): IndicationNodeFactory =
        tactileIndication(isDark = isDark, pressedScale = 1f)

    /**
     * Tint-only indication calibrated for dark navigation rails and top app bars.
     */
    fun railTintOnlyIndication(): IndicationNodeFactory = BoardBuddyTactileIndication(
        pressedScale = 1f,
        tintColor = Color.White,
        hoverAlpha = 0.05f,
        pressAlpha = 0.11f,
        focusAlpha = 0.08f
    )
}

internal class BoardBuddyTactileIndication(
    val pressedScale: Float,
    val tintColor: Color,
    val hoverAlpha: Float,
    val pressAlpha: Float,
    val focusAlpha: Float
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        BoardBuddyTactileNode(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            tintColor = tintColor,
            hoverAlpha = hoverAlpha,
            pressAlpha = pressAlpha,
            focusAlpha = focusAlpha
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BoardBuddyTactileIndication) return false
        return pressedScale == other.pressedScale &&
            tintColor == other.tintColor &&
            hoverAlpha == other.hoverAlpha &&
            pressAlpha == other.pressAlpha &&
            focusAlpha == other.focusAlpha
    }

    override fun hashCode(): Int {
        var result = pressedScale.hashCode()
        result = 31 * result + tintColor.hashCode()
        result = 31 * result + hoverAlpha.hashCode()
        result = 31 * result + pressAlpha.hashCode()
        result = 31 * result + focusAlpha.hashCode()
        return result
    }
}

private class BoardBuddyTactileNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
    private val tintColor: Color,
    private val hoverAlpha: Float,
    private val pressAlpha: Float,
    private val focusAlpha: Float
) : Modifier.Node(), DrawModifierNode {

    private val scaleAnim = Animatable(1f)
    private val overlayAlphaAnim = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            var hoverCount = 0
            var focusCount = 0

            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> pressCount = (pressCount - 1).coerceAtLeast(0)
                    is HoverInteraction.Enter -> hoverCount++
                    is HoverInteraction.Exit -> hoverCount = (hoverCount - 1).coerceAtLeast(0)
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount = (focusCount - 1).coerceAtLeast(0)
                }

                val isPressed = pressCount > 0
                val isHovered = hoverCount > 0
                val isFocused = focusCount > 0

                val targetAlpha = when {
                    isPressed -> pressAlpha
                    isHovered -> hoverAlpha
                    isFocused -> focusAlpha
                    else -> 0f
                }

                launch {
                    overlayAlphaAnim.animateTo(
                        targetValue = targetAlpha,
                        animationSpec = tween(
                            durationMillis = if (isPressed) 90 else 150,
                            easing = BoardBuddyMotion.StandardEasing
                        )
                    ) {
                        invalidateDraw()
                    }
                    invalidateDraw()
                }

                if (pressedScale != 1f) {
                    val targetScale = if (isPressed) pressedScale else 1f
                    launch {
                        scaleAnim.animateTo(
                            targetValue = targetScale,
                            animationSpec = BoardBuddyMotion.pressScaleSpec(isPressed)
                        ) {
                            invalidateDraw()
                        }
                        invalidateDraw()
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val currentScale = scaleAnim.value
        val currentAlpha = overlayAlphaAnim.value

        if (currentScale != 1f) {
            scale(scaleX = currentScale, scaleY = currentScale, pivot = center) {
                this@draw.drawContent()
                if (currentAlpha > 0.001f) {
                    drawRect(color = tintColor.copy(alpha = currentAlpha))
                }
            }
        } else {
            drawContent()
            if (currentAlpha > 0.001f) {
                drawRect(color = tintColor.copy(alpha = currentAlpha))
            }
        }
    }
}

@Composable
internal fun animatePressScaleAsState(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = BoardBuddyMotion.BUTTON_PRESSED_SCALE
): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = BoardBuddyMotion.pressScaleSpec(isPressed && enabled),
        label = "boardBuddyPressScale"
    )
}

@Composable
internal fun animateInteractionOverlayAlphaAsState(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    hoverAlpha: Float = 0.06f,
    pressAlpha: Float = 0.13f,
    focusAlpha: Float = 0.09f
): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val targetAlpha = when {
        !enabled -> 0f
        isPressed -> pressAlpha
        isHovered -> hoverAlpha
        isFocused -> focusAlpha
        else -> 0f
    }
    return animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(
            durationMillis = if (isPressed && enabled) 90 else BoardBuddyMotion.DURATION_FAST,
            easing = BoardBuddyMotion.StandardEasing
        ),
        label = "boardBuddyOverlayAlpha"
    )
}

@Composable
internal fun Modifier.boardBuddyCardPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = BoardBuddyMotion.CARD_PRESSED_SCALE
): Modifier {
    val scale by animatePressScaleAsState(
        interactionSource = interactionSource,
        pressedScale = pressedScale
    )
    return this
        .pointerHoverIcon(PointerIcon.Hand)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}
