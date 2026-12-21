package app.sonora.music

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchTest {
    private fun track(id: String, title: String, artist: String, album: String? = null) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
    )

    private val library = listOf(
        track("1", "Midnight City", "M83", "Hurry Up, We're Dreaming"),
        track("2", "Midnight Run", "Example Artist"),
        track("3", "Daylight", "M83"),
    )

    @Test
    fun `blank query returns everything`() {
        assertEquals(library, filterLibraryTracks(library, "  "))
    }

    @Test
    fun `matches title artist and album case-insensitively`() {
        assertEquals(listOf(library[0], library[1]), filterLibraryTracks(library, "MIDNIGHT"))
        assertEquals(listOf(library[0], library[2]), filterLibraryTracks(library, "m83"))
        assertEquals(listOf(library[0]), filterLibraryTracks(library, "hurry up"))
    }

    @Test
    fun `no match returns empty list`() {
        assertEquals(emptyList<Track>(), filterLibraryTracks(library, "zzzz"))
    }
}
