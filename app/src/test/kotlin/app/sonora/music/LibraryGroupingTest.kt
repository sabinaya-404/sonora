package app.sonora.music

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupingTest {

    private fun track(id: String, artist: String, album: String?, albumId: Long? = null) =
        Track(id = id, title = "title$id", artist = artist, album = album, albumId = albumId)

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

        assertEquals(listOf("apple", "Unknown album", "Zoo"), groups.map { it.name })
        assertEquals(listOf("2"), groups[1].tracks.map { it.id })
    }

    @Test
    fun mergeLikedTracksKeepsLocalOrderAndDropsDuplicates() {
        val local = listOf(
            Track(id = "local:1", title = "Local One", artist = "A"),
            Track(id = "yt:vid1", title = "Local Copy", artist = "A"),
        )
        val remote = listOf(
            Track(id = "yt:vid1", title = "Remote Copy", artist = "A"),
            Track(id = "yt:vid2", title = "Remote Two", artist = "B"),
            Track(id = "yt:vid2", title = "Remote Duplicate", artist = "B"),
        )

        val merged = mergeLikedTracks(local, remote)

        assertEquals(listOf("local:1", "yt:vid1", "yt:vid2"), merged.map { it.id })
        assertEquals("Local One", merged.first().title)
        assertEquals("Remote Two", merged.last().title)
    }

    @Test
    fun groupByAlbumKeepsSameNameAlbumsWithDifferentIdsSeparate() {
        val groups = groupTracksByAlbum(
            listOf(
                track("1", "A", "Greatest Hits", albumId = 10L),
                track("2", "B", "Greatest Hits", albumId = 20L),
                track("3", "A", "Greatest Hits", albumId = 10L),
            ),
        )

        assertEquals(2, groups.size)
        assertEquals(listOf("1", "3"), groups.first { it.key == "id:10" }.tracks.map { it.id })
        assertEquals(listOf("2"), groups.first { it.key == "id:20" }.tracks.map { it.id })
    }
}
