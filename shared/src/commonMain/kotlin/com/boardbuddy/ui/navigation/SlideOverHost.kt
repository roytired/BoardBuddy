package com.boardbuddy.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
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
            isCoveredByUpperLayer = layer1 != null && windowSize != BoardBuddyWindowSize.COMPACT,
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
            isCoveredByUpperLayer = false,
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
    isCoveredByUpperLayer: Boolean,
    maxWidthDp: Dp,
    mediumFraction: Float,
    expandedFraction: Float,
    elevation: Dp,
    onDismissTop: () -> Unit,
    panelContent: @Composable (layer: T, depthIndex: Int) -> Unit
) {
    var displayedLayer by remember { mutableStateOf(layer) }
    if (layer != null) {
        displayedLayer = layer
    }

    val visibleState = remember { MutableTransitionState(layer != null) }
    visibleState.targetState = layer != null

    LaunchedEffect(visibleState.isIdle, visibleState.currentState) {
        if (visibleState.isIdle && !visibleState.currentState) {
            displayedLayer = null
        }
    }

    val depthScale by animateFloatAsState(
        targetValue = if (isCoveredByUpperLayer) 0.985f else 1f,
        animationSpec = BoardBuddyMotion.panelSlideEnterSpec(),
        label = "slideOverDepthScale"
    )
    val depthShiftX by animateDpAsState(
        targetValue = if (isCoveredByUpperLayer) (-14).dp else 0.dp,
        animationSpec = BoardBuddyMotion.panelSlideEnterSpec(),
        label = "slideOverDepthShift"
    )

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(220, easing = BoardBuddyMotion.EmphasizedDecelerate)),
        exit = fadeOut(tween(180, easing = BoardBuddyMotion.EmphasizedAccelerate))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BoardBuddyColors.Scrim.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (allowScrimDismiss && layer != null) onDismissTop()
                    }
                )
        )
    }

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = Modifier.align(Alignment.CenterEnd),
        enter = slideInHorizontally(BoardBuddyMotion.panelSlideEnterSpec()) { it } +
            fadeIn(tween(140, easing = BoardBuddyMotion.EmphasizedDecelerate)),
        exit = slideOutHorizontally(BoardBuddyMotion.panelSlideExitSpec()) { it } +
            fadeOut(tween(140, easing = BoardBuddyMotion.EmphasizedAccelerate))
    ) {
        displayedLayer?.let { activeLayer ->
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
                modifier = panelModifier.graphicsLayer {
                    scaleX = depthScale
                    scaleY = depthScale
                    translationX = depthShiftX.toPx()
                },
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
                    key(activeLayer) {
                        panelContent(activeLayer, depthIndex)
                    }
                }
            }
        }
    }
}
