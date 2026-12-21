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
            openResolvedStream(videoId, resolveStream) { stream ->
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
        const val SCHEME = "ytstream"
        private const val TIMEOUT_MS = 15_000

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

internal suspend fun openResolvedStream(
    videoId: String,
    resolve: suspend (String) -> AudioStream,
    openHttp: suspend (AudioStream) -> Long,
): Long {
    var lastForbidden: IOException? = null
    repeat(STREAM_OPEN_ATTEMPTS) {
        val stream = try {
            resolve(videoId)
        } catch (error: SourceException) {
            throw IOException(error.message, error)
        }
        try {
            return openHttp(stream)
        } catch (error: HttpDataSource.InvalidResponseCodeException) {
            if (error.responseCode != 403) throw error
            lastForbidden = error
        }
    }
    throw lastForbidden ?: IOException("Could not open stream for $videoId")
}
