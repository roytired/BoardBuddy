package com.boardbuddy.platform

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.boardbuddy.model.AttachmentConstants
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal const val MAX_DECODED_IMAGE_DIMENSION_PX = 2048

internal fun computeDesktopDownscaledDimensions(
    width: Int,
    height: Int,
    maxDimensionPx: Int = MAX_DECODED_IMAGE_DIMENSION_PX
): Pair<Int, Int>? {
    if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return null
    val largest = maxOf(width, height)
    if (largest <= maxDimensionPx) return null
    val scale = maxDimensionPx.toDouble() / largest.toDouble()
    val targetW = (width * scale).roundToInt().coerceAtLeast(1)
    val targetH = (height * scale).roundToInt().coerceAtLeast(1)
    return targetW to targetH
}

actual object PlatformFiles {

    private fun activeOwnerFrame(): Frame? =
        Frame.getFrames().firstOrNull { it.isShowing && it.isActive }
            ?: Frame.getFrames().firstOrNull { it.isShowing }

    actual suspend fun pickFilesForImport(): List<String> = suspendCancellableCoroutine { cont ->
        EventQueue.invokeLater {
            val result = runCatching {
                val dialog = FileDialog(activeOwnerFrame(), "Import Files into BoardBuddy", FileDialog.LOAD).apply {
                    isMultipleMode = true
                    isVisible = true
                }
                val paths = dialog.files
                    ?.mapNotNull { it?.takeIf(File::isFile)?.absolutePath }
                    .orEmpty()
                dialog.dispose()
                paths
            }.getOrElse { emptyList() }

            if (cont.isActive) {
                cont.resume(result)
            }
        }
    }

    actual suspend fun pickBackupExportPath(suggestedFileName: String): String? =
        suspendCancellableCoroutine { cont ->
            EventQueue.invokeLater {
                val result = runCatching {
                    val dialog = FileDialog(activeOwnerFrame(), "Export BoardBuddy Backup", FileDialog.SAVE).apply {
                        file = suggestedFileName
                        isVisible = true
                    }
                    val chosen = dialog.file?.let { name ->
                        val dir = dialog.directory
                        val rawFile = if (dir != null) File(dir, name) else File(name)
                        val finalPath = if (rawFile.name.endsWith(".boardbuddy", ignoreCase = true)) {
                            rawFile.absolutePath
                        } else {
                            "${rawFile.absolutePath}.boardbuddy"
                        }
                        finalPath
                    }
                    dialog.dispose()
                    chosen
                }.getOrNull()

                if (cont.isActive) {
                    cont.resume(result)
                }
            }
        }

    actual suspend fun pickBackupImportPath(): String? =
        suspendCancellableCoroutine { cont ->
            EventQueue.invokeLater {
                val result = runCatching {
                    val dialog = FileDialog(activeOwnerFrame(), "Import BoardBuddy Backup", FileDialog.LOAD).apply {
                        file = "*.boardbuddy;*.zip"
                        setFilenameFilter { _, name ->
                            name.endsWith(".boardbuddy", ignoreCase = true) ||
                                name.endsWith(".zip", ignoreCase = true)
                        }
                        isVisible = true
                    }
                    val chosen = dialog.files
                        ?.firstOrNull()
                        ?.takeIf(File::isFile)
                        ?.absolutePath
                    dialog.dispose()
                    chosen
                }.getOrNull()

                if (cont.isActive) {
                    cont.resume(result)
                }
            }
        }

    actual fun probeSourceFile(sourcePath: String): SourceFileProbe? {
        val file = File(sourcePath)
        if (!file.exists() || !file.isFile) return null
        return SourceFileProbe(
            name = file.name,
            sizeBytes = file.length(),
            extension = file.extension.lowercase()
        )
    }

    actual fun copyIntoAttachments(
        sourcePath: String,
        attachmentsDir: String,
        storedFilename: String
    ): Boolean = stageIntoAttachments(
        sourcePath = sourcePath,
        attachmentsDir = attachmentsDir,
        storedFilename = storedFilename,
        maxBytes = AttachmentConstants.MAX_FILE_SIZE_BYTES
    ) is StagedAttachmentResult.Staged

    actual fun stageIntoAttachments(
        sourcePath: String,
        attachmentsDir: String,
        storedFilename: String,
        maxBytes: Long
    ): StagedAttachmentResult {
        val target = resolveSafeStoredFile(attachmentsDir, storedFilename)
            ?: return StagedAttachmentResult.Failure("Invalid attachment filename.")
        val source = File(sourcePath)
        if (!source.exists() || !source.isFile) {
            return StagedAttachmentResult.Failure("File does not exist or cannot be read.")
        }

        val dir = File(attachmentsDir).apply { mkdirs() }
        val tempFile = File(dir, "$storedFilename.${UUID.randomUUID()}.tmp")
        var committed = false

        return try {
            val result = source.inputStream().use { input ->
                tempFile.outputStream().use { output ->
                    copyAndHashStreamCapped(input, output, maxBytes)
                }
            }
            when (result) {
                is CappedCopyHashResult.TooLarge ->
                    StagedAttachmentResult.TooLarge(result.observedBytes)
                is CappedCopyHashResult.Success -> {
                    moveOrReplace(tempFile, target)
                    committed = true
                    StagedAttachmentResult.Staged(
                        sizeBytes = result.bytesCopied,
                        sha256 = result.sha256
                    )
                }
            }
        } catch (t: Throwable) {
            StagedAttachmentResult.Failure(t.message ?: "Failed to copy file into BoardBuddy local storage.")
        } finally {
            if (!committed) {
                tempFile.delete()
            }
        }
    }

    private fun moveOrReplace(tempFile: File, target: File) {
        try {
            Files.move(
                tempFile.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Throwable) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
        }
    }

    actual fun storedFileExists(attachmentsDir: String, storedFilename: String): Boolean {
        val file = resolveSafeStoredFile(attachmentsDir, storedFilename) ?: return false
        return file.exists() && file.isFile
    }

    actual fun deleteStoredAttachment(attachmentsDir: String, storedFilename: String): Boolean {
        val file = resolveSafeStoredFile(attachmentsDir, storedFilename) ?: return false
        return if (file.exists()) file.delete() else true
    }

    actual fun resolveStoredPath(attachmentsDir: String, storedFilename: String): String =
        resolveSafeStoredFile(attachmentsDir, storedFilename)?.absolutePath ?: ""

    actual fun displayNameForPath(path: String): String {
        return File(path).name.ifBlank { path }
    }

    actual fun loadImageBitmapSafely(path: String): ImageBitmap? = runCatching {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        if (file.length() <= 0L || file.length() > AttachmentConstants.MAX_FILE_SIZE_BYTES) return null
        val bytes = file.readBytes()
        Image.makeFromEncoded(bytes).use { decoded ->
            val targetSize = computeDesktopDownscaledDimensions(decoded.width, decoded.height)
            if (targetSize == null) {
                decoded.toComposeImageBitmap()
            } else {
                val (targetW, targetH) = targetSize
                Surface.makeRasterN32Premul(targetW, targetH).use { surface ->
                    surface.canvas.drawImageRect(
                        image = decoded,
                        src = Rect.makeXYWH(0f, 0f, decoded.width.toFloat(), decoded.height.toFloat()),
                        dst = Rect.makeXYWH(0f, 0f, targetW.toFloat(), targetH.toFloat()),
                        samplingMode = SamplingMode.MITCHELL,
                        paint = null,
                        strict = true
                    )
                    surface.makeImageSnapshot().use { resized ->
                        resized.toComposeImageBitmap()
                    }
                }
            }
        }
    }.getOrNull()

    actual fun openInDefaultApp(path: String): Boolean = runCatching {
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.exists() || !file.isFile) return false
        if (!Desktop.isDesktopSupported()) return false
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.OPEN)) return false
        desktop.open(file)
        true
    }.getOrElse { false }

    actual fun revealInExplorer(path: String): Boolean = runCatching {
        if (path.isBlank()) return false
        val file = File(path)
        if (!file.exists() || !file.isFile) return false
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        if (osName.contains("win")) {
            ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start()
            true
        } else if (Desktop.isDesktopSupported()) {
            val parent = file.parentFile ?: file
            Desktop.getDesktop().open(parent)
            true
        } else {
            false
        }
    }.getOrElse { false }

    actual fun openDirectoryInExplorer(dirPath: String): Boolean = runCatching {
        val dir = File(dirPath).apply { mkdirs() }
        if (!Desktop.isDesktopSupported()) return false
        Desktop.getDesktop().open(dir)
        true
    }.getOrElse { false }
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.fileDropTarget(
    onDraggingChange: (Boolean) -> Unit,
    onFilesDropped: (List<String>) -> Unit
): Modifier = composed {
    val currentDragging by rememberUpdatedState(onDraggingChange)
    val currentDropped by rememberUpdatedState(onFilesDropped)

    val target = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                currentDragging(true)
            }

            override fun onExited(event: DragAndDropEvent) {
                currentDragging(false)
            }

            override fun onEnded(event: DragAndDropEvent) {
                currentDragging(false)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                currentDragging(false)
                return runCatching {
                    val transferable = event.awtTransferable
                    if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return@runCatching false
                    @Suppress("UNCHECKED_CAST")
                    val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                    val paths = files?.mapNotNull { it.takeIf(File::isFile)?.absolutePath }.orEmpty()
                    if (paths.isEmpty()) return@runCatching false
                    currentDropped(paths)
                    true
                }.getOrDefault(false)
            }
        }
    }

    dragAndDropTarget(
        shouldStartDragAndDrop = { true },
        target = target
    )
}
