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

        // Layer 0 scrim & panel
        AnimatedVisibility(
            visible = layer0 != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BoardBuddyColors.Scrim.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (layer1 == null) onDismissTop()
                        }
                    )
            )
        }

        AnimatedVisibility(
            visible = layer0 != null,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(220)) { it },
            exit = slideOutHorizontally(tween(180)) { it }
        ) {
            if (layer0 != null) {
                val panelModifier = when (windowSize) {
                    BoardBuddyWindowSize.COMPACT -> Modifier.fillMaxSize()
                    BoardBuddyWindowSize.MEDIUM -> Modifier
                        .fillMaxHeight()
                        .width(minOf(680.dp, workspaceWidth * 0.88f))
                    BoardBuddyWindowSize.EXPANDED -> Modifier
                        .fillMaxHeight()
                        .width(minOf(680.dp, workspaceWidth * 0.78f))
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
                    shadowElevation = if (windowSize == BoardBuddyWindowSize.COMPACT) 0.dp else 16.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    ) {
                        key(layer0) {
                            panelContent(layer0, 0)
                        }
                    }
                }
            }
        }

        // Layer 1 scrim & stacked panel
        AnimatedVisibility(
            visible = layer1 != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BoardBuddyColors.Scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissTop
                    )
            )
        }

        AnimatedVisibility(
            visible = layer1 != null,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(220)) { it },
            exit = slideOutHorizontally(tween(180)) { it }
        ) {
            if (layer1 != null) {
                val panelModifier = when (windowSize) {
                    BoardBuddyWindowSize.COMPACT -> Modifier.fillMaxSize()
                    BoardBuddyWindowSize.MEDIUM -> Modifier
                        .fillMaxHeight()
                        .width(minOf(540.dp, workspaceWidth * 0.82f))
                    BoardBuddyWindowSize.EXPANDED -> Modifier
                        .fillMaxHeight()
                        .width(minOf(540.dp, workspaceWidth * 0.66f))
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
                    shadowElevation = if (windowSize == BoardBuddyWindowSize.COMPACT) 0.dp else 24.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    ) {
                        key(layer1) {
                            panelContent(layer1, 1)
                        }
                    }
                }
            }
        }
    }
}
