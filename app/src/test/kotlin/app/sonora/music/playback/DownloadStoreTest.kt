package app.sonora.music.playback

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadStoreTest {
    @Test
    fun `file name maps mime types and sanitizes id`() {
        assertEquals("abc.webm", downloadFileName("abc", "audio/webm"))
        assertEquals("abc.m4a", downloadFileName("abc", "audio/mp4"))
        assertEquals("abc.mp3", downloadFileName("abc", "audio/mpeg; charset=binary"))
        assertEquals("a_b.audio", downloadFileName("a/b", "application/octet-stream"))
    }

    @Test
    fun `encode and decode round trip`() {
        val entries = listOf(
            DownloadedEntry(
                track = Track(id = "yt:1", title = "One\tTab", artist = "Artist", durationMs = 1000L),
                fileName = "1.webm",
            ),
            DownloadedEntry(
                track = Track(id = "yt:2", title = "Two", artist = "Artist"),
                fileName = "2.m4a",
            ),
        )

        val decoded = decodeDownloads(encodeDownloads(entries))

        assertEquals(entries.map { it.fileName }, decoded.map { it.fileName })
        assertEquals(entries.map { it.track.id }, decoded.map { it.track.id })
        assertEquals("One\tTab", decoded[0].track.title)
    }
}
