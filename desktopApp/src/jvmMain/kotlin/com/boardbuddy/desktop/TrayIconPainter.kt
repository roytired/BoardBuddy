package com.boardbuddy.desktop

import androidx.compose.ui.graphics.painter.Painter
import com.boardbuddy.ui.components.createBoardBuddyLogoPainter

/**
 * Shared desktop icon painter backed by the official Concept 5 BoardBuddy emblem.
 */
val BoardBuddyAppIconPainter: Painter by lazy {
    createBoardBuddyLogoPainter()
}

/**
 * Tray icon painter kept aligned with the official BoardBuddy emblem.
 */
val BoardBuddyTrayIconPainter: Painter
    get() = BoardBuddyAppIconPainter
