package com.boardbuddy.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boardbuddy.model.PlatformCapabilities

/**
 * Responsive layout width classes shared across Desktop and Android screens.
 */
enum class BoardBuddyWindowSize {
    COMPACT,   // < 600.dp (phone portrait)
    MEDIUM,    // 600.dp..839.dp (phone landscape / small tablet)
    EXPANDED   // >= 840.dp (tablet landscape / desktop)
}

fun resolveWindowSize(widthDp: Dp): BoardBuddyWindowSize = when {
    widthDp < 600.dp -> BoardBuddyWindowSize.COMPACT
    widthDp < 840.dp -> BoardBuddyWindowSize.MEDIUM
    else -> BoardBuddyWindowSize.EXPANDED
}

val LocalPlatformCapabilities = staticCompositionLocalOf { PlatformCapabilities() }
val LocalBoardBuddyWindowSize = staticCompositionLocalOf { BoardBuddyWindowSize.EXPANDED }
