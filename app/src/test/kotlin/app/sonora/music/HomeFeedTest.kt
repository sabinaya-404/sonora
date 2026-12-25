package app.sonora.music

import androidx.compose.ui.graphics.Color
import app.sonora.model.Track
import app.sonora.music.playback.HomeSection
import app.sonora.music.playback.HomeSectionLayout
import app.sonora.music.playback.PlaybackUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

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
            listOf("Recents", "More Like The Weeknd", "Trending songs"),
            feed.sections.map { it.title },
        )
        assertEquals(listOf("rec1", "rec2"), feed.sections.first().tracks.map { it.id })
        assertEquals(listOf("a1"), feed.sections[1].tracks.map { it.id })
        assertEquals(listOf("t1", "t2"), feed.sections[2].tracks.map { it.id })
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
        assertEquals(listOf("Recents"), feed.sections.map { it.title })
    }

    @Test
    fun recentsUseTrackColumnsCappedAt20() {
        val state = PlaybackUiState(recents = (1..25).map { track("rec$it") })

        val feed = buildHomeFeed(state)
        val recents = feed.sections.single()

        assertEquals("Recents", recents.title)
        assertEquals(HomeSectionLayout.COLUMNS, recents.layout)
        assertEquals(20, recents.tracks.size)
        assertEquals(
            listOf(4, 4, 4),
            trackColumns((1..12).map { track("t$it") }).map { column -> column.size },
        )
    }

    @Test
    fun remoteRowSubtitlePrefersFullByline() {
        val typed = app.sonora.account.RemoteLibraryItem(
            kind = app.sonora.account.RemoteItemKind.SONG,
            id = "vid1",
            title = "Song",
            subtitle = "Song \u2022 Ari Abdul",
            artists = listOf("Ari Abdul"),
        )
        val plays = app.sonora.account.RemoteLibraryItem(
            kind = app.sonora.account.RemoteItemKind.SONG,
            id = "vid2",
            title = "Song 2",
            subtitle = "The Mar\u00EDas \u2022 465M plays \u2022 Submarine",
            artists = listOf("The Mar\u00EDas"),
        )

        assertEquals("Song \u2022 Ari Abdul", remoteRowSubtitle(typed))
        assertEquals("The Mar\u00EDas", remoteRowSubtitle(plays))
    }

    @Test
    fun dropsMoodSectionsAndMadeForYou() {
        val state = PlaybackUiState(
            homeSections = listOf(
                HomeSection("Trending songs", listOf(track("t1")), HomeSectionLayout.CARDS),
                HomeSection("Energize", listOf(track("e1")), HomeSectionLayout.CARDS),
                HomeSection("Relax", listOf(track("r1")), HomeSectionLayout.CARDS),
            ),
        )

        val feed = buildHomeFeed(state)

        assertEquals(listOf("Trending songs"), feed.sections.map { it.title })
        assertNull(feed.sections.single().description)
    }

    @Test
    fun ordersKnownShelvesWithPlannedLayouts() {
        fun item(id: String) =
            app.sonora.account.RemoteLibraryItem(
                kind = app.sonora.account.RemoteItemKind.PLAYLIST,
                id = id,
                title = "Item $id",
            )
        val state = PlaybackUiState(
            homeSections = listOf(
                HomeSection("From the community", emptyList(), HomeSectionLayout.CARDS, listOf(item("c1"))),
                HomeSection("Listen again", listOf(track("l1")), HomeSectionLayout.CARDS),
                HomeSection("Song mixes", emptyList(), HomeSectionLayout.CARDS, listOf(item("m1"))),
                HomeSection("Fresh drops", emptyList(), HomeSectionLayout.CARDS, listOf(item("a1"))),
                HomeSection("This year in music", emptyList(), HomeSectionLayout.CARDS, listOf(item("y1"))),
                HomeSection("Covers and remixes", listOf(track("v1")), HomeSectionLayout.CARDS),
                HomeSection("Trending songs", listOf(track("t1")), HomeSectionLayout.CARDS),
            ),
        )

        val feed = buildHomeFeed(state)

        assertEquals(
            listOf("Albums and Singles", "Song mixes", "Listen again", "This year in music", "Covers and remixes", "From the community", "Trending songs"),
            feed.sections.map { it.title },
        )
        assertEquals(HomeSectionLayout.CARDS, feed.sections[0].layout)
        assertEquals(listOf("a1"), feed.sections[0].remoteItems.map { it.id })
        assertEquals(HomeSectionLayout.COLUMNS, feed.sections[1].layout)
        assertEquals(listOf("m1"), feed.sections[1].remoteItems.map { it.id })
        assertEquals(HomeSectionLayout.COLUMNS, feed.sections[2].layout)
        assertEquals(HomeSectionLayout.CARDS, feed.sections[3].layout)
        assertEquals(HomeSectionLayout.COLUMNS, feed.sections[4].layout)
        assertEquals(HomeSectionLayout.CARDS, feed.sections[5].layout)
    }

    @Test
    fun appendedSectionsKeepExistingKeysWhenOrderShifts() {
        val initial = PlaybackUiState(
            homeSections = listOf(
                HomeSection("Trending songs", listOf(track("t1")), HomeSectionLayout.CARDS),
                HomeSection("Covers and remixes", listOf(track("c1")), HomeSectionLayout.CARDS),
            ),
        )
        val coversKeyBefore = buildHomeFeed(initial).sections.single { it.title == "Covers and remixes" }.key

        val appended = initial.copy(
            homeSections = initial.homeSections + listOf(
                HomeSection("Because you listened to X", listOf(track("b1")), HomeSectionLayout.CARDS),
                HomeSection("Covers and remixes", listOf(track("c2")), HomeSectionLayout.CARDS),
            ),
        )
        val sections = buildHomeFeed(appended).sections

        assertEquals(listOf("Covers and remixes", "More Like X", "Trending songs", "Covers and remixes"), sections.map { it.title })
        assertEquals(coversKeyBefore, sections.first { it.title == "Covers and remixes" }.key)
        assertEquals(sections.size, sections.map { it.key }.distinct().size)
    }

    @Test
    fun artworkBlendMapsSeedToCardColors() {
        val seed = ArtworkSeed(
            dominant = Color(0xFF204060),
            vibrant = Color(0xFFCC3300),
            edge = Color(0xFF101010),
        )

        val blend = artworkBlendFromSeed(seed)

        assertEquals(seed.dominant, blend.average)
        assertEquals(seed.edge, blend.shadow)
        assertTrue("accent should stay legible", luminance(blend.vibrant) >= 0.4f)
    }

    @Test
    fun adaptedSaturationKeepsNeutralArtworkNeutral() {
        assertEquals(0.05f, adaptedArtworkSaturation(0.05f, minimum = 0.4f, maximum = 0.8f), 0.0001f)
        assertEquals(0.4f, adaptedArtworkSaturation(0.2f, minimum = 0.4f, maximum = 0.8f), 0.0001f)
        assertEquals(0.8f, adaptedArtworkSaturation(0.95f, minimum = 0.4f, maximum = 0.8f), 0.0001f)
    }

    @Test
    fun editorialGradientDarkensBrightArtworkForWhiteText() {
        val bright = ArtworkBlend(
            vibrant = Color(1f, 0.9f, 0.2f),
            average = Color.White,
            shadow = Color(0.9f, 0.9f, 0.9f),
        )

        val colors = editorialGradientColors(bright)

        assertEquals(3, colors.size)
        colors.forEach { color ->
            assertTrue("gradient color $color too bright", luminance(color) <= 0.43f)
        }
        // Fallback stays the neutral card palette.
        assertEquals(3, editorialGradientColors(null).size)
    }
}
