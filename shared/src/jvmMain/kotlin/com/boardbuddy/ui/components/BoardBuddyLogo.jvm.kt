package com.boardbuddy.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image

private object BoardBuddyLogoResourceAnchor

private val cachedBoardBuddyLogoBitmap: ImageBitmap? by lazy {
    runCatching {
        val bytes = BoardBuddyLogoResourceAnchor::class.java
            .getResourceAsStream("/boardbuddy-logo.png")
            ?.use { it.readBytes() }
            ?: return@runCatching null
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}

actual fun loadBoardBuddyLogoBitmap(): ImageBitmap? = cachedBoardBuddyLogoBitmap
