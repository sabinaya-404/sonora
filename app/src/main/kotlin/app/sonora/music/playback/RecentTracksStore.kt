package app.sonora.music.playback

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.sonora.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.recentTracksDataStore by preferencesDataStore(
    name = "recent_tracks",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val RECENTS_KEY = stringPreferencesKey("recents_v1")

data class RecentEntry(
    val track: Track,
    val playedAtMs: Long,
)

class RecentTracksStore(context: Context) {
    private val dataStore = context.applicationContext.recentTracksDataStore

    val recents: Flow<List<Track>> = dataStore.data.map { preferences ->
        RecentTracksCodec.decode(preferences[RECENTS_KEY].orEmpty())
            .map { entry -> entry.track }
    }

    suspend fun record(track: Track, playedAtMs: Long = System.currentTimeMillis()) {
        dataStore.edit { preferences ->
            val entries = RecentTracksCodec.decode(preferences[RECENTS_KEY].orEmpty())
                .filter { existing -> existing.track.id != track.id }
                .toMutableList()
            entries.add(0, RecentEntry(track = track, playedAtMs = playedAtMs))
            val trimmed = entries.take(MAX_RECENTS)
            preferences[RECENTS_KEY] = RecentTracksCodec.encode(trimmed)
        }
    }

    private companion object {
        const val MAX_RECENTS = 20
    }
}

object RecentTracksCodec {
    private const val FIELD_SEPARATOR = ""
    private const val RECORD_SEPARATOR = ""
    private const val FIELD_ESCAPE = "\\u001F"
    private const val RECORD_ESCAPE = "\\u001E"

    fun encode(entries: List<RecentEntry>): String =
        entries.joinToString(RECORD_SEPARATOR) { entry ->
            val track = entry.track
            listOf(
                track.id,
                track.title,
                track.artist,
                track.album.orEmpty(),
                track.artworkUri.orEmpty(),
                track.durationMs.toString(),
                track.trackNumber?.toString().orEmpty(),
                track.discNumber?.toString().orEmpty(),
                track.audioUri.orEmpty(),
                entry.playedAtMs.toString(),
            ).joinToString(FIELD_SEPARATOR) { field -> escape(field) }
        }

    fun decode(text: String): List<RecentEntry> {
        if (text.isBlank()) return emptyList()
        return text.split(RECORD_SEPARATOR).mapNotNull { record ->
            val fields = record.split(FIELD_SEPARATOR).map { field -> unescape(field) }
            if (fields.size < 10) return@mapNotNull null
            RecentEntry(
                track = Track(
                    id = fields[0],
                    title = fields[1],
                    artist = fields[2],
                    album = fields[3].takeIf { it.isNotBlank() },
                    artworkUri = fields[4].takeIf { it.isNotBlank() },
                    durationMs = fields[5].toLongOrNull() ?: 0L,
                    trackNumber = fields[6].toIntOrNull(),
                    discNumber = fields[7].toIntOrNull(),
                    audioUri = fields[8].takeIf { it.isNotBlank() },
                ),
                playedAtMs = fields[9].toLongOrNull() ?: 0L,
            )
        }
    }

    private fun escape(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(FIELD_SEPARATOR, FIELD_ESCAPE)
            .replace(RECORD_SEPARATOR, RECORD_ESCAPE)

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            when {
                value.startsWith(FIELD_ESCAPE, index) -> {
                    out.append(FIELD_SEPARATOR)
                    index += FIELD_ESCAPE.length
                }
                value.startsWith(RECORD_ESCAPE, index) -> {
                    out.append(RECORD_SEPARATOR)
                    index += RECORD_ESCAPE.length
                }
                value[index] == '\\' && index + 1 < value.length && value[index + 1] == '\\' -> {
                    out.append('\\')
                    index += 2
                }
                else -> {
                    out.append(value[index])
                    index += 1
                }
            }
        }
        return out.toString()
    }
}
