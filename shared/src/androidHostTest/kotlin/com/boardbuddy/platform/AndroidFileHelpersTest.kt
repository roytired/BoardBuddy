package com.boardbuddy.platform

import com.boardbuddy.model.AttachmentConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidFileHelpersTest {

    @Test
    fun extractDisplayNameFallbackHandlesSafUrisEncodedSegmentsPlusSignsAndPaths() {
        assertEquals(
            "BoardBuddy-2026-12-18.boardbuddy",
            extractDisplayNameFallback(
                "content://com.android.providers.downloads.documents/document/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2FBoardBuddy-2026-12-18.boardbuddy"
            )
        )
        assertEquals(
            "C++ Notes.pdf",
            extractDisplayNameFallback(
                "content://com.android.externalstorage.documents/document/primary%3ADocuments%2FC++%20Notes.pdf?mode=r#frag"
            )
        )
        assertEquals(
            "Lecture 4.png",
            extractDisplayNameFallback("/storage/emulated/0/Pictures/Lecture 4.png")
        )
        assertEquals(
            "syllabus.pdf",
            extractDisplayNameFallback("C:\\Users\\Student\\Desktop\\syllabus.pdf")
        )
        assertEquals(
            "pdf",
            extractExtensionFromName("C++ Notes.PDF")
        )
        assertEquals(
            "",
            extractExtensionFromName(".hiddenfile")
        )
    }

    @Test
    fun measureStreamSizeCappedDetectsExactLimitAndStopsImmediatelyOver50Mb() {
        val maxBytes = AttachmentConstants.MAX_FILE_SIZE_BYTES

        // Under limit
        val underBytes = ByteArray(128) { 7 }
        assertEquals(128L, measureStreamSizeCapped(ByteArrayInputStream(underBytes), maxBytes))

        // Exact 50 MB limit via synthetic zero-allocation stream
        val exactStream = SyntheticByteStream(maxBytes)
        assertEquals(maxBytes, measureStreamSizeCapped(exactStream, maxBytes))
        assertEquals(maxBytes, exactStream.bytesRead)

        // Unbounded / oversized stream (e.g. 80 MB unknown-size SAF stream) must abort right after 50 MB + 1
        val oversizedStream = SyntheticByteStream(80L * 1024L * 1024L)
        assertEquals(maxBytes + 1L, measureStreamSizeCapped(oversizedStream, maxBytes))
        assertTrue(
            oversizedStream.bytesRead <= maxBytes + 64L * 1024L,
            "Expected early abort near 50 MB cap, but read ${oversizedStream.bytesRead} bytes"
        )
    }

    @Test
    fun copyStreamCappedEnforces50MbLimit() {
        val maxBytes = AttachmentConstants.MAX_FILE_SIZE_BYTES

        val okOut = ByteArrayOutputStream()
        assertTrue(copyStreamCapped(ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)), okOut, maxBytes))
        assertEquals(4, okOut.size())

        val nullOut = NullOutputStream()
        val oversizedStream = SyntheticByteStream(maxBytes + 1024L)
        assertFalse(copyStreamCapped(oversizedStream, nullOut, maxBytes))
        assertTrue(nullOut.bytesWritten <= maxBytes)
    }

    @Test
    fun computeSha256CappedComputesValidHashAndAbortsOver50Mb() {
        val maxBytes = AttachmentConstants.MAX_FILE_SIZE_BYTES

        val validHash = computeSha256Capped(ByteArrayInputStream("hello".toByteArray(Charsets.UTF_8)), maxBytes)
        assertNotNull(validHash)
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            validHash
        )

        val oversizedStream = SyntheticByteStream(80L * 1024L * 1024L)
        assertNull(computeSha256Capped(oversizedStream, maxBytes))
        assertTrue(
            oversizedStream.bytesRead <= maxBytes + 64L * 1024L,
            "Expected early abort near 50 MB cap, but read ${oversizedStream.bytesRead} bytes"
        )
    }

    @Test
    fun calculateInSampleSizeDownsamplesLargeImagesByPowersOfTwo() {
        assertEquals(1, calculateInSampleSize(800, 600, maxDimensionPx = 2048))
        assertEquals(1, calculateInSampleSize(2048, 2048, maxDimensionPx = 2048))
        assertEquals(2, calculateInSampleSize(4096, 3072, maxDimensionPx = 2048))
        assertEquals(4, calculateInSampleSize(8192, 6144, maxDimensionPx = 2048))
        assertEquals(1, calculateInSampleSize(0, 1000, maxDimensionPx = 2048))
        val maxSample = calculateInSampleSize(Int.MAX_VALUE, Int.MAX_VALUE, maxDimensionPx = 2048)
        assertTrue(maxSample > 0, "Expected positive sampleSize without Int overflow, got $maxSample")
        assertEquals(0, maxSample and (maxSample - 1), "Expected power-of-two sampleSize, got $maxSample")
    }

    @Test
    fun copyAndHashStreamCappedHandlesNormalExactAndOversizedStreams() {
        val maxBytes = AttachmentConstants.MAX_FILE_SIZE_BYTES

        val payload = "hello".toByteArray(Charsets.UTF_8)
        val okOut = ByteArrayOutputStream()
        val okResult = copyAndHashStreamCapped(ByteArrayInputStream(payload), okOut, maxBytes)
        assertTrue(okResult is CappedCopyHashResult.Success)
        assertEquals(payload.size.toLong(), okResult.bytesCopied)
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            okResult.sha256
        )
        assertContentEquals(payload, okOut.toByteArray())

        val exactOut = NullOutputStream()
        val exactStream = SyntheticByteStream(maxBytes)
        val exactResult = copyAndHashStreamCapped(exactStream, exactOut, maxBytes)
        assertTrue(exactResult is CappedCopyHashResult.Success)
        assertEquals(maxBytes, exactResult.bytesCopied)
        assertEquals(maxBytes, exactOut.bytesWritten)

        val oversizedOut = NullOutputStream()
        val oversizedStream = SyntheticByteStream(80L * 1024L * 1024L)
        val oversizedResult = copyAndHashStreamCapped(oversizedStream, oversizedOut, maxBytes)
        assertTrue(oversizedResult is CappedCopyHashResult.TooLarge)
        assertTrue(oversizedResult.observedBytes > maxBytes)
        assertTrue(oversizedOut.bytesWritten <= maxBytes)
        assertTrue(oversizedStream.bytesRead <= maxBytes + 64L * 1024L)
    }

    @Test
    fun streamHelpersDoNotTruncateOnTransientZeroByteReads() {
        val payload = "boardbuddy-zero-chunk-test".toByteArray(Charsets.UTF_8)
        val expectedHash = computeSha256Capped(ByteArrayInputStream(payload), 1024L)
        assertNotNull(expectedHash)

        assertEquals(payload.size.toLong(), measureStreamSizeCapped(ZeroChunkInputStream(payload), 1024L))

        val copyOut = ByteArrayOutputStream()
        assertTrue(copyStreamCapped(ZeroChunkInputStream(payload), copyOut, 1024L))
        assertContentEquals(payload, copyOut.toByteArray())

        assertEquals(expectedHash, computeSha256Capped(ZeroChunkInputStream(payload), 1024L))

        val combinedOut = ByteArrayOutputStream()
        val combinedRes = copyAndHashStreamCapped(ZeroChunkInputStream(payload), combinedOut, 1024L)
        assertTrue(combinedRes is CappedCopyHashResult.Success)
        assertEquals(payload.size.toLong(), combinedRes.bytesCopied)
        assertEquals(expectedHash, combinedRes.sha256)
        assertContentEquals(payload, combinedOut.toByteArray())
    }

    @Test
    fun resolveSafeStoredFileRejectsTraversalAndAcceptsPlainFilenames() {
        val tempRoot = createTempDirectory("boardbuddy-safe-stored-test").toFile()
        try {
            val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, ""))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, "."))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, ".."))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, "../outside.txt"))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, "sub/file.pdf"))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, "sub\\file.pdf"))
            assertNull(resolveSafeStoredFile(attachmentsDir.absolutePath, "bad\u0000name.pdf"))
            val valid = resolveSafeStoredFile(attachmentsDir.absolutePath, "att-123.pdf")
            assertNotNull(valid)
            assertEquals("att-123.pdf", valid.name)

            assertEquals("", PlatformFiles.resolveStoredPath(attachmentsDir.absolutePath, "../outside.txt"))
            assertEquals("", PlatformFiles.resolveStoredPath(attachmentsDir.absolutePath, "sub/file.pdf"))
            assertEquals(valid.absolutePath, PlatformFiles.resolveStoredPath(attachmentsDir.absolutePath, "att-123.pdf"))
            assertFalse(PlatformFiles.openInDefaultApp(""))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private class ZeroChunkInputStream(private val data: ByteArray) : InputStream() {
        private var pos = 0
        private var emitZero = true

        override fun read(): Int {
            if (pos >= data.size) return -1
            return data[pos++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (pos >= data.size) return -1
            if (emitZero) {
                emitZero = false
                return 0
            }
            emitZero = true
            val count = minOf(5, len, data.size - pos)
            System.arraycopy(data, pos, b, off, count)
            pos += count
            return count
        }
    }

    private class SyntheticByteStream(private val totalSize: Long) : InputStream() {
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            if (bytesRead >= totalSize) return -1
            bytesRead++
            return 0x2A
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            val remaining = totalSize - bytesRead
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            bytesRead += toRead
            return toRead
        }
    }

    private class NullOutputStream : java.io.OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            bytesWritten += len
        }
    }
}
