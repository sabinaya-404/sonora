package app.sonora.music.playback

import app.sonora.model.PlaybackSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapshotWriterTest {
    private fun snapshot(id: String, positionMs: Long = 0L, index: Int = 0) =
        PlaybackSnapshot(mediaIds = listOf(id), currentIndex = index, positionMs = positionMs)

    @Test
    fun `identical queue snapshots are written once`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter(
            writeQueue = { snapshot -> written += snapshot },
            writePosition = { _, _ -> },
        )

        val first = snapshot("a", 1_000L)
        writer.saveQueue(first)
        writer.saveQueue(first.copy(positionMs = 9_999L, currentIndex = 0))

        assertEquals(listOf(first), written)
    }

    @Test
    fun `changed queue is written again`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter(
            writeQueue = { snapshot -> written += snapshot },
            writePosition = { _, _ -> },
        )

        writer.saveQueue(snapshot("a", 1_000L))
        writer.saveQueue(snapshot("b", 1_000L))

        assertEquals(2, written.size)
    }

    @Test
    fun `identical positions are written once`() = runBlocking {
        val written = mutableListOf<Pair<Int, Long>>()
        val writer = SnapshotWriter(
            writeQueue = {},
            writePosition = { index, position -> written += index to position },
        )

        writer.savePosition(2, 1_000L)
        writer.savePosition(2, 1_000L)
        writer.savePosition(2, 2_000L)

        assertEquals(listOf(2 to 1_000L, 2 to 2_000L), written)
    }

    @Test
    fun `newer queue snapshot is not overwritten by older concurrent save`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter(
            writeQueue = { snapshot ->
                written += snapshot
                Thread.sleep(50)
            },
            writePosition = { _, _ -> },
        )
        val older = snapshot("older")
        val newer = snapshot("newer")

        val first = launch(Dispatchers.Default) { writer.saveQueue(older) }
        Thread.sleep(10)
        val second = launch(Dispatchers.Default) { writer.saveQueue(newer) }
        joinAll(first, second)

        assertEquals(listOf(older, newer), written)
    }
}
