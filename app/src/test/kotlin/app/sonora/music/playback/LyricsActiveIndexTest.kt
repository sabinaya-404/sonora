package app.sonora.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsActiveIndexTest {
    private val lines = listOf(
        LyricLine(10_000L, "one"),
        LyricLine(20_000L, "two"),
        LyricLine(30_000L, "three"),
    )

    @Test
    fun `before first line is none`() {
        assertEquals(-1, activeLyricIndex(lines, 0L))
        assertEquals(-1, activeLyricIndex(lines, 9_999L))
    }

    @Test
    fun `picks last line at or before position`() {
        assertEquals(0, activeLyricIndex(lines, 10_000L))
        assertEquals(1, activeLyricIndex(lines, 25_000L))
        assertEquals(2, activeLyricIndex(lines, 90_000L))
    }

    @Test
    fun `plain lines have no active index`() {
        val plain = listOf(LyricLine(null, "a"), LyricLine(null, "b"))
        assertEquals(-1, activeLyricIndex(plain, 60_000L))
    }
}
