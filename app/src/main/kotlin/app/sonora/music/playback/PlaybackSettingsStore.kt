package app.sonora.music.playback

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackSettingsDataStore by preferencesDataStore(
    name = "playback_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val STATS_FOR_NERDS_KEY = booleanPreferencesKey("stats_for_nerds_v1")

internal fun statsForNerdsFrom(value: Boolean?): Boolean = value == true

class PlaybackSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.playbackSettingsDataStore

    val statsForNerds: Flow<Boolean> = dataStore.data.map { preferences ->
        statsForNerdsFrom(preferences[STATS_FOR_NERDS_KEY])
    }

    suspend fun setStatsForNerds(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[STATS_FOR_NERDS_KEY] = enabled
        }
    }
}
