package app.sonora.music.playback

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistsStoreTest {
    private fun track(id: String) = Track(id = id, title = "Title $id", artist = "Artist")

    @Test
    fun `add appends once and ignores duplicates`() {
        val tracks = listOf(track("1"))

        assertEquals(listOf("1", "2"), addTrackToPlaylist(tracks, track("2")).map { it.id })
        assertEquals(listOf("1"), addTrackToPlaylist(tracks, track("1")).map { it.id })
    }

    @Test
    fun `remove drops only the matching track`() {
        val tracks = listOf(track("1"), track("2"), track("3"))

        assertEquals(listOf("1", "3"), removeTrackFromPlaylist(tracks, "2").map { it.id })
        assertEquals(listOf("1", "2", "3"), removeTrackFromPlaylist(tracks, "missing").map { it.id })
    }
}
