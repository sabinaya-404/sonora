package app.sonora.sources

import app.sonora.model.SearchPage
import app.sonora.model.SourceCapabilities

interface MusicSource {
    val id: String
    val displayName: String
    val capabilities: SourceCapabilities
    val isAvailable: Boolean

    suspend fun search(query: String, limit: Int): SearchPage

    suspend fun resolveAudioStream(trackId: String): AudioStream? = null
}

data class AudioStream(
    val url: String,
    val mimeType: String,
)

class SourceException(
    val sourceId: String,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
