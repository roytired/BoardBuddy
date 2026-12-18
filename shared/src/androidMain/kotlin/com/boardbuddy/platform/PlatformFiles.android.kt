package com.boardbuddy.platform

import android.graphics.BitmapFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.boardbuddy.model.AttachmentConstants
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

actual object PlatformFiles {

    private const val MAX_DECODED_IMAGE_DIMENSION_PX = 2048

    // SAF activity pickers are wired in Milestone A2.
    actual suspend fun pickFilesForImport(): List<String> = emptyList()

    actual suspend fun pickBackupExportPath(suggestedFileName: String): String? = null

    actual suspend fun pickBackupImportPath(): String? = null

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
        val dir = File(attachmentsDir).apply { mkdirs() }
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

    actual fun resolveStoredPath(attachmentsDir: String, storedFilename: String): String =
        File(attachmentsDir, storedFilename).absolutePath

    actual fun loadImageBitmapSafely(path: String): ImageBitmap? = runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        if (file.length() <= 0L || file.length() > AttachmentConstants.MAX_FILE_SIZE_BYTES) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (
            (bounds.outWidth / sampleSize) > MAX_DECODED_IMAGE_DIMENSION_PX ||
            (bounds.outHeight / sampleSize) > MAX_DECODED_IMAGE_DIMENSION_PX
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)?.asImageBitmap()
    }.getOrNull()

    // FileProvider ACTION_VIEW launch is wired in Milestone A2.
    actual fun openInDefaultApp(path: String): Boolean = false

    actual fun revealInExplorer(path: String): Boolean = false

    actual fun openDirectoryInExplorer(dirPath: String): Boolean = false
}

actual fun Modifier.fileDropTarget(
    onDraggingChange: (Boolean) -> Unit,
    onFilesDropped: (List<String>) -> Unit
): Modifier = this
