package com.boardbuddy.desktop

import androidx.compose.ui.graphics.painter.Painter
import com.boardbuddy.ui.components.createBoardBuddyLogoPainter

/**
 * High-resolution pure-vector window/taskbar icon painter for the official Concept 5 emblem.
 */
val BoardBuddyAppIconPainter: Painter by lazy {
    createBoardBuddyLogoPainter(intrinsicPx = 256f)
}

/**
 * Pure-vector tray icon painter sized for crisp Windows system-tray rendering.
 */
val BoardBuddyTrayIconPainter: Painter by lazy {
    createBoardBuddyLogoPainter(intrinsicPx = 64f)
}
