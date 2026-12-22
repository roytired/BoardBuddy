package com.boardbuddy.platform

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Metadata probed from a source file before copying into local BoardBuddy storage.
 */
data class SourceFileProbe(
    val name: String,
    val sizeBytes: Long,
    val extension: String
)

/**
 * Outcome of single-pass capped staging and SHA-256 hashing into local BoardBuddy storage.
 */
sealed interface StagedAttachmentResult {
    data class Staged(val sizeBytes: Long, val sha256: String) : StagedAttachmentResult
    data class TooLarge(val observedBytes: Long) : StagedAttachmentResult
    data class Failure(val reason: String) : StagedAttachmentResult
}

/**
 * Platform-specific file picking, hashing, copying, image decoding, and native open/reveal operations.
 */
expect object PlatformFiles {
    suspend fun pickFilesForImport(): List<String>
    suspend fun pickBackupExportPath(suggestedFileName: String): String?
    suspend fun pickBackupImportPath(): String?
    fun probeSourceFile(sourcePath: String): SourceFileProbe?
    fun computeSha256(sourcePath: String): String
    fun copyIntoAttachments(sourcePath: String, attachmentsDir: String, storedFilename: String): Boolean
    fun stageIntoAttachments(
        sourcePath: String,
        attachmentsDir: String,
        storedFilename: String,
        maxBytes: Long
    ): StagedAttachmentResult
    fun storedFileExists(attachmentsDir: String, storedFilename: String): Boolean
    fun deleteStoredAttachment(attachmentsDir: String, storedFilename: String): Boolean
    fun resolveStoredPath(attachmentsDir: String, storedFilename: String): String
    fun displayNameForPath(path: String): String
    fun loadImageBitmapSafely(path: String): ImageBitmap?
    fun openInDefaultApp(path: String): Boolean
    fun revealInExplorer(path: String): Boolean
    fun openDirectoryInExplorer(dirPath: String): Boolean
}

/**
 * Attaches an OS file drag-and-drop target to a composable container.
 */
expect fun Modifier.fileDropTarget(
    onDraggingChange: (Boolean) -> Unit,
    onFilesDropped: (List<String>) -> Unit
): Modifier
