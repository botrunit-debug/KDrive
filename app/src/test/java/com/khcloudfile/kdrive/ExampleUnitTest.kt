package com.khcloudfile.kdrive

import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.ui.preview.computeQueueAfterRemoval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `formatBytes formats sizes accurately`() {
        assertEquals("0 B", Formatters.formatBytes(0L))
        assertEquals("512 B", Formatters.formatBytes(512L))
        assertEquals("1.0 KB", Formatters.formatBytes(1024L))
        assertEquals("1.5 MB", Formatters.formatBytes(1572864L))
    }

    @Test
    fun `categorizeFile detects supported cloud types`() {
        assertEquals(FileCategory.IMAGE, Formatters.categorizeFile("vacation.jpg", "image/jpeg"))
        assertEquals(FileCategory.VIDEO, Formatters.categorizeFile("clip.mkv", "video/x-matroska"))
        assertEquals(FileCategory.AUDIO, Formatters.categorizeFile("song.mp3", "audio/mpeg"))
        assertEquals(FileCategory.PDF, Formatters.categorizeFile("report.pdf", "application/pdf"))
        assertEquals(FileCategory.APK, Formatters.categorizeFile("app.apk", "application/vnd.android.package-archive"))
        assertEquals(FileCategory.ARCHIVE, Formatters.categorizeFile("bundle.zip", "application/zip"))
        assertEquals(FileCategory.DOCUMENT, Formatters.categorizeFile("notes.md", "text/markdown"))
    }

    @Test
    fun `isTextReadable detects text and code extensions`() {
        assertTrue(Formatters.isTextReadable("MainActivity.kt", "application/octet-stream"))
        assertTrue(Formatters.isTextReadable("config.json", "application/json"))
        assertFalse(Formatters.isTextReadable("archive.zip", "application/zip"))
    }

    @Test
    fun `video time speed and eta format cleanly`() {
        assertEquals("01:05", Formatters.formatVideoTime(65_000L))
        assertEquals("1:01:05", Formatters.formatVideoTime(3_665_000L))
        assertEquals("1.0 MB/s", Formatters.formatSpeed(1024L * 1024L))
        assertEquals("2 min left", Formatters.formatEta(120L * 1024L, 1024L))
        assertEquals("45s left", Formatters.formatEta(45_000L, 1000L))
    }

    @Test
    fun `computeQueueAfterRemoval remaps indices for multi-select delete`() {
        val tracks = listOf("a", "b", "c", "d", "e")
        val keepActive = computeQueueAfterRemoval(tracks, currentIndex = 2, indicesToRemove = setOf(0, 4))
        assertEquals(listOf("b", "c", "d"), keepActive.remaining)
        assertEquals(1, keepActive.newCurrentIndex)
        assertFalse(keepActive.activeRemoved)

        val removeActive = computeQueueAfterRemoval(tracks, currentIndex = 2, indicesToRemove = setOf(1, 2, 4))
        assertEquals(listOf("a", "d"), removeActive.remaining)
        assertEquals(1, removeActive.newCurrentIndex)
        assertTrue(removeActive.activeRemoved)

        val removeAll = computeQueueAfterRemoval(tracks, currentIndex = 0, indicesToRemove = setOf(0, 1, 2, 3, 4))
        assertTrue(removeAll.remaining.isEmpty())
        assertEquals(-1, removeAll.newCurrentIndex)
        assertTrue(removeAll.activeRemoved)
    }
}
