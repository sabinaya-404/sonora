package app.sonora.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioTrackFieldsTest {
    @Test
    fun `maps metadata and local media uri`() {
        val fields = AudioTrackFields(
            id = 42L,
            title = "Song",
            artist = "Artist",
            album = "Album",
            durationMs = 210_000L,
            trackNumber = 3,
            discNumber = 1,
            audioUri = "content://media/external/audio/media/42",
        )

        val track = fields.toTrack()

        assertEquals("local:42", track.id)
        assertEquals("Song", track.title)
        assertEquals("Artist", track.artist)
        assertEquals("Album", track.album)
        assertEquals(210_000L, track.durationMs)
        assertEquals(3, track.trackNumber)
        assertEquals(1, track.discNumber)
        assertEquals("content://media/external/audio/media/42", track.audioUri)
        assertNull(track.artworkUri)
    }

    @Test
    fun `falls back for blank metadata and ignores zero track numbers`() {
        val fields = AudioTrackFields(
            id = 7L,
            title = "   ",
            artist = "",
            album = null,
            durationMs = 0L,
            trackNumber = 0,
            discNumber = 0,
            audioUri = "content://media/external/audio/media/7",
        )

        val track = fields.toTrack()

        assertEquals("Unknown title", track.title)
        assertEquals("Unknown artist", track.artist)
        assertNull(track.album)
        assertEquals(0L, track.durationMs)
        assertNull(track.trackNumber)
        assertNull(track.discNumber)
    }
}