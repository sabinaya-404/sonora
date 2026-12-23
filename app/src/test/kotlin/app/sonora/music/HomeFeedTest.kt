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

    @Test
    fun artworkBlendPicksVibrantAndShadowColorsFromPixels() {
        fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        val pixels = intArrayOf(
            argb(255, 0, 0), argb(200, 50, 0), // saturated reds
            argb(10, 10, 12), argb(20, 20, 20), // dark pixels
        )

        val blend = artworkBlendFromPixels(pixels)

        assertNotNull(blend)
        blend!!
        assertTrue("vibrant should be reddish, was $blend", blend.vibrant.red > blend.vibrant.green + 0.3f)
        assertTrue(blend.shadow.red < 0.2f && blend.shadow.green < 0.2f)
    }

    @Test
    fun artworkBlendReturnsNullForEmptyPixelsAndFallsBackToAverage() {
        assertNull(artworkBlendFromPixels(intArrayOf()))
        val gray = (0xFF shl 24) or (128 shl 16) or (128 shl 8) or 128
        val blend = artworkBlendFromPixels(intArrayOf(gray))!!
        assertEquals(blend.average, blend.vibrant)
        assertTrue(abs(blend.shadow.red - blend.average.red * 0.4f) < 0.001f)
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
