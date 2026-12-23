package com.boardbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.animateInteractionOverlayAlphaAsState
import com.boardbuddy.ui.theme.animatePressScaleAsState

@Composable
internal fun BoardBuddyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val scale by animatePressScaleAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
    )
    val isPressed by resolvedInteraction.collectIsPressedAsState()
    val isHovered by resolvedInteraction.collectIsHoveredAsState()
    val isFocused by resolvedInteraction.collectIsFocusedAsState()

    val baseBg = if (colors.containerColor != Color.Unspecified) {
        colors.containerColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    val targetBg = when {
        !enabled -> baseBg
        isPressed -> Color.Black.copy(alpha = 0.14f).compositeOver(baseBg)
        isHovered -> Color.White.copy(alpha = 0.06f).compositeOver(baseBg)
        isFocused -> Color.White.copy(alpha = 0.08f).compositeOver(baseBg)
        else -> baseBg
    }
    val animatedBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "bbButtonBg"
    )

    Button(
        onClick = onClick,
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        shape = shape,
        colors = colors.copy(containerColor = animatedBg),
        elevation = null,
        border = border,
        contentPadding = contentPadding,
        interactionSource = resolvedInteraction,
        content = content
    )
}

@Composable
internal fun BoardBuddyOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val scale by animatePressScaleAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
    )
    val overlayAlpha by animateInteractionOverlayAlphaAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        hoverAlpha = 0.055f,
        pressAlpha = 0.12f,
        focusAlpha = 0.08f
    )
    val isPressed by resolvedInteraction.collectIsPressedAsState()
    val isHovered by resolvedInteraction.collectIsHoveredAsState()
    val isFocused by resolvedInteraction.collectIsFocusedAsState()

    val baseBg = if (colors.containerColor != Color.Unspecified) {
        colors.containerColor
    } else {
        Color.Transparent
    }
    val tintColor = if (colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        BoardBuddyColors.TextPrimary
    }
    val blendedBg = if (overlayAlpha > 0.001f) {
        tintColor.copy(alpha = overlayAlpha).compositeOver(baseBg)
    } else {
        baseBg
    }

    val resolvedBorder = if (border != null) {
        border
    } else {
        val baseBorderColor = BoardBuddyColors.BorderSubtle
        val highlightBorderColor = BoardBuddyColors.BorderStrong
        val targetBorderColor = when {
            !enabled -> baseBorderColor.copy(alpha = 0.5f)
            isPressed || isHovered || isFocused -> highlightBorderColor
            else -> baseBorderColor
        }
        val animatedBorderColor by animateColorAsState(
            targetValue = targetBorderColor,
            animationSpec = BoardBuddyMotion.fastColorSpec(),
            label = "bbOutlinedButtonBorder"
        )
        BorderStroke(1.dp, animatedBorderColor)
    }

    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        shape = shape,
        colors = colors.copy(containerColor = blendedBg),
        border = resolvedBorder,
        contentPadding = contentPadding,
        interactionSource = resolvedInteraction,
        content = content
    )
}

@Composable
internal fun BoardBuddyTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val scale by animatePressScaleAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
    )
    val overlayAlpha by animateInteractionOverlayAlphaAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        hoverAlpha = 0.06f,
        pressAlpha = 0.13f,
        focusAlpha = 0.09f
    )
    val baseBg = if (colors.containerColor != Color.Unspecified) {
        colors.containerColor
    } else {
        Color.Transparent
    }
    val tintColor = if (colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    val blendedBg = if (overlayAlpha > 0.001f) {
        tintColor.copy(alpha = overlayAlpha).compositeOver(baseBg)
    } else {
        baseBg
    }

    TextButton(
        onClick = onClick,
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        shape = shape,
        colors = colors.copy(containerColor = blendedBg),
        border = border,
        contentPadding = contentPadding,
        interactionSource = resolvedInteraction,
        content = content
    )
}

@Composable
internal fun BoardBuddyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val scale by animatePressScaleAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        pressedScale = BoardBuddyMotion.ICON_PRESSED_SCALE
    )
    val overlayAlpha by animateInteractionOverlayAlphaAsState(
        interactionSource = resolvedInteraction,
        enabled = enabled,
        hoverAlpha = 0.07f,
        pressAlpha = 0.14f,
        focusAlpha = 0.09f
    )
    val baseBg = if (colors.containerColor != Color.Unspecified) {
        colors.containerColor
    } else {
        Color.Transparent
    }
    val tintColor = if (colors.contentColor != Color.Unspecified) {
        colors.contentColor
    } else {
        LocalContentColor.current
    }
    val blendedBg = if (overlayAlpha > 0.001f) {
        tintColor.copy(alpha = overlayAlpha).compositeOver(baseBg)
    } else {
        baseBg
    }

    IconButton(
        onClick = onClick,
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        colors = colors.copy(containerColor = blendedBg),
        interactionSource = resolvedInteraction,
        content = content
    )
}
