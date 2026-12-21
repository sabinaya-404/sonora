package app.sonora.music.playback

import android.content.Context
import app.sonora.model.PlaybackSnapshot
import app.sonora.model.PlaybackSnapshotCodec
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "playback_state",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val SNAPSHOT_KEY = stringPreferencesKey("snapshot")

class PlaybackSnapshotStore(
    private val dataStore: DataStore<Preferences>,
) {
    val snapshot: Flow<PlaybackSnapshot?> = dataStore.data.map { preferences ->
        preferences[SNAPSHOT_KEY]?.let(PlaybackSnapshotCodec::decode)
    }

    suspend fun save(snapshot: PlaybackSnapshot) {
        dataStore.edit { preferences ->
            preferences[SNAPSHOT_KEY] = PlaybackSnapshotCodec.encode(snapshot)
        }
    }

    companion object {
        fun create(context: Context): PlaybackSnapshotStore =
            PlaybackSnapshotStore(context.playbackDataStore)
    }
}