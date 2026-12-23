package app.sonora.music

import app.sonora.model.Track
import app.sonora.music.playback.HomeSection
import app.sonora.music.playback.HomeSectionLayout
import app.sonora.music.playback.PlaybackUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HomeFeedTest {
    private fun track(
        id: String,
        title: String = "Song $id",
        artist: String = "Artist $id",
        album: String? = null,
    ) = Track(id = id, title = title, artist = artist, album = album)

    @Test
    fun buildsListenNowSectionsFromRealFeedAndRecents() {
        val state = PlaybackUiState(
            homeSections = listOf(
                HomeSection("Trending songs", listOf(track("t1", album = "Dawn"), track("t2")), HomeSectionLayout.CARDS),
                HomeSection("Because you listened to The Weeknd", listOf(track("a1")), HomeSectionLayout.ROWS),
                HomeSection("Energize", listOf(track("e1"), track("e2")), HomeSectionLayout.CARDS),
                HomeSection("Relax", listOf(track("r1")), HomeSectionLayout.CARDS),
            ),
            recents = listOf(track("rec1"), track("rec1"), track("rec2")),
        )

        val feed = buildHomeFeed(state)

        assertEquals(listOf("t1", "t2"), feed.topPicks.map { it.id })
        assertEquals(
            listOf("Recently Played", "Made for You", "More Like The Weeknd", "Trending songs", "Relax"),
            feed.sections.map { it.title },
        )
        assertEquals(listOf("rec1", "rec2"), feed.sections.first().tracks.map { it.id })
        assertEquals(listOf("e1", "e2"), feed.sections[1].tracks.map { it.id })
        assertEquals("A little of what you love. A little of what's next.", feed.sections[1].description)
        assertEquals(listOf("a1"), feed.sections[2].tracks.map { it.id })
    }

    @Test
    fun fallsBackToRecentsAndFavoritesWhileFeedIsEmpty() {
        val state = PlaybackUiState(
            recents = listOf(track("rec1")),
            favorites = listOf(track("fav1")),
            tracks = listOf(track("local1")),
        )

        val feed = buildHomeFeed(state)

        assertEquals(listOf("rec1", "fav1"), feed.topPicks.map { it.id })
        assertEquals(listOf("Recently Played"), feed.sections.map { it.title })
    }

    @Test
    fun usesFirstFeedSectionForMadeForYouWhenNoMoodSectionExists() {
        val state = PlaybackUiState(
            homeSections = listOf(
                HomeSection("Trending songs", listOf(track("t1")), HomeSectionLayout.CARDS),
            ),
        )

        val feed = buildHomeFeed(state)

        assertEquals(listOf("Made for You"), feed.sections.map { it.title })
        assertNotNull(feed.sections.single().description)
    }
}
