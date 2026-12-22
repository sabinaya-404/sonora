package app.sonora.music.playback

import android.content.Context
import app.sonora.model.Track
import app.sonora.sources.YouTubeMusicSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads a resolved YouTube audio stream to app-private storage so the
 * track can play offline. Playback itself is unchanged: downloaded tracks
 * simply get a file URI instead of a `ytstream://` URI.
 */
class TrackDownloader(
    context: Context,
    private val store: DownloadStore,
    private val source: YouTubeMusicSource = YouTubeMusicSource(),
) {
    private val appContext = context.applicationContext

    suspend fun download(track: Track): DownloadedEntry = withContext(Dispatchers.IO) {
        val videoId = track.id.removePrefix("yt:")
        val stream = source.resolveAudioStream(videoId)
            ?: throw IOException("Could not resolve stream for ${track.title}")
        val fileName = downloadFileName(videoId, stream.mimeType)
        store.downloadsDir.mkdirs()
        val target = File(store.downloadsDir, fileName)
        val temp = File(store.downloadsDir, "$fileName.part")
        temp.delete()
        try {
            val connection = URL(stream.url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty(
                    "User-Agent",
                    "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 14) gzip",
                )
                if (connection.responseCode !in 200..299) {
                    throw IOException("Download failed with HTTP ${connection.responseCode}")
                }
                connection.inputStream.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                connection.disconnect()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (error: CancellationException) {
            temp.delete()
            throw error
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
        DownloadedEntry(track = track, fileName = fileName)
    }

    private companion object {
        const val TIMEOUT_MS = 30_000
    }
}
