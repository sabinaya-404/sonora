package app.sonora.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcLibTest {
    @Test
    fun parseSyncedLyricsReadsTimestamps() {
        val lines = parseSyncedLyrics(
            """
            [00:12.50]First line
            [01:05]Second line
            not a lyric line
            [02:03.250]Third line
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                SyncedLine(12_500L, "First line"),
                SyncedLine(65_000L, "Second line"),
                SyncedLine(123_250L, "Third line"),
            ),
            lines,
        )
    }
}
