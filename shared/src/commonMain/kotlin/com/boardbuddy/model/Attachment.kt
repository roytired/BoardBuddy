package com.boardbuddy.model

enum class AttachmentTargetType(val dbValue: String) {
    SUBJECT("SUBJECT"),
    NOTE("NOTE"),
    ASSIGNMENT("ASSIGNMENT"),
    SCHEDULE_BLOCK("SCHEDULE_BLOCK");

    companion object {
        fun fromDb(raw: String): AttachmentTargetType? =
            entries.firstOrNull { it.dbValue.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * File or image safely copied into local BoardBuddy storage (`%LOCALAPPDATA%\BoardBuddy\attachments`).
 */
data class Attachment(
    val id: String,
    val originalName: String,
    val storedFilename: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAt: Long
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true)
}

/**
 * Many-to-many link associating a stored [Attachment] with a Subject, Note, Assignment, or Schedule Block.
 */
data class AttachmentLink(
    val id: String,
    val attachmentId: String,
    val targetType: AttachmentTargetType,
    val targetId: String,
    val createdAt: Long
)

/**
 * Outcome of importing a local file into BoardBuddy storage.
 */
sealed interface AttachmentImportOutcome {
    data class Success(val attachment: Attachment, val deduplicated: Boolean) : AttachmentImportOutcome
    data class TooLarge(val fileName: String, val sizeBytes: Long, val maxBytes: Long) : AttachmentImportOutcome
    data class Failure(val fileName: String, val reason: String) : AttachmentImportOutcome
}

/**
 * Attachment size guardrail (50 MB) and MIME/filename formatting helpers.
 */
object AttachmentConstants {
    const val MAX_FILE_SIZE_BYTES: Long = 50L * 1024L * 1024L
    const val MAX_FILE_SIZE_LABEL: String = "50 MB"

    private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    fun inferMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "pdf" -> "application/pdf"
            "txt", "md", "csv" -> "text/plain"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    fun isImageExtension(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in imageExtensions

    fun sanitizeExtension(ext: String): String {
        val cleaned = ext.trim().lowercase().filter { it.isLetterOrDigit() }
        return cleaned.take(10)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${((kb * 10.0).toInt() / 10.0)} KB"
        val mb = kb / 1024.0
        return "${((mb * 10.0).toInt() / 10.0)} MB"
    }
}
