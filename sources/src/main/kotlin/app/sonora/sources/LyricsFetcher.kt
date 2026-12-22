package app.sonora.sources

internal fun cleanLyricsTitle(title: String): String {
    var result = title.trim()
    var previous: String
    do {
        previous = result
        result = result
            .replace(Regex("\\s*\\([^()]*\\)\\s*$"), "")
            .replace(Regex("\\s*\\[[^\\[\\]]*\\]\\s*$"), "")
            .replace(
                Regex(
                    "(?i)\\s*[-–—|]\\s*(official\\s*)?(music\\s*)?(audio|video|lyric video|lyrics? video|visualizer|hd|hq|4k|remaster(ed)?(\\s*\\d{4})?)\\s*$",
                ),
                "",
            )
            .replace(Regex("(?i)\\s+(official\\s*)?(audio|video)\\s*$"), "")
            .trim()
    } while (result != previous)
    return result.replace(Regex("\\s+"), " ")
}

internal fun cleanLyricsArtist(artist: String): String {
    var result = artist.trim()
    result = result.replace(Regex("(?i)\\s*-\\s*topic\\s*$"), "").trim()
    result = result.replace(Regex("(?i)\\s*vevo\\s*$"), "").trim()
    return result.replace(Regex("\\s+"), " ")
}

/**
 * Tries lyrics sources in order and returns the first synced result:
 * LRCLIB exact (with duration), LRCLIB exact (no duration), KuGou, then
 * LRCLIB search best-by-duration. Falls back to the first plain or
 * instrumental result seen.
 */
class LyricsFetcher(
    private val lrcLib: LrcLibClient = LrcLibClient(),
    private val kugou: KugouClient = KugouClient(),
) {
    suspend fun fetch(title: String, artist: String, durationMs: Long): LrcLibLyrics? {
        val cleanTitle = cleanLyricsTitle(title)
        val cleanArtist = cleanLyricsArtist(artist)
        var fallback: LrcLibLyrics? = null

        fun consider(result: LrcLibLyrics?): LrcLibLyrics? {
            if (result == null) return null
            if (!result.syncedLyrics.isNullOrBlank() &&
                parseSyncedLyrics(result.syncedLyrics).isNotEmpty()
            ) {
                return result
            }
            if (fallback == null &&
                (!result.plainLyrics.isNullOrBlank() || result.instrumental)
            ) {
                fallback = result
            }
            return null
        }

        consider(lrcLib.fetch(cleanTitle, cleanArtist, durationMs))?.let { return it }
        consider(lrcLib.fetch(cleanTitle, cleanArtist, 0L))?.let { return it }
        consider(kugou.fetch(cleanTitle, cleanArtist, durationMs))?.let { return it }
        consider(lrcLib.searchBest(cleanTitle, cleanArtist, durationMs))?.let { return it }
        return fallback
    }
}
