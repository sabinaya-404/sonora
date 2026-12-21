package app.sonora.music.playback

import app.sonora.model.PlaybackSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapshotWriterTest {
    private fun snapshot(id: String, positionMs: Long = 0L) =
        PlaybackSnapshot(mediaIds = listOf(id), currentIndex = 0, positionMs = positionMs)

    @Test
    fun `identical snapshots are written once`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter { snapshot -> written += snapshot }

        val first = snapshot("a", 1_000L)
        writer.save(first)
        writer.save(first.copy())

        assertEquals(listOf(first), written)
    }

    @Test
    fun `changed snapshot is written again`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter { snapshot -> written += snapshot }

        writer.save(snapshot("a", 1_000L))
        writer.save(snapshot("a", 2_000L))

        assertEquals(2, written.size)
    }

    @Test
    fun `newer snapshot is not overwritten by older concurrent save`() = runBlocking {
        val written = mutableListOf<PlaybackSnapshot>()
        val writer = SnapshotWriter { snapshot ->
            written += snapshot
            Thread.sleep(50)
        }
        val older = snapshot("older")
        val newer = snapshot("newer")

        val first = launch(Dispatchers.Default) { writer.save(older) }
        Thread.sleep(10)
        val second = launch(Dispatchers.Default) { writer.save(newer) }
        joinAll(first, second)

        assertEquals(listOf(older, newer), written)
    }
}
