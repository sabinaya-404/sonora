package app.sonora.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackQueueTest {
    private val first = track("1")
    private val second = track("2")
    private val third = track("3")

    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        durationMs = 1_000L,
    )

    @Test
    fun `setTracks selects the first track`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second, third))

        assertEquals(listOf(first, second, third), queue.tracks)
        assertEquals(0, queue.currentIndex)
        assertEquals(first, queue.currentTrack)
        assertEquals(0L, queue.positionMs)
        assertTrue(queue.hasNext)
        assertTrue(queue.hasPrevious.not())
    }

    @Test
    fun `playTrack selects an existing track without duplicating it`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second)).playTrack(first)

        assertEquals(listOf(first, second), queue.tracks)
        assertEquals(0, queue.currentIndex)
        assertEquals(0L, queue.positionMs)
    }

    @Test
    fun `playTrack appends an unknown track`() {
        val queue = PlaybackQueue().setTracks(listOf(first)).playTrack(third)

        assertEquals(listOf(first, third), queue.tracks)
        assertEquals(1, queue.currentIndex)
        assertEquals(third, queue.currentTrack)
    }

    @Test
    fun `next and previous move the queue and reset position`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second, third), startIndex = 0, positionMs = 250L)
            .next()
            .copy(positionMs = 750L)
            .previous()

        assertEquals(0, queue.currentIndex)
        assertEquals(0L, queue.positionMs)
        assertEquals(first, queue.currentTrack)
    }

    @Test
    fun `next and previous stop at queue boundaries`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second))
        val last = queue.next()

        assertEquals(last, last.next())
        assertEquals(queue, last.previous())
    }

    @Test
    fun `remove adjusts the current index`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second, third), startIndex = 2)
        val updated = queue.remove(0)!!

        assertEquals(listOf(second, third), updated.tracks)
        assertEquals(1, updated.currentIndex)
        assertEquals(third, updated.currentTrack)
    }

    @Test
    fun `remove the current track moves to the following track`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second, third), startIndex = 1)
        val updated = queue.remove(1)!!

        assertEquals(listOf(first, third), updated.tracks)
        assertEquals(1, updated.currentIndex)
        assertEquals(third, updated.currentTrack)
    }

    @Test
    fun `removing the only track empties the queue`() {
        val queue = PlaybackQueue().setTracks(listOf(first))
        val updated = queue.remove(0)!!

        assertTrue(updated.isEmpty)
        assertEquals(-1, updated.currentIndex)
        assertNull(updated.currentTrack)
    }

    @Test
    fun `remove rejects invalid indexes`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second))

        assertNull(queue.remove(2))
        assertNull(queue.remove(-1))
    }

    @Test
    fun `snapshot round-trips queue state`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second, third), startIndex = 2, positionMs = 1_250L)

        val snapshot = queue.toSnapshot()
        assertEquals(listOf("1", "2", "3"), snapshot.mediaIds)
        assertEquals(2, snapshot.currentIndex)
        assertEquals(1_250L, snapshot.positionMs)
        assertFalse(queue.isEmpty)
        assertSame(third, queue.currentTrack)
    }

    @Test
    fun `clear returns an empty queue`() {
        val queue = PlaybackQueue().setTracks(listOf(first, second)).clear()

        assertTrue(queue.isEmpty)
        assertEquals(-1, queue.currentIndex)
        assertEquals(0L, queue.positionMs)
    }
}