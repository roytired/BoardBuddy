package com.boardbuddy.platform

import java.io.File
import java.io.InputStream
import java.io.OutputStream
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
