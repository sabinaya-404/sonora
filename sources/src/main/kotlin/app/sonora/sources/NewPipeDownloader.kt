package app.sonora.sources

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.net.HttpURLConnection
import java.net.URL

/**
 * NewPipeExtractor downloader backed by [HttpURLConnection], which works on
 * the JVM and on Android.
 */
class HttpDownloader : Downloader() {
    override fun execute(request: Request): Response {
        val url = request.url()
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = request.httpMethod()
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true

            val requestHeaders = request.headers()
            requestHeaders.forEach { (name, values) ->
                // Let HttpURLConnection negotiate and decode compression itself.
                if (name.equals("Accept-Encoding", ignoreCase = true)) return@forEach
                values.forEach { value -> connection.addRequestProperty(name, value) }
            }
            val hasCookie = requestHeaders.keys.any { it.equals("Cookie", ignoreCase = true) }
            if (!hasCookie) {
                connection.setRequestProperty("Cookie", CONSENT_COOKIE)
            }

            request.dataToSend()?.let { data ->
                connection.doOutput = true
                connection.outputStream.use { it.write(data) }
            }

            val responseCode = connection.responseCode
            if (responseCode == 429) {
                throw ReCaptchaException("ReCaptcha challenge requested", url)
            }
            val body = (if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            })?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val headers = connection.headerFields
                .filterKeys { it != null }
                .mapValues { (_, values) -> values ?: emptyList() }
            return Response(
                responseCode,
                connection.responseMessage.orEmpty(),
                headers,
                body,
                url,
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        const val CONSENT_COOKIE = "SOCS=CAI"
    }
}

/** Initializes NewPipeExtractor once per process. */
object NewPipeRuntime {
    @Volatile
    private var initialized = false

    fun ensureInitialized(downloader: Downloader = HttpDownloader()) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            NewPipe.init(downloader, Localization("en", "US"), ContentCountry("US"))
            initialized = true
        }
    }
}
