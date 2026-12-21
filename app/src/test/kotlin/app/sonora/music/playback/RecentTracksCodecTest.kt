package app.sonora.music.playback

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentTracksCodecTest {

    @Test
    fun roundTripPreservesTrackFields() {
        val entry = RecentEntry(
            track = Track(
                id = "yt:dQw4w9WgXcQ",
                title = "Never Gonna Give You Up",
                artist = "Rick Astley",
                album = "Whenever You Need Somebody",
                artworkUri = "https://example.com/artwork.jpg",
                durationMs = 213_000L,
                trackNumber = 1,
                discNumber = 1,
            ),
            playedAtMs = 123456789L,
        )

        val decoded = RecentTracksCodec.decode(RecentTracksCodec.encode(listOf(entry)))

        assertEquals(listOf(entry), decoded)
    }

    @Test
    fun roundTripHandlesSeparatorCharactersInTitles() {
        val entry = RecentEntry(
            track = Track(id = "1", title = "abc\\d", artist = "artist"),
            playedAtMs = 5L,
        )

        val decoded = RecentTracksCodec.decode(RecentTracksCodec.encode(listOf(entry)))

        assertEquals(1, decoded.size)
        assertEquals(entry.track.title, decoded.single().track.title)
    }

    @Test
    fun roundTripPreservesLiteralEscapeSequenceInTitle() {
        val entry = RecentEntry(
            track = Track(id = "1", title = "\\u001F literal", artist = "artist"),
            playedAtMs = 7L,
        )

        val decoded = RecentTracksCodec.decode(RecentTracksCodec.encode(listOf(entry)))

        assertEquals(entry.track.title, decoded.single().track.title)
    }

    @Test
    fun decodeBlankReturnsEmpty() {
        assertTrue(RecentTracksCodec.decode("").isEmpty())
        assertTrue(RecentTracksCodec.decode("garbage").isEmpty())
    }
}
