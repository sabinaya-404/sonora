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

private val Context.favoritesDataStore by preferencesDataStore(
    name = "favorites",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val FAVORITES_KEY = stringPreferencesKey("favorites_v1")

internal fun toggleFavoriteEntry(
    entries: List<RecentEntry>,
    track: Track,
    nowMs: Long,
): List<RecentEntry> =
    if (entries.any { existing -> existing.track.id == track.id }) {
        entries.filter { existing -> existing.track.id != track.id }
    } else {
        listOf(RecentEntry(track = track, playedAtMs = nowMs)) + entries
    }

/** Sets local favorite presence deterministically (for tracks liked only remotely). */
internal fun setFavoriteEntry(
    entries: List<RecentEntry>,
    track: Track,
    liked: Boolean,
    nowMs: Long,
): List<RecentEntry> {
    val present = entries.any { existing -> existing.track.id == track.id }
    return when {
        liked && !present -> listOf(RecentEntry(track = track, playedAtMs = nowMs)) + entries
        !liked && present -> entries.filter { existing -> existing.track.id != track.id }
        else -> entries
    }
}

class FavoritesStore(context: Context) {
    private val dataStore = context.applicationContext.favoritesDataStore

    val favorites: Flow<List<Track>> = dataStore.data.map { preferences ->
        RecentTracksCodec.decode(preferences[FAVORITES_KEY].orEmpty())
            .map { entry -> entry.track }
    }

    suspend fun toggle(track: Track) {
        dataStore.edit { preferences ->
            val entries = RecentTracksCodec.decode(preferences[FAVORITES_KEY].orEmpty())
            val updated = toggleFavoriteEntry(entries, track, System.currentTimeMillis())
            preferences[FAVORITES_KEY] = RecentTracksCodec.encode(updated)
        }
    }

    suspend fun set(track: Track, liked: Boolean) {
        dataStore.edit { preferences ->
            val entries = RecentTracksCodec.decode(preferences[FAVORITES_KEY].orEmpty())
            val updated = setFavoriteEntry(entries, track, liked, System.currentTimeMillis())
            preferences[FAVORITES_KEY] = RecentTracksCodec.encode(updated)
        }
    }
}
