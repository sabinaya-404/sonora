package app.sonora.music.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import app.sonora.sources.AudioStream
import app.sonora.sources.SourceException
import app.sonora.sources.YouTubeMusicSource
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * Routes `ytstream://<videoId>` URIs to a freshly resolved YouTube audio URL,
 * retrying resolution once when the stream URL has expired (HTTP 403).
 * All other schemes delegate unchanged.
 */
const val YT_STREAM_SCHEME = "ytstream"

private const val STREAM_OPEN_ATTEMPTS = 2

@UnstableApi
class ResolvingDataSource(
    private val delegate: DataSource,
    private val httpFactory: DataSource.Factory,
    private val resolveStream: suspend (String) -> AudioStream = { videoId ->
        YouTubeMusicSource().resolveAudioStream(videoId)
    },
) : DataSource {
    private var activeSource: DataSource = delegate
    private val transferListeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        delegate.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        if (uri.scheme != SCHEME) {
            activeSource = delegate
            return delegate.open(dataSpec)
        }
        val videoId = uri.host ?: throw IOException("Missing video id in $uri")
        return runBlocking {
            openResolvedStream(videoId, resolveStream, cache = streamUrlCache) { stream ->
                val httpSource = httpFactory.createDataSource()
                transferListeners.forEach { listener -> httpSource.addTransferListener(listener) }
                activeSource = httpSource
                httpSource.open(dataSpec.buildUpon().setUri(stream.url).build())
            }
        }
    }

    override fun read(readBuffer: ByteArray, offset: Int, length: Int): Int =
        activeSource.read(readBuffer, offset, length)

    override fun close() = activeSource.close()

    override fun getUri() = activeSource.uri

    override fun getResponseHeaders() = activeSource.responseHeaders

    companion object {
        const val SCHEME = YT_STREAM_SCHEME
        private const val TIMEOUT_MS = 15_000

        internal val streamUrlCache = StreamUrlCache()

        @UnstableApi
        fun createFactory(context: android.content.Context): DataSource.Factory {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(
                    mapOf(
                        "User-Agent" to
                            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 14) gzip",
                    ),
                )
                .setConnectTimeoutMs(TIMEOUT_MS)
                .setReadTimeoutMs(TIMEOUT_MS)
            val delegateFactory = DefaultDataSource.Factory(context, httpFactory)
            return DataSource.Factory {
                ResolvingDataSource(delegateFactory.createDataSource(), httpFactory)
            }
        }
    }
}

internal class StreamUrlCache(
    private val ttlMs: Long = 30 * 60 * 1000L,
    private val maxEntries: Int = 128,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(val url: String, val expiresAtMs: Long, val label: String? = null)

    private val entries = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    private fun liveEntry(videoId: String): Entry? {
        val entry = entries[videoId] ?: return null
        if (nowMs() >= entry.expiresAtMs) {
            entries.remove(videoId, entry)
            return null
        }
        return entry
    }

    fun get(videoId: String): String? = liveEntry(videoId)?.url

    fun getLabel(videoId: String): String? = liveEntry(videoId)?.label

    fun put(videoId: String, url: String, label: String? = null) {
        while (entries.size >= maxEntries) {
            val victim = entries.minByOrNull { (_, entry) -> entry.expiresAtMs }?.key ?: break
            entries.remove(victim)
        }
        entries[videoId] = Entry(url, nowMs() + ttlMs, label)
    }

    fun invalidate(videoId: String) {
        entries.remove(videoId)
    }
}

internal suspend fun openResolvedStream(
    videoId: String,
    resolve: suspend (String) -> AudioStream,
    cache: StreamUrlCache? = null,
    openHttp: suspend (AudioStream) -> Long,
): Long {
    var lastForbidden: IOException? = null
    repeat(STREAM_OPEN_ATTEMPTS) {
        val cachedUrl = cache?.get(videoId)
        val stream = if (cachedUrl != null) {
            AudioStream(cachedUrl, "", cache.getLabel(videoId))
        } else {
            try {
                resolve(videoId)
            } catch (error: SourceException) {
                throw IOException(error.message, error)
            }
        }
        try {
            val length = openHttp(stream)
            if (cachedUrl == null) cache?.put(videoId, stream.url, stream.infoLabel)
            return length
        } catch (error: HttpDataSource.InvalidResponseCodeException) {
            if (error.responseCode != 403) throw error
            cache?.invalidate(videoId)
            lastForbidden = error
        }
    }
    throw lastForbidden ?: IOException("Could not open stream for $videoId")
}
