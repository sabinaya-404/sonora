package app.sonora.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

class YouTubeMusicSourceTest {

    @Test
    fun videoIdFromUrl_handlesWatchAndShortUrls() {
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeMusicSource.videoIdFromUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"),
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeMusicSource.videoIdFromUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM"),
        )
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeMusicSource.videoIdFromUrl("https://youtu.be/dQw4w9WgXcQ"),
        )
        assertNull(YouTubeMusicSource.videoIdFromUrl("https://www.youtube.com/channel/UC123"))
    }

    @Test
    fun streamInfoItem_mapsToTrack() {
        val item = StreamInfoItem(
            0,
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "Never Gonna Give You Up",
            StreamType.AUDIO_STREAM,
        ).apply {
            uploaderName = "Rick Astley"
            duration = 213L
            thumbnails = listOf(
                Image("https://example.com/small.jpg", 90, 120, Image.ResolutionLevel.LOW),
                Image("https://example.com/large.jpg", 720, 960, Image.ResolutionLevel.HIGH),
            )
        }

        val track = item.toTrack()

        assertEquals("yt:dQw4w9WgXcQ", track?.id)
        assertEquals("Never Gonna Give You Up", track?.title)
        assertEquals("Rick Astley", track?.artist)
        assertEquals(213_000L, track?.durationMs)
        assertEquals("https://example.com/large.jpg", track?.artworkUri)
        assertNull(track?.audioUri)
    }

    @Test
    fun streamInfoItem_withoutVideoIdIsSkipped() {
        val item = StreamInfoItem(
            0,
            "https://www.youtube.com/channel/UC123",
            "Some Channel",
            StreamType.NONE,
        )
        assertNull(item.toTrack())
    }
}
