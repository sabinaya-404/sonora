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
            listOf("Recents", "Made for You", "More Like The Weeknd", "Trending songs", "Relax"),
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
            listOf(5, 5, 2),
            trackColumns((1..12).map { track("t$it") }).map { column -> column.size },
        )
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

    @Test
    fun appendedSectionsKeepExistingKeysWhenOrderShifts() {
        val initial = PlaybackUiState(
            homeSections = listOf(
                HomeSection("Energize", listOf(track("e1")), HomeSectionLayout.CARDS),
                HomeSection("Relax", listOf(track("r1")), HomeSectionLayout.CARDS),
            ),
        )
        val relaxKeyBefore = buildHomeFeed(initial).sections.single { it.title == "Relax" }.key

        val appended = initial.copy(
            homeSections = initial.homeSections + listOf(
                HomeSection("Because you listened to X", listOf(track("b1")), HomeSectionLayout.CARDS),
                HomeSection("Relax", listOf(track("r2")), HomeSectionLayout.CARDS),
            ),
        )
        val sections = buildHomeFeed(appended).sections

        assertEquals(listOf("Made for You", "More Like X", "Relax", "Relax"), sections.map { it.title })
        assertEquals(relaxKeyBefore, sections.first { it.title == "Relax" }.key)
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
