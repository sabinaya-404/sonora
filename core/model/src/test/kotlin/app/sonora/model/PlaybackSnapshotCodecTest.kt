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
    fun `round-trip keeps an empty position`() {
        val snapshot = PlaybackSnapshot(listOf("local:1"), 0, 0L)

        assertEquals(snapshot, PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)))
        assertTrue(PlaybackSnapshotCodec.decode(PlaybackSnapshotCodec.encode(snapshot)) != null)
    }
}