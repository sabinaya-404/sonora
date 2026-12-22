package app.sonora.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSnapshotCodecTest {
    @Test
    fun `round-trips a full snapshot`() {
        val snapshot = PlaybackSnapshot(
            mediaIds = listOf("local:1", "local:2", "local:3"),
            currentIndex = 2,
            positionMs = 1_250L,
        )

        val decoded = PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot))

        assertEquals(snapshot, decoded)
    }

    @Test
    fun `round-trips ids with spaces punctuation and unicode`() {
        val snapshot = PlaybackSnapshot(
            mediaIds = listOf("local:1/2?a=b&c=d", "local: line\nbreak", "local: ünicode"),
            currentIndex = 1,
            positionMs = 0L,
        )

        val decoded = PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot))

        assertEquals(snapshot, decoded)
    }

    @Test
    fun `round-trips an empty queue`() {
        val snapshot = PlaybackSnapshot(emptyList(), -1, 0L)

        assertEquals(snapshot, PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)))
    }

    @Test
    fun `rejects invalid current indexes`() {
        val encoded = PlaybackSnapshotCodec.encode(
            PlaybackSnapshot(mediaIds = listOf("local:1"), currentIndex = 2, positionMs = 0L),
        )

        assertNull(PlaybackSnapshotCodec.decode(encoded))
    }

    @Test
    fun `rejects invalid payloads`() {
        assertNull(PlaybackSnapshotCodec.decode("not a properties file"))
        assertNull(PlaybackSnapshotCodec.decode(""))
        assertNull(
            PlaybackSnapshotCodec.decode(
                PlaybackSnapshotCodec.encode(PlaybackSnapshot(emptyList(), 0, 0L))
                    .replace("count=0", "count=1"),
            ),
        )
    }

    @Test
    fun `position round-trips separately`() {
        assertEquals(2 to 12_345L, PlaybackSnapshotCodec.decodePosition(PlaybackSnapshotCodec.encodePosition(2, 12_345L)))
        assertNull(PlaybackSnapshotCodec.decodePosition("bogus"))
        assertNull(PlaybackSnapshotCodec.decodePosition("-1:100"))
    }

    @Test
    fun `round-trip keeps an empty position`() {
        val snapshot = PlaybackSnapshot(listOf("local:1"), 0, 0L)

        assertEquals(snapshot, PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)))
        assertTrue(PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)) != null)
    }

    @Test
    fun `round-trips tracks metadata shuffle and repeat`() {
        val remote = Track(
            id = "yt:abc123XYZ_-",
            title = "A/B=C\nLine",
            artist = "Someone Ü",
            album = null,
            artworkUri = "https://i.ytimg.com/vi/abc123XYZ_-/hqdefault.jpg",
            durationMs = 213_000L,
            audioUri = "ytstream://abc123XYZ_-",
        )
        val local = Track(
            id = "local:42",
            title = "Local",
            artist = "Artist",
            album = "Alb",
            artworkUri = null,
            durationMs = 184_000L,
            trackNumber = 3,
            discNumber = 1,
            audioUri = "content://media/external/audio/media/42",
            albumId = 42L,
        )
        val snapshot = PlaybackSnapshot(
            mediaIds = listOf(remote.id, local.id),
            currentIndex = 0,
            positionMs = 1_500L,
            tracks = listOf(remote, local),
            shuffleModeEnabled = true,
            repeatMode = 2,
        )

        assertEquals(snapshot, PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)))
    }

    @Test
    fun `decodes legacy version 1 payload`() {
        val legacy = """
            version=1
            count=1
            currentIndex=0
            positionMs=500
            id.0=local:1
        """.trimIndent()

        assertEquals(
            PlaybackSnapshot(mediaIds = listOf("local:1"), currentIndex = 0, positionMs = 500L),
            PlaybackSnapshotCodec.decode(legacy),
        )
    }
}