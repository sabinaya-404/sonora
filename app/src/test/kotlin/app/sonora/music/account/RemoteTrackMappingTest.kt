package app.sonora.music.account

import app.sonora.account.RemoteHomeSection
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibraryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteTrackMappingTest {
    @Test
    fun mapsRemoteSongToYouTubeTrack() {
        val item =
            RemoteLibraryItem(
                kind = RemoteItemKind.SONG,
                id = "vid00000001",
                title = "Song One",
                artists = listOf("Artist A", "Artist B"),
                album = "Album X",
                thumbnailUrl = "https://img/song.jpg",
                durationSeconds = 225,
            )

        val track = item.toTrack()

        assertEquals("yt:vid00000001", track?.id)
        assertEquals("Song One", track?.title)
        assertEquals("Artist A, Artist B", track?.artist)
        assertEquals("Album X", track?.album)
        assertEquals("https://img/song.jpg", track?.artworkUri)
        assertEquals(225_000L, track?.durationMs)
    }

    @Test
    fun usesFallbacksForMissingMetadata() {
        val track =
            RemoteLibraryItem(
                kind = RemoteItemKind.SONG,
                id = "vid2",
                title = " ",
            ).toTrack()

        assertEquals("Untitled", track?.title)
        assertEquals("Unknown artist", track?.artist)
        assertNull(track?.album)
        assertEquals(0L, track?.durationMs)
    }

    @Test
    fun ignoresNonSongAndBlankIds() {
        assertNull(RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "PL1", title = "List").toTrack())
        assertNull(RemoteLibraryItem(RemoteItemKind.SONG, id = " ", title = "Blank").toTrack())
    }

    @Test
    fun mapsHomeShelfSongsToTracksAndPreservesAllItemsInOrder() {
        val songsOnly =
            RemoteHomeSection(
                title = "Quick picks",
                items =
                    listOf(
                        RemoteLibraryItem(RemoteItemKind.SONG, id = "vid1", title = "One"),
                        RemoteLibraryItem(RemoteItemKind.ALBUM, id = "MPREb_x", title = "Album"),
                        RemoteLibraryItem(RemoteItemKind.SONG, id = "vid2", title = "Two"),
                    ),
            )
        val albumsOnly =
            RemoteHomeSection(
                title = "New releases",
                items = listOf(RemoteLibraryItem(RemoteItemKind.ALBUM, id = "MPREb_y", title = "Album")),
            )

        val section = songsOnly.toHomeSection()

        assertEquals("Quick picks", section?.title)
        assertEquals(listOf("yt:vid1", "yt:vid2"), section?.tracks?.map { it.id })
        assertEquals(listOf("vid1", "MPREb_x", "vid2"), section?.remoteItems?.map { it.id })

        val albumsSection = albumsOnly.toHomeSection()
        assertEquals("New releases", albumsSection?.title)
        assertEquals(emptyList<String>(), albumsSection?.tracks?.map { it.id })
        assertEquals(listOf("MPREb_y"), albumsSection?.remoteItems?.map { it.id })
    }
}
