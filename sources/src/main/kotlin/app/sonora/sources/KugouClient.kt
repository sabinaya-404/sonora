package app.sonora.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

internal data class KugouSongInfo(
    val songName: String,
    val singerName: String,
    val hash: String,
    val durationMs: Long,
)

internal data class KugouCandidate(
    val id: String,
    val accessKey: String,
    val singer: String,
    val durationMs: Long,
)

internal fun normalizeLyricsText(value: String): String =
    value.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")

internal fun pickKugouSong(
    infos: List<KugouSongInfo>,
    title: String,
    artist: String,
    durationMs: Long,
): KugouSongInfo? {
    val wantedTitle = normalizeLyricsText(title)
    val wantedArtist = normalizeLyricsText(artist)
    if (wantedTitle.isBlank()) return null
    val titled = infos.filter { info ->
        val name = normalizeLyricsText(info.songName)
        name == wantedTitle || name.contains(wantedTitle) || wantedTitle.contains(name)
    }
    if (titled.isEmpty()) return null
    return titled.maxByOrNull { info ->
        var score = 0
        val singer = normalizeLyricsText(info.singerName)
        if (wantedArtist.isNotBlank() && singer.isNotBlank() &&
            (singer.contains(wantedArtist) || wantedArtist.contains(singer))
        ) {
            score += 2
        }
        if (durationMs > 0L && info.durationMs > 0L) {
            val diff = kotlin.math.abs(info.durationMs - durationMs)
            if (diff <= 10_000L) score += 2 else if (diff <= 30_000L) score += 1
        }
        score
    }
}

internal fun pickKugouCandidate(
    candidates: List<KugouCandidate>,
    artist: String,
    durationMs: Long,
): KugouCandidate? {
    if (candidates.isEmpty()) return null
    val wantedArtist = normalizeLyricsText(artist)
    return candidates.maxByOrNull { candidate ->
        var score = 0
        val singer = normalizeLyricsText(candidate.singer)
        if (wantedArtist.isNotBlank() && singer.isNotBlank() &&
            (singer.contains(wantedArtist) || wantedArtist.contains(singer))
        ) {
            score += 2
        }
        if (durationMs > 0L && candidate.durationMs > 0L) {
            val diff = kotlin.math.abs(candidate.durationMs - durationMs)
            if (diff <= 10_000L) score += 2 else if (diff <= 30_000L) score += 1
        }
        score
    }
}

/**
 * KuGou lyrics client (the second source InnerTune also uses): song search,
 * lyric candidate search, then base64 LRC download. Returns synced lyrics in
 * `syncedLyrics`, or null when nothing confidently matches.
 */
class KugouClient {
    suspend fun fetch(title: String, artist: String, durationMs: Long): LrcLibLyrics? =
        withContext(Dispatchers.IO) {
            try {
                val keyword = URLEncoder.encode("$title $artist".trim(), "UTF-8")
                val searchBody = httpGet(
                    "http://mobilecdn.kugou.com/api/v3/search/song?format=json" +
                        "&keyword=$keyword&page=1&pagesize=10&showtype=1",
                ) ?: return@withContext null
                val infos = parseSongInfos(searchBody)
                val song = pickKugouSong(infos, title, artist, durationMs) ?: return@withContext null

                val lyricQuery = URLEncoder.encode(title, "UTF-8")
                val candidateBody = httpGet(
                    "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc" +
                        "&keyword=$lyricQuery&duration=${song.durationMs}&hash=${song.hash}",
                ) ?: return@withContext null
                val candidate = pickKugouCandidate(parseCandidates(candidateBody), artist, durationMs)
                    ?: return@withContext null

                val downloadBody = httpGet(
                    "https://lyrics.kugou.com/download?ver=1&client=pc" +
                        "&id=${candidate.id}&accesskey=${candidate.accessKey}&fmt=lrc&charset=utf8",
                ) ?: return@withContext null
                val content = parseJsonObject(downloadBody)?.get("content")
                    ?.jsonPrimitive?.contentOrNull ?: return@withContext null
                val decoded = runCatching {
                    String(Base64.getDecoder().decode(content), Charsets.UTF_8)
                }.getOrElse { content }
                if (parseSyncedLyrics(decoded).isEmpty()) return@withContext null
                LrcLibLyrics(plainLyrics = null, syncedLyrics = decoded, instrumental = false)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        }

    private fun httpGet(url: String): String? {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            if (connection.responseCode != 200) return null
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseJsonObject(body: String): JsonObject? = runCatching {
        Json.parseToJsonElement(body).jsonObject
    }.getOrNull()

    private fun parseSongInfos(body: String): List<KugouSongInfo> {
        val info = parseJsonObject(body)?.get("data")?.jsonObject
            ?.get("info") as? JsonArray ?: return emptyList()
        return info.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            fun text(key: String) = item[key]?.jsonPrimitive?.contentOrNull
            val hash = text("hash") ?: return@mapNotNull null
            KugouSongInfo(
                songName = text("songname").orEmpty(),
                singerName = text("singername").orEmpty(),
                hash = hash,
                durationMs = (text("duration")?.toLongOrNull() ?: 0L) * 1000L,
            )
        }
    }

    private fun parseCandidates(body: String): List<KugouCandidate> {
        val candidates = parseJsonObject(body)?.get("candidates") as? JsonArray
            ?: return emptyList()
        return candidates.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            fun text(key: String) = item[key]?.jsonPrimitive?.contentOrNull
            val id = text("id") ?: return@mapNotNull null
            val accessKey = text("accesskey") ?: return@mapNotNull null
            KugouCandidate(
                id = id,
                accessKey = accessKey,
                singer = text("singer").orEmpty(),
                durationMs = text("duration")?.toLongOrNull() ?: 0L,
            )
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
    }
}
