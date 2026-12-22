package app.sonora.sources

import app.sonora.model.SearchPage
import app.sonora.model.SearchResult
import app.sonora.model.SourceCapabilities
import app.sonora.model.Track
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import kotlinx.coroutines.sync.Mutex
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import kotlinx.coroutines.sync.withLock
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

/**
 * YouTube Music provider backed by NewPipeExtractor, which handles the
 * InnerTube requests, signature deciphering and throttling internally.
 */
class YouTubeMusicSource : MusicSource {
    override val id: String = ID
    override val displayName: String = "YouTube Music"
    override val capabilities: SourceCapabilities = SourceCapabilities(
        search = true,
        playback = true,
        lyrics = false,
        offline = false,
    )
    override val isAvailable: Boolean = true

    // Serializes search/next-page calls so pagination state below is never
    // read or written by two queries at once (e.g. a cancelled stale search
    // finishing after a newer one has started).
    private val searchMutex = Mutex()
    private var lastExtractor: SearchExtractor? = null
    private var lastNextPage: Page? = null

    override suspend fun search(query: String, limit: Int): SearchPage =
        search(query, limit, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS)

    suspend fun search(query: String, limit: Int, contentFilter: String): SearchPage =
        searchMutex.withLock { searchUnlocked(query, limit, contentFilter) }

    private suspend fun searchUnlocked(query: String, limit: Int, contentFilter: String): SearchPage {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || limit <= 0) return SearchPage(emptyList())

        NewPipeRuntime.ensureInitialized()
        val service = ServiceList.YouTube
        return try {
            val handler = service.searchQHFactory.fromQuery(trimmed, listOf(contentFilter), "")
            val extractor = service.getSearchExtractor(handler)
            extractor.fetchPage()
            val page = extractor.initialPage
            lastExtractor = extractor
            lastNextPage = page.nextPage
            page.items.toSearchPage(limit, page.nextPage != null)
        } catch (error: ExtractionException) {
            throw SourceException(id, "YouTube Music search failed", error)
        } catch (error: IOException) {
            throw SourceException(id, "YouTube Music search failed", error)
        }
    }

    override suspend fun searchNextPage(): SearchPage =
        searchMutex.withLock { nextPageUnlocked() }

    private suspend fun nextPageUnlocked(): SearchPage {
        val extractor = lastExtractor ?: return SearchPage(emptyList())
        val nextPage = lastNextPage ?: return SearchPage(emptyList())
        return try {
            val page = extractor.getPage(nextPage)
            lastNextPage = page.nextPage
            page.items.toSearchPage(Int.MAX_VALUE, page.nextPage != null)
        } catch (error: ExtractionException) {
            throw SourceException(id, "YouTube Music search failed", error)
        } catch (error: IOException) {
            throw SourceException(id, "YouTube Music search failed", error)
        }
    }

    private fun List<org.schabi.newpipe.extractor.InfoItem>.toSearchPage(
        limit: Int,
        hasNextPage: Boolean,
    ): SearchPage {
        val results = filterIsInstance<StreamInfoItem>()
            .mapNotNull { item -> item.toTrack() }
            .distinctBy { track -> track.id }
            .take(limit)
            .map { track ->
                SearchResult(track = track, sourceId = id, sourceDisplayName = displayName)
            }
        return SearchPage(results = results, hasNextPage = hasNextPage)
    }

    suspend fun trendingSongs(limit: Int): List<Track> {
        val page = search(TRENDING_QUERY, limit * 3)
        return page.results
            .map { result -> result.track }
            .filter { track -> !track.isTrendingSpam() }
            .distinctBy { track -> track.id }
            .take(limit)
    }

    override suspend fun resolveAudioStream(trackId: String): AudioStream {
        NewPipeRuntime.ensureInitialized()
        val videoId = trackId.removePrefix(PREFIX)
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, "$WATCH_URL$videoId")
            val candidates = info.audioStreams.filter { stream -> stream.content.isNotBlank() }
            val progressive = candidates.filter { stream ->
                stream.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
            }
            val best = (progressive.ifEmpty { candidates })
                .maxByOrNull { stream -> stream.averageBitrate }
                ?: throw SourceException(id, "No audio stream available for $videoId")
            val codecName = best.codec?.substringBefore(".")?.uppercase()
                ?.takeIf { name -> name.isNotBlank() && name != "UNKNOWN" }
                ?: best.format?.mimeType?.substringAfter("/")?.uppercase()
            val infoLabel = buildList {
                codecName?.let { name -> add(name) }
                best.itagItem?.sampleRate?.takeIf { rate -> rate > 0 }?.let { rate ->
                    add(String.format(java.util.Locale.US, "%.1f kHz", rate / 1000f))
                }
                if (best.averageBitrate > 0) add("${best.averageBitrate} kbps")
            }.joinToString(" · ").takeIf { label -> label.isNotBlank() }
            return AudioStream(
                url = best.content,
                mimeType = best.format?.mimeType ?: "audio/webm",
                infoLabel = infoLabel,
            )
        } catch (error: ExtractionException) {
            throw SourceException(id, "Playback unavailable for $videoId: ${error.message}", error)
        } catch (error: IOException) {
            throw SourceException(id, "Playback unavailable for $videoId", error)
        }
    }

    companion object {
        const val ID = "youtube_music"
        const val TRENDING_QUERY = "top songs this week"
        const val PREFIX = "yt:"
        const val WATCH_URL = "https://www.youtube.com/watch?v="

        fun trackId(videoId: String): String = PREFIX + videoId

        fun videoIdFromUrl(url: String): String? =
            VIDEO_ID_QUERY.find(url)?.groupValues?.get(1)
                ?: SHORT_URL.find(url)?.groupValues?.get(1)

        private val VIDEO_ID_QUERY = Regex("""[?&]v=([A-Za-z0-9_-]{11})""")
        private val SHORT_URL = Regex("""youtu\.be/([A-Za-z0-9_-]{11})""")
    }
}

internal fun Track.isTrendingSpam(): Boolean {
    if (durationMs > MAX_TRENDING_DURATION_MS) return true
    val normalizedTitle = title.lowercase()
    return TRENDING_SPAM_MARKERS.any { marker -> marker in normalizedTitle }
}

private const val MAX_TRENDING_DURATION_MS = 600_000L

private val TRENDING_SPAM_MARKERS = listOf(
    "top 100",
    "top hits",
    "collection",
    "compilation",
    "playlist",
    "karaoke",
    "bass boosted",
    "full album",
    "nonstop",
    "1 hour",
    "2 hours",
    "3 hours",
    "24/7",
)

internal fun StreamInfoItem.toTrack(): Track? {
    val videoId = YouTubeMusicSource.videoIdFromUrl(url) ?: return null
    val trackTitle = name.takeIf { it.isNotBlank() } ?: return null
    val trackArtist = uploaderName?.takeIf { it.isNotBlank() } ?: "Unknown artist"
    return Track(
        id = YouTubeMusicSource.trackId(videoId),
        title = trackTitle,
        artist = trackArtist,
        artworkUri = thumbnails.maxByOrNull { image -> image.width }?.url,
        durationMs = if (duration > 0L) duration * 1_000L else 0L,
    )
}
