package app.sonora.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LrcLibLyrics(
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val instrumental: Boolean,
)

/**
 * Minimal LRCLIB client: plain and timestamped lyrics for a track.
 * Returns null when LRCLIB has no match or the request fails.
 */
class LrcLibClient(
    private val baseUrl: String = "https://lrclib.net",
) {
    suspend fun fetch(title: String, artist: String, durationMs: Long): LrcLibLyrics? =
        withContext(Dispatchers.IO) {
            try {
                val durationSeconds = (durationMs / 1000L).takeIf { it > 0L }
                val query = buildString {
                    append("track_name=")
                    append(URLEncoder.encode(title, "UTF-8"))
                    append("&artist_name=")
                    append(URLEncoder.encode(artist, "UTF-8"))
                    if (durationSeconds != null) append("&duration=").append(durationSeconds)
                }
                val connection = URL("$baseUrl/api/get?$query").openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = TIMEOUT_MS
                    connection.readTimeout = TIMEOUT_MS
                    connection.setRequestProperty("User-Agent", "Sonora/0.1 (https://github.com/sabinaya-404/sonora)")
                    if (connection.responseCode != 200) return@withContext null
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseLyricsJson(body)
                } finally {
                    connection.disconnect()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        }

    private fun parseLyricsJson(body: String): LrcLibLyrics? {
        val root = runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject
        }.getOrNull() ?: return null
        fun text(key: String) = root[key]?.jsonPrimitive?.contentOrNull
        return LrcLibLyrics(
            plainLyrics = text("plainLyrics"),
            syncedLyrics = text("syncedLyrics"),
            instrumental = root["instrumental"]?.jsonPrimitive?.contentOrNull == "true",
        )
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
    }
}

data class SyncedLine(val timeMs: Long, val text: String)

private val SYNCED_LINE = Regex("""\[(\d+):(\d{2})(?:\.(\d{1,3}))?\](.*)""")

internal fun parseSyncedLyrics(text: String): List<SyncedLine> =
    text.lines().mapNotNull { line ->
        val match = SYNCED_LINE.matchEntire(line.trim()) ?: return@mapNotNull null
        val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
        val millis = match.groupValues[3].padEnd(3, '0').toLongOrNull() ?: 0L
        SyncedLine(
            timeMs = minutes * 60_000L + seconds * 1000L + millis,
            text = match.groupValues[4].trim(),
        )
    }
