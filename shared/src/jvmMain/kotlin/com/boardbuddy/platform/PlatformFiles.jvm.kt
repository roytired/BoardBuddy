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
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import kotlin.coroutines.resume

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

    actual fun computeSha256(sourcePath: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(File(sourcePath)).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            ((byte.toInt() and 0xFF) + 0x100).toString(16).substring(1)
        }
    }

    actual fun copyIntoAttachments(
        sourcePath: String,
        attachmentsDir: String,
        storedFilename: String
    ): Boolean = runCatching {
        val source = File(sourcePath)
        if (!source.exists() || !source.isFile) return false
        val dir = File(attachmentsDir)
        dir.mkdirs()
        val target = File(dir, storedFilename)
        source.inputStream().use { input ->
            target.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        true
    }.getOrElse { false }

    actual fun storedFileExists(attachmentsDir: String, storedFilename: String): Boolean {
        val file = File(attachmentsDir, storedFilename)
        return file.exists() && file.isFile
    }

    actual fun deleteStoredAttachment(attachmentsDir: String, storedFilename: String): Boolean {
        val file = File(attachmentsDir, storedFilename)
        return if (file.exists()) file.delete() else true
    }

    actual fun resolveStoredPath(attachmentsDir: String, storedFilename: String): String {
        return File(attachmentsDir, storedFilename).absolutePath
    }

    actual fun displayNameForPath(path: String): String {
        return File(path).name.ifBlank { path }
    }

    actual fun loadImageBitmapSafely(path: String): ImageBitmap? = runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        if (file.length() <= 0L || file.length() > AttachmentConstants.MAX_FILE_SIZE_BYTES) return null
        val bytes = file.readBytes()
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()

    actual fun openInDefaultApp(path: String): Boolean = runCatching {
        val file = File(path)
        if (!file.exists()) return false
        if (!Desktop.isDesktopSupported()) return false
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.OPEN)) return false
        desktop.open(file)
        true
    }.getOrElse { false }

    actual fun revealInExplorer(path: String): Boolean = runCatching {
        val file = File(path)
        if (!file.exists()) return false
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
