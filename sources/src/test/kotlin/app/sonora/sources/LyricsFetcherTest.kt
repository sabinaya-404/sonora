package app.sonora.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsFetcherTest {
    @Test
    fun cleanTitleStripsSuffixes() {
        assertEquals("Devil Eyes", cleanLyricsTitle("Devil Eyes (Official Audio)"))
        assertEquals("Song", cleanLyricsTitle("Song [Official Music Video]"))
        assertEquals("Song", cleanLyricsTitle("Song - Official Video"))
        assertEquals("Song", cleanLyricsTitle("Song (feat. Someone) - Lyric Video"))
        assertEquals("Song", cleanLyricsTitle("Song (Live)"))
    }

    @Test
    fun cleanArtistStripsTopicAndVevo() {
        assertEquals("Hippie Sabotage", cleanLyricsArtist("Hippie Sabotage - Topic"))
        assertEquals("The Weeknd", cleanLyricsArtist("The WeekndVEVO"))
        assertEquals("Artist", cleanLyricsArtist("Artist "))
    }

    @Test
    fun syncedParserAppliesOffset() {
        val lines = parseSyncedLyrics("[offset:500]\n[00:10.00]Hello\n[00:12.00]World")
        assertEquals(10_500L, lines[0].timeMs)
        assertEquals(12_500L, lines[1].timeMs)
    }

    @Test
    fun kugouPickPrefersArtistAndDurationMatch() {
        val infos = listOf(
            KugouSongInfo("Blinding Lights The Weeknd", "Pancadão GD Som", "a", 185_000L),
            KugouSongInfo("Blinding Lights", "The Weeknd", "b", 202_000L),
            KugouSongInfo("Other Song", "The Weeknd", "c", 200_000L),
        )
        assertEquals("b", pickKugouSong(infos, "Blinding Lights", "The Weeknd", 200_000L)?.hash)
        assertNull(pickKugouSong(infos, "Missing Song", "The Weeknd", 200_000L))
    }

    @Test
    fun kugouCandidatePickPrefersSingerMatch() {
        val candidates = listOf(
            KugouCandidate("1", "k1", "arkady sevidov", 320_317L),
            KugouCandidate("2", "k2", "Cigarettes After Sex", 256_834L),
        )
        assertEquals(
            "2",
            pickKugouCandidate(candidates, "Cigarettes After Sex", 256_000L)?.id,
        )
    }
}
