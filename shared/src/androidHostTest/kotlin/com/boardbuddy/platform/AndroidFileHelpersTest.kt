package com.boardbuddy.platform

import com.boardbuddy.model.AttachmentConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.test.Test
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
