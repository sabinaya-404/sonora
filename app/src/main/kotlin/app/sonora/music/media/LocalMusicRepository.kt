package app.sonora.music.media

import app.sonora.model.Track
import app.sonora.model.toTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalMusicRepository(
    private val source: AudioTrackSource,
) {
    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        source.query().map { it.toTrack() }
    }

    suspend fun load(ids: List<String>): List<Track> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val allowedIds = ids.toSet()
        source.query()
            .map { it.toTrack() }
            .filter { it.id in allowedIds }
            .sortedBy { track -> ids.indexOf(track.id) }
    }
}