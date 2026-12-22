package com.boardbuddy.platform

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.security.MessageDigest

private const val STREAM_BUFFER_BYTES = 64 * 1024

internal sealed interface CappedCopyHashResult {
    data class Success(val bytesCopied: Long, val sha256: String) : CappedCopyHashResult
    data class TooLarge(val observedBytes: Long) : CappedCopyHashResult
}

internal fun resolveSafeStoredFile(attachmentsDir: String, storedFilename: String): File? {
    if (storedFilename.isBlank()) return null
    if ('\u0000' in storedFilename || '/' in storedFilename || '\\' in storedFilename) return null
    if (storedFilename == "." || storedFilename == "..") return null

    val dirCanonical = File(attachmentsDir).canonicalPath
    val candidate = File(attachmentsDir, storedFilename)
    val candidateCanonical = candidate.canonicalPath
    return if (candidateCanonical.startsWith(dirCanonical + File.separator)) {
        candidate
    } else {
        null
    }
}

internal fun extractDisplayNameFallback(rawPathOrUri: String): String {
    val withoutQueryOrFragment = rawPathOrUri
        .substringBefore('#')
        .substringBefore('?')
        .trimEnd('/', '\\')

    if (withoutQueryOrFragment.isBlank()) return rawPathOrUri

    val decoded = runCatching {
        // Preserve literal '+' characters (e.g., "C++ Notes.pdf") when decoding URI path segments.
        URLDecoder.decode(withoutQueryOrFragment.replace("+", "%2B"), Charsets.UTF_8.name())
    }.getOrDefault(withoutQueryOrFragment)

    val candidate = decoded
        .trimEnd('/', '\\')
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .substringAfterLast(':')
        .trim()

    return candidate.ifBlank { rawPathOrUri }
}

internal fun extractExtensionFromName(fileName: String): String {
    val dotIndex = fileName.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex >= fileName.length - 1) return ""
    return fileName.substring(dotIndex + 1).lowercase()
}

internal fun measureStreamSizeCapped(input: InputStream, maxBytes: Long): Long {
    val limit = maxBytes.coerceAtLeast(0L)
    val buffer = ByteArray(STREAM_BUFFER_BYTES)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        if (total > limit) {
            return limit + 1L
        }
    }
    return total
}

internal fun copyStreamCapped(input: InputStream, output: OutputStream, maxBytes: Long): Boolean {
    val limit = maxBytes.coerceAtLeast(0L)
    val buffer = ByteArray(STREAM_BUFFER_BYTES)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        if (total > limit) {
            return false
        }
        output.write(buffer, 0, read)
    }
    output.flush()
    return true
}

internal fun computeSha256Capped(input: InputStream, maxBytes: Long): String? {
    val limit = maxBytes.coerceAtLeast(0L)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(STREAM_BUFFER_BYTES)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        if (total > limit) {
            return null
        }
        digest.update(buffer, 0, read)
    }
    return digest.digest().joinToString("") { byte ->
        ((byte.toInt() and 0xFF) + 0x100).toString(16).substring(1)
    }
}

internal fun copyAndHashStreamCapped(
    input: InputStream,
    output: OutputStream,
    maxBytes: Long
): CappedCopyHashResult {
    val limit = maxBytes.coerceAtLeast(0L)
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(STREAM_BUFFER_BYTES)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        if (total > limit) {
            return CappedCopyHashResult.TooLarge(total)
        }
        digest.update(buffer, 0, read)
        output.write(buffer, 0, read)
    }
    output.flush()
    val sha256 = digest.digest().joinToString("") { byte ->
        ((byte.toInt() and 0xFF) + 0x100).toString(16).substring(1)
    }
    return CappedCopyHashResult.Success(bytesCopied = total, sha256 = sha256)
}

internal fun calculateInSampleSize(
    width: Int,
    height: Int,
    maxDimensionPx: Int = 2048
): Int {
    if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return 1
    var sampleSize = 1
    while (
        sampleSize < (Int.MAX_VALUE / 2) &&
        ((width / sampleSize) > maxDimensionPx || (height / sampleSize) > maxDimensionPx)
    ) {
        sampleSize *= 2
    }
    return sampleSize
}
