package app.sonora.music.media

import app.sonora.model.AudioTrackFields
import app.sonora.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalMusicRepositoryTest {
    private class FakeSource(
        private val tracks: List<AudioTrackFields>,
    ) : AudioTrackSource {
        override fun query(
            selection: String?,
            selectionArgs: Array<String>?,
        ): List<AudioTrackFields> = tracks
    }

    private fun field(id: Long, title: String) = AudioTrackFields(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        durationMs = 1_000L,
        trackNumber = id.toInt(),
        discNumber = 1,
        audioUri = "content://media/external/audio/media/$id",
    )

    @Test
    fun `scan maps fields to tracks`() = runBlocking {
        val repository = LocalMusicRepository(
            FakeSource(listOf(field(1, "One"), field(2, "Two"))),
        )

        val tracks = repository.scan()

        assertEquals(2, tracks.size)
        assertEquals("local:1", tracks[0].id)
        assertEquals("One", tracks[0].title)
        assertEquals("content://media/external/audio/media/1", tracks[0].audioUri)
        assertEquals("local:2", tracks[1].id)
    }

    @Test
    fun `load restores the requested order and ignores missing ids`() = runBlocking {
        val repository = LocalMusicRepository(
            FakeSource(listOf(field(1, "One"), field(2, "Two"), field(3, "Three"))),
        )

        val tracks = repository.load(listOf("local:3", "local:1", "local:99"))

        assertEquals(listOf("local:3", "local:1"), tracks.map { it.id })
        assertEquals("Three", tracks[0].title)
        assertEquals("One", tracks[1].title)
    }

    @Test
    fun `load with no ids returns an empty list`() = runBlocking {
        val repository = LocalMusicRepository(FakeSource(listOf(field(1, "One"))))

        assertEquals(emptyList<Track>(), repository.load(emptyList()))
    }
}