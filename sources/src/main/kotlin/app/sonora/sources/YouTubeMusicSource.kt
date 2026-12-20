package app.sonora.sources

import app.sonora.model.SearchPage
import app.sonora.model.SearchResult
import app.sonora.model.SourceCapabilities
import app.sonora.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/**
 * YouTube Music via the unofficial InnerTube API.
 *
 * Search uses the WEB_REMIX (music.youtube.com) client. Playback formats use the
 * ANDROID_VR client, which currently returns direct (unciphered) audio URLs
 * without cookies or a PO token. Both routes are known to change without notice.
 */
class YouTubeMusicSource(
    private val getter: (url: String, headers: Map<String, String>) -> String = ::httpGet,
    private val poster: (url: String, body: String, headers: Map<String, String>) -> String = ::httpPost,
) : MusicSource {

    override val id: String = ID
    override val displayName: String = "YouTube Music"
    override val capabilities: SourceCapabilities = SourceCapabilities(
        search = true,
        playback = true,
        lyrics = false,
        offline = false,
    )
    override val isAvailable: Boolean = true

    override suspend fun search(query: String, limit: Int): SearchPage {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || limit <= 0) return SearchPage(emptyList())

        val body = buildJsonObject {
            put("context", clientContext(WEB_CLIENT_NAME, WEB_CLIENT_VERSION, mobile = true))
            put("query", trimmed)
            put("params", SONGS_PARAMS)
        }.toString()
        val headers = mapOf(
            "Content-Type" to "application/json",
            "User-Agent" to WEB_USER_AGENT,
            "Origin" to "https://music.youtube.com",
            "Referer" to "https://music.youtube.com/",
            "x-youtube-client-name" to "67",
            "x-youtube-client-version" to WEB_CLIENT_VERSION,
        )
        val response = parse(
            poster("$MUSIC_BASE/youtubei/v1/search?key=$WEB_API_KEY&prettyPrint=false", body, headers),
        )

        val items = mutableListOf<SearchResult>()
        val seenVideoIds = mutableSetOf<String>()
        for (renderer in findRenderers(response)) {
            val track = renderer.toTrack() ?: continue
            if (!seenVideoIds.add(track.id)) continue
            items += SearchResult(
                track = track,
                sourceId = ID,
                sourceDisplayName = displayName,
            )
            if (items.size >= limit) break
        }
        return SearchPage(results = items, hasNextPage = false)
    }

    override suspend fun resolveAudioStream(trackId: String): AudioStream {
        val videoId = trackId.removePrefix(PREFIX)
        var lastError: SourceException? = null
        for ((index, attempt) in VR_ATTEMPTS.withIndex()) {
            if (index > 0) Thread.sleep(750L)
            try {
                return resolveWith(attempt, videoId)
            } catch (error: SourceException) {
                lastError = error
            }
        }
        throw lastError ?: SourceException(ID, "No playable audio format for $videoId")
    }

    private data class VrAttempt(
        val clientVersion: String,
        val deviceModel: String,
    )

    private fun resolveWith(attempt: VrAttempt, videoId: String): AudioStream {
        val userAgent =
            "com.google.android.apps.youtube.vr.oculus/${attempt.clientVersion} (Linux; U; Android 14) gzip"
        val body = buildJsonObject {
            put(
                "context",
                buildJsonObject {
                    put(
                        "client",
                        buildJsonObject {
                            put("clientName", VR_CLIENT_NAME)
                            put("clientVersion", attempt.clientVersion)
                            put("deviceMake", "Oculus")
                            put("deviceModel", attempt.deviceModel)
                            put("osName", "Android")
                            put("osVersion", "14")
                            put("hl", "en")
                            put("gl", "US")
                            put("platform", "MOBILE")
                        },
                    )
                },
            )
            put("videoId", videoId)
            put("racyCheckOk", true)
            put("contentCheckOk", true)
        }.toString()
        val headers = mapOf(
            "Content-Type" to "application/json",
            "User-Agent" to userAgent,
            "x-youtube-client-name" to "28",
            "x-youtube-client-version" to attempt.clientVersion,
        )
        val response = parse(
            poster("$WWW_BASE/youtubei/v1/player?key=$VR_API_KEY&prettyPrint=false", body, headers),
        )

        val status = response["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
        if (status != "OK") {
            val reason = response["playabilityStatus"]?.jsonObject?.get("reason")?.jsonPrimitive?.contentOrNull
            throw SourceException(ID, "Playback unavailable for $videoId: $status ${reason.orEmpty()}".trim())
        }

        val formats = response["streamingData"]
            ?.jsonObject?.get("adaptiveFormats")
            ?.jsonArray
            ?: throw SourceException(ID, "No streaming formats for $videoId")

        val audioFormats = formats.mapNotNull { element ->
            val format = element.jsonObject
            val mime = format["mimeType"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val url = format["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            AudioFormatCandidate(
                itag = format["itag"]?.jsonPrimitive?.intOrNull,
                bitrate = format["bitrate"]?.jsonPrimitive?.longOrNull ?: 0L,
                mimeType = mime.substringBefore(";").trim(),
                url = url,
            )
        }
        val best = audioFormats.firstOrNull { it.itag == PREFERRED_OPUS_ITAG }
            ?: audioFormats.firstOrNull { it.itag == PREFERRED_M4A_ITAG }
            ?: audioFormats.maxByOrNull { it.bitrate }
            ?: throw SourceException(ID, "No playable audio format for $videoId")
        return AudioStream(url = best.url, mimeType = best.mimeType)
    }

    suspend fun fetchBotGuardChallenge(): BotGuardChallenge {
        val html = getter(
            "https://www.youtube.com",
            mapOf(
                "User-Agent" to MAC_USER_AGENT,
                "Accept-Language" to "en-US,en;q=0.7",
            ),
        )
        val visitorData = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""")
            .find(html)?.groupValues?.get(1)
        val attestation = Regex("""window\.ytAtN\(\s*(\{[\s\S]*?\})\s*\)""")
            .find(html)?.groupValues?.get(1)
            ?: throw SourceException(ID, "BotGuard challenge not found in YouTube page")
        val root = parseLooseJson(attestation)
        val challenge = root["R"]?.jsonObject?.get("bgChallenge")?.jsonObject
            ?: findBgChallenge(root)
            ?: throw SourceException(ID, "BotGuard challenge missing from YouTube page")
        val program = challenge["program"]?.jsonPrimitive?.contentOrNull
            ?: throw SourceException(ID, "BotGuard program missing")
        val globalName = challenge["globalName"]?.jsonPrimitive?.contentOrNull
            ?: throw SourceException(ID, "BotGuard global name missing")
        val interpreterUrl = challenge["interpreterUrl"]
            ?.let { findFirstString(it) }
            ?: throw SourceException(ID, "BotGuard interpreter URL missing")
        return BotGuardChallenge(
            program = program,
            globalName = globalName,
            interpreterUrl = interpreterUrl,
            visitorData = visitorData,
        )
    }

    suspend fun fetchIntegrityToken(botguardResponse: String): String {
        val body = buildJsonArray {
            add(JsonPrimitive(WAA_REQUEST_KEY))
            add(JsonPrimitive(botguardResponse))
        }.toString()
        val headers = mapOf(
            "Content-Type" to "application/json+protobuf",
            "x-goog-api-key" to WAA_API_KEY,
            "x-user-agent" to "grpc-web-javascript/0.1",
            "User-Agent" to MAC_USER_AGENT,
        )
        val response = poster("https://www.youtube.com/api/jnn/v1/GenerateIT", body, headers)
        val token = parseArray(response).firstOrNull()?.jsonPrimitive?.contentOrNull
            ?: throw SourceException(ID, "Integrity token missing from response")
        return token
    }

    private data class AudioFormatCandidate(
        val itag: Int?,
        val bitrate: Long,
        val mimeType: String,
        val url: String,
    )

    private fun JsonObject.toTrack(): Track? {
        val videoId = findVideoId(this) ?: return null
        val columns = flexColumnTexts()
        val title = columns.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val second = columns.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        val segments = second.split("•").map { it.trim() }.filter { it.isNotEmpty() }
        val first = segments.firstOrNull() ?: return null
        if (first in NON_SONG_MARKERS) return null

        var artist: String
        var album: String? = null
        var durationMs = findDurationMs(fixedColumnTexts())
        if (first == "Song") {
            artist = segments.drop(1).joinToString(" • ")
            if (durationMs == null) durationMs = segments.lastOrNull()?.let(::parseDurationMs)
        } else {
            val parsedDuration = segments.lastOrNull()?.let(::parseDurationMs) ?: return null
            durationMs = parsedDuration
            artist = first
            album = segments.drop(1).dropLast(1).joinToString(" • ").takeIf { it.isNotBlank() }
        }
        if (artist.isBlank()) artist = "Unknown artist"

        return Track(
            id = PREFIX + videoId,
            title = title,
            artist = artist,
            album = album,
            artworkUri = findThumbnailUrl(),
            durationMs = durationMs ?: 0L,
        )
    }

    private fun JsonObject.flexColumnTexts(): List<String> =
        (this["flexColumns"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty().mapNotNull { column ->
            column.jsonObject["musicResponsiveListItemFlexColumnRenderer"]
                ?.jsonObject?.get("text")
                ?.jsonObject?.get("runs")
                ?.jsonArray
                ?.joinToString(separator = "") { run ->
                    run.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                }
                ?.takeIf { it.isNotBlank() }
        }

    private fun JsonObject.fixedColumnTexts(): List<String> =
        (this["fixedColumns"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty().mapNotNull { column ->
            column.jsonObject["musicResponsiveListItemFixedColumnRenderer"]
                ?.jsonObject?.get("text")
                ?.jsonObject?.get("runs")
                ?.jsonArray
                ?.joinToString(separator = "") { run ->
                    run.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                }
                ?.takeIf { it.isNotBlank() }
        }

    private fun JsonObject.findThumbnailUrl(): String? {
        val thumbnails = this["thumbnail"]
            ?.jsonObject?.get("musicThumbnailRenderer")
            ?.jsonObject?.get("thumbnail")
            ?.jsonObject?.get("thumbnails")
            ?.jsonArray
            ?: return null
        return thumbnails.lastOrNull()
            ?.jsonObject?.get("url")
            ?.jsonPrimitive?.contentOrNull
    }

    companion object {
        const val ID = "youtube_music"
        const val PREFIX = "yt:"

        private const val MUSIC_BASE = "https://music.youtube.com"
        private const val WWW_BASE = "https://www.youtube.com"
        private const val WEB_API_KEY = "AIzaSyAO_FJ2SlqU8QSTEHLGCilw_Y9_11qcW8I"
        private const val VR_API_KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
        private const val MAC_USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36(KHTML, like Gecko)"
        private const val WAA_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val WAA_REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val WEB_CLIENT_NAME = "WEB_REMIX"
        private const val WEB_CLIENT_VERSION = "1.20250204.01.00"
        private const val VR_CLIENT_NAME = "ANDROID_VR"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; 2201117TG) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
        private val VR_ATTEMPTS = listOf(
            VrAttempt(clientVersion = "1.65.10", deviceModel = "Quest 3"),
            VrAttempt(clientVersion = "1.69.10", deviceModel = "Quest 3"),
            VrAttempt(clientVersion = "1.65.10", deviceModel = "Quest 2"),
        )
        private const val SONGS_PARAMS = "EgWKAQIIAWoOEAMQBBAJEAMQBBAJEAoQQB"
        private const val PREFERRED_OPUS_ITAG = 251
        private const val PREFERRED_M4A_ITAG = 140

        private val NON_SONG_MARKERS = setOf("Video", "Episode", "Album", "Artist", "Playlist", "Profile", "Podcast")
        private val DURATION_REGEX = Regex("^(\\d+):([0-5]\\d)(?::([0-5]\\d))?$")

        private fun clientContext(name: String, version: String, mobile: Boolean) = buildJsonObject {
            put(
                "client",
                buildJsonObject {
                    put("clientName", name)
                    put("clientVersion", version)
                    put("hl", "en")
                    put("gl", "US")
                    put("platform", if (mobile) "MOBILE" else "DESKTOP")
                },
            )
        }

        private fun parse(body: String): JsonObject = try {
            Json.parseToJsonElement(body).jsonObject
        } catch (error: Exception) {
            throw SourceException(ID, "Invalid response from YouTube Music", error)
        }

        private fun findRenderers(
            element: JsonElement,
            out: MutableList<JsonObject> = mutableListOf(),
        ): MutableList<JsonObject> {
            when (element) {
                is JsonObject -> {
                    element["musicResponsiveListItemRenderer"]?.let { out += it.jsonObject }
                    element.values.forEach { findRenderers(it, out) }
                }
                is JsonArray -> element.forEach { findRenderers(it, out) }
                else -> Unit
            }
            return out
        }

        private fun findVideoId(element: JsonElement): String? {
            when (element) {
                is JsonObject -> {
                    val watch = element["watchEndpoint"]?.jsonObject
                    watch?.get("videoId")?.jsonPrimitive?.contentOrNull?.let { return it }
                    element.values.forEach { value -> findVideoId(value)?.let { return it } }
                }
                is JsonArray -> {
                    element.forEach { item -> findVideoId(item)?.let { return it } }
                }
                else -> Unit
            }
            return null
        }

        private fun findDurationMs(texts: List<String>): Long? =
            texts.firstNotNullOfOrNull { text -> text.split("•").lastOrNull()?.trim()?.let(::parseDurationMs) }

        private fun parseDurationMs(text: String): Long? {
            val match = DURATION_REGEX.matchEntire(text.trim()) ?: return null
            val groups = match.groupValues
            return if (groups[3].isNotEmpty()) {
                ((groups[1].toLong() * 60L + groups[2].toLong()) * 60L + groups[3].toLong()) * 1_000L
            } else {
                (groups[1].toLong() * 60L + groups[2].toLong()) * 1_000L
            }
        }

        private fun parseArray(body: String): JsonArray = try {
            Json.parseToJsonElement(body).jsonArray
        } catch (error: Exception) {
            throw SourceException(ID, "Invalid response from YouTube Music", error)
        }

        private fun findBgChallenge(element: JsonElement): JsonObject? {
            when (element) {
                is JsonObject -> {
                    element["bgChallenge"]?.let { return it.jsonObject }
                    element.values.forEach { value -> findBgChallenge(value)?.let { return it } }
                }
                is JsonArray -> {
                    element.forEach { item -> findBgChallenge(item)?.let { return it } }
                }
                else -> Unit
            }
            return null
        }

        private fun findFirstString(element: JsonElement): String? {
            when (element) {
                is JsonObject -> {
                    element.values.forEach { value -> findFirstString(value)?.let { return it } }
                }
                is JsonArray -> {
                    element.forEach { item -> findFirstString(item)?.let { return it } }
                }
                is JsonPrimitive -> return element.contentOrNull
            }
            return null
        }

        private fun parseLooseJson(text: String): JsonObject {
            var jsonText = Regex("""\\x([0-9A-Fa-f]{2})""").replace(text) { match ->
                match.groupValues[1].toInt(16).toChar().toString()
            }
            jsonText = jsonText.replace(Regex(",\\s*([}\\]])"), "$1")
            jsonText = Regex("""'((?:[^'\\]|\\[\s\S])*)'""").replace(jsonText) { match ->
                val inner = match.groupValues[1]
                    .replace("\\'", "'")
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                "\"$inner\""
            }
            jsonText = Regex("""([{,]\s*)([a-zA-Z0-9_$]+)\s*:""").replace(jsonText, "$1\"$2\":")
            return try {
                Json.parseToJsonElement(jsonText).jsonObject
            } catch (error: Exception) {
                throw SourceException(ID, "Invalid BotGuard challenge data", error)
            }
        }

        private fun httpGet(url: String, headers: Map<String, String>): String {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                headers.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            return try {
                val stream = if (connection.responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (connection.responseCode !in 200..299) {
                    throw SourceException(ID, "YouTube Music request failed: HTTP ${connection.responseCode}")
                }
                text
            } catch (error: SourceException) {
                throw error
            } catch (error: Exception) {
                throw SourceException(ID, "YouTube Music request failed", error)
            } finally {
                connection.disconnect()
            }
        }

        private fun httpPost(url: String, body: String, headers: Map<String, String>): String {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                headers.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            return try {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (connection.responseCode !in 200..299) {
                    throw SourceException(ID, "YouTube Music request failed: HTTP ${connection.responseCode}")
                }
                text
            } catch (error: SourceException) {
                throw error
            } catch (error: Exception) {
                throw SourceException(ID, "YouTube Music request failed", error)
            } finally {
                connection.disconnect()
            }
        }
    }
}
