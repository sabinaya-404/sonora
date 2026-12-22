package app.sonora.music

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupingTest {

    private fun track(id: String, artist: String, album: String?) =
        Track(id = id, title = "title$id", artist = artist, album = album)

    @Test
    fun groupByArtistSortsAndFallsBackForBlankArtist() {
        val groups = groupTracksByArtist(
            listOf(
                track("1", "The Weeknd", "After Hours"),
                track("2", "", null),
                track("3", "The Weeknd", "Dawn FM"),
                track("4", "adele", "25"),
            ),
        )

        assertEquals(listOf("adele", "The Weeknd", "Unknown artist"), groups.map { it.first })
        assertEquals(listOf("1", "3"), groups[1].second.map { it.id })
    }

    @Test
    fun sortAlbumTracksOrdersByDiscThenTrackNumberThenTitle() {
        val album = listOf(
            Track(id = "3", title = "Third", artist = "A", trackNumber = 3, discNumber = 1),
            Track(id = "1", title = "First", artist = "A", trackNumber = 1, discNumber = 1),
            Track(id = "2", title = "Second", artist = "A", trackNumber = 2, discNumber = 1),
            Track(id = "4", title = "Disc Two Opener", artist = "A", trackNumber = 1, discNumber = 2),
            Track(id = "5", title = "Untracked", artist = "A"),
        )

        assertEquals(listOf("1", "2", "3", "4", "5"), sortAlbumTracks(album).map { it.id })
    }

    @Test
    fun groupByAlbumSortsAndFallsBackForNullAlbum() {
        val groups = groupTracksByAlbum(
            listOf(
                track("1", "A", "Zoo"),
                track("2", "B", null),
                track("3", "A", "apple"),
            ),
        )

        assertEquals(listOf("apple", "Unknown album", "Zoo"), groups.map { it.first })
        assertEquals(listOf("2"), groups[1].second.map { it.id })
    }
}
