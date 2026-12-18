package com.boardbuddy.platform

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.boardbuddy.model.AttachmentConstants
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

actual object PlatformFiles {

    private const val MAX_DECODED_IMAGE_DIMENSION_PX = 2048

    private fun isContentUri(path: String): Boolean =
        path.startsWith("content://", ignoreCase = true)

    private fun openSourceInputStream(sourcePath: String): InputStream? {
        if (isContentUri(sourcePath)) {
            val context = AndroidPlatformContext.requireContext()
            return runCatching {
                context.contentResolver.openInputStream(Uri.parse(sourcePath))
            }.getOrNull()
        }
        val file = File(sourcePath)
        if (!file.exists() || !file.isFile) return null
        return runCatching { FileInputStream(file) }.getOrNull()
    }

    actual suspend fun pickFilesForImport(): List<String> =
        AndroidPlatformContext.getFilePickerBridge()?.pickFilesForImport() ?: emptyList()

    actual suspend fun pickBackupExportPath(suggestedFileName: String): String? =
        AndroidPlatformContext.getFilePickerBridge()?.pickBackupExportPath(suggestedFileName)

    actual suspend fun pickBackupImportPath(): String? =
        AndroidPlatformContext.getFilePickerBridge()?.pickBackupImportPath()

    actual fun displayNameForPath(path: String): String {
        if (isContentUri(path)) {
            val context = AndroidPlatformContext.requireContext()
            val queried = runCatching {
                context.contentResolver.query(
                    Uri.parse(path),
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (!queried.isNullOrBlank()) return queried
        }
        return extractDisplayNameFallback(path)
    }

    actual fun probeSourceFile(sourcePath: String): SourceFileProbe? {
        if (!isContentUri(sourcePath)) {
            val file = File(sourcePath)
            if (!file.exists() || !file.isFile) return null
            return SourceFileProbe(
                name = file.name,
                sizeBytes = file.length(),
                extension = file.extension.lowercase()
            )
        }

        val context = AndroidPlatformContext.requireContext()
        val uri = Uri.parse(sourcePath)
        var displayName: String? = null
        var queriedSize: Long? = null

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        val rawSize = cursor.getLong(sizeIdx)
                        if (rawSize >= 0L) queriedSize = rawSize
                    }
                }
            }
        }

        val resolvedSize = queriedSize
            ?: runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    afd.length.takeIf { it >= 0L }
                }
            }.getOrNull()
            ?: runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    measureStreamSizeCapped(stream, AttachmentConstants.MAX_FILE_SIZE_BYTES)
                }
            }.getOrNull()
            ?: return null

        val name = displayName?.takeIf { it.isNotBlank() } ?: extractDisplayNameFallback(sourcePath)
        return SourceFileProbe(
            name = name,
            sizeBytes = resolvedSize,
            extension = extractExtensionFromName(name)
        )
    }

    actual fun computeSha256(sourcePath: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        val input = openSourceInputStream(sourcePath)
            ?: error("Unable to open source file for SHA-256 calculation.")
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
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
        val input = openSourceInputStream(sourcePath) ?: return false
        val dir = File(attachmentsDir).apply { mkdirs() }
        val target = File(dir, storedFilename)
        val tempFile = File(dir, "$storedFilename.tmp")

        val copied = input.use { stream ->
            tempFile.outputStream().use { out ->
                copyStreamCapped(stream, out, AttachmentConstants.MAX_FILE_SIZE_BYTES)
            }
        }

        if (!copied) {
            tempFile.delete()
            return false
        }

        if (target.exists() && !target.delete()) {
            tempFile.delete()
            return false
        }
        if (!tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
            tempFile.delete()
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

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                width = bounds.outWidth,
                height = bounds.outHeight,
                maxDimensionPx = MAX_DECODED_IMAGE_DIMENSION_PX
            )
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        val oriented = applyExifOrientationIfNeeded(file.absolutePath, decoded)
        oriented.asImageBitmap()
    }.getOrNull()

    private fun applyExifOrientationIfNeeded(path: String, source: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return source
        }

        val transformed = Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
        if (transformed !== source) {
            source.recycle()
        }
        return transformed
    }

    actual fun openInDefaultApp(path: String): Boolean = runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return false
        val context = AndroidPlatformContext.requireContext()
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val mimeType = AttachmentConstants.inferMimeType(file.name)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    actual fun revealInExplorer(path: String): Boolean = false

    actual fun openDirectoryInExplorer(dirPath: String): Boolean = false
}

actual fun Modifier.fileDropTarget(
    onDraggingChange: (Boolean) -> Unit,
    onFilesDropped: (List<String>) -> Unit
): Modifier = this
