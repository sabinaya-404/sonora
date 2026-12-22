package app.sonora.music.playback

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.sonora.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playlistsDataStore by preferencesDataStore(
    name = "playlists",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val PLAYLIST_IDS_KEY = stringPreferencesKey("playlist_ids")

private fun playlistNameKey(id: String) = stringPreferencesKey("playlist_${id}_name")
private fun playlistTracksKey(id: String) = stringPreferencesKey("playlist_${id}_tracks")

data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<Track>,
)

internal fun addTrackToPlaylist(tracks: List<Track>, track: Track): List<Track> =
    if (tracks.any { existing -> existing.id == track.id }) tracks else tracks + track

internal fun removeTrackFromPlaylist(tracks: List<Track>, trackId: String): List<Track> =
    tracks.filter { track -> track.id != trackId }

private fun decodePlaylists(preferences: Preferences): List<Playlist> {
    val ids = preferences[PLAYLIST_IDS_KEY].orEmpty().split(",").filter { it.isNotBlank() }
    return ids.mapNotNull { id ->
        val name = preferences[playlistNameKey(id)] ?: return@mapNotNull null
        val tracks = RecentTracksCodec.decode(preferences[playlistTracksKey(id)].orEmpty())
            .map { entry -> entry.track }
        Playlist(id = id, name = name, tracks = tracks)
    }
}

class PlaylistsStore(context: Context) {
    private val dataStore = context.applicationContext.playlistsDataStore

    val playlists: Flow<List<Playlist>> = dataStore.data.map { preferences ->
        decodePlaylists(preferences)
    }

    suspend fun create(name: String): String {
        val id = System.currentTimeMillis().toString()
        dataStore.edit { preferences ->
            val ids = preferences[PLAYLIST_IDS_KEY].orEmpty().split(",").filter { it.isNotBlank() }
            preferences[PLAYLIST_IDS_KEY] = (ids + id).joinToString(",")
            preferences[playlistNameKey(id)] = name.trim()
            preferences[playlistTracksKey(id)] = ""
        }
        return id
    }

    suspend fun addTrack(playlistId: String, track: Track) {
        dataStore.edit { preferences ->
            val entries = RecentTracksCodec.decode(preferences[playlistTracksKey(playlistId)].orEmpty())
            val updatedTracks = addTrackToPlaylist(entries.map { entry -> entry.track }, track)
            preferences[playlistTracksKey(playlistId)] = RecentTracksCodec.encode(
                updatedTracks.map { updated -> RecentEntry(updated, 0L) },
            )
        }
    }

    suspend fun removeTrack(playlistId: String, trackId: String) {
        dataStore.edit { preferences ->
            val entries = RecentTracksCodec.decode(preferences[playlistTracksKey(playlistId)].orEmpty())
            val updatedTracks = removeTrackFromPlaylist(entries.map { entry -> entry.track }, trackId)
            preferences[playlistTracksKey(playlistId)] = RecentTracksCodec.encode(
                updatedTracks.map { updated -> RecentEntry(updated, 0L) },
            )
        }
    }
}
