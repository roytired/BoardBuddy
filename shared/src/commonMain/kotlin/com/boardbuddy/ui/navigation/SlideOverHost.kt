package com.boardbuddy.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.resolveWindowSize

/**
 * Renders the main workspace along with up to two stacked Blackboard Ultra slide-over panels.
 * Adapts smoothly from full-screen mobile sheets on compact phones to stacked right-hand
 * panels on tablets and Desktop.
 */
@Composable
fun <T> SlideOverHost(
    stack: SlideOverStack<T>,
    onDismissTop: () -> Unit,
    modifier: Modifier = Modifier,
    mainContent: @Composable () -> Unit,
    panelContent: @Composable (layer: T, depthIndex: Int) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val workspaceWidth = maxWidth
        val windowSize = resolveWindowSize(workspaceWidth)
        mainContent()

        val layer0 = stack.layers.getOrNull(0)
        val layer1 = stack.layers.getOrNull(1)

        SlideOverLayer(
            layer = layer0,
            depthIndex = 0,
            windowSize = windowSize,
            workspaceWidth = workspaceWidth,
            scrimAlpha = 0.36f,
            allowScrimDismiss = layer1 == null,
            maxWidthDp = 680.dp,
            mediumFraction = 0.88f,
            expandedFraction = 0.78f,
            elevation = 16.dp,
            onDismissTop = onDismissTop,
            panelContent = panelContent
        )

        SlideOverLayer(
            layer = layer1,
            depthIndex = 1,
            windowSize = windowSize,
            workspaceWidth = workspaceWidth,
            scrimAlpha = 0.28f,
            allowScrimDismiss = true,
            maxWidthDp = 540.dp,
            mediumFraction = 0.82f,
            expandedFraction = 0.66f,
            elevation = 24.dp,
            onDismissTop = onDismissTop,
            panelContent = panelContent
        )
    }
}

@Composable
private fun <T> BoxScope.SlideOverLayer(
    layer: T?,
    depthIndex: Int,
    windowSize: BoardBuddyWindowSize,
    workspaceWidth: Dp,
    scrimAlpha: Float,
    allowScrimDismiss: Boolean,
    maxWidthDp: Dp,
    mediumFraction: Float,
    expandedFraction: Float,
    elevation: Dp,
    onDismissTop: () -> Unit,
    panelContent: @Composable (layer: T, depthIndex: Int) -> Unit
) {
    AnimatedVisibility(
        visible = layer != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BoardBuddyColors.Scrim.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (allowScrimDismiss) onDismissTop()
                    }
                )
        )
    }

    AnimatedVisibility(
        visible = layer != null,
        modifier = Modifier.align(Alignment.CenterEnd),
        enter = slideInHorizontally(tween(220)) { it },
        exit = slideOutHorizontally(tween(180)) { it }
    ) {
        if (layer != null) {
            val panelModifier = when (windowSize) {
                BoardBuddyWindowSize.COMPACT -> Modifier.fillMaxSize()
                BoardBuddyWindowSize.MEDIUM -> Modifier
                    .fillMaxHeight()
                    .width(minOf(maxWidthDp, workspaceWidth * mediumFraction))
                BoardBuddyWindowSize.EXPANDED -> Modifier
                    .fillMaxHeight()
                    .width(minOf(maxWidthDp, workspaceWidth * expandedFraction))
            }
            val panelShape = if (windowSize == BoardBuddyWindowSize.COMPACT) {
                RoundedCornerShape(0.dp)
            } else {
                RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
            }

            Surface(
                modifier = panelModifier,
                shape = panelShape,
                color = BoardBuddyColors.SurfaceCard,
                shadowElevation = if (windowSize == BoardBuddyWindowSize.COMPACT) 0.dp else elevation
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                ) {
                    key(layer) {
                        panelContent(layer, depthIndex)
                    }
                }
            }
        }
    }
}
