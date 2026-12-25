package app.sonora.music.playback

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(
    name = "theme",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val THEME_MODE_KEY = stringPreferencesKey("theme_mode_v1")
private val GLASS_MODE_KEY = stringPreferencesKey("glass_mode_v1")

/** App appearance choice. Dark is the default. */
enum class ThemeMode {
    FOLLOW_SYSTEM,
    LIGHT,
    DARK;

    internal val storageKey: String
        get() = when (this) {
            FOLLOW_SYSTEM -> "system"
            LIGHT -> "light"
            DARK -> "dark"
        }
}

/** Floating-chrome material. Off keeps the current solid/translucent surfaces. */
enum class GlassMode {
    OFF,
    FROSTED,
    LIQUID;

    internal val storageKey: String
        get() = when (this) {
            OFF -> "off"
            FROSTED -> "frosted"
            LIQUID -> "liquid"
        }
}

internal fun themeModeFromKey(key: String?): ThemeMode = when (key) {
    "system" -> ThemeMode.FOLLOW_SYSTEM
    "light" -> ThemeMode.LIGHT
    else -> ThemeMode.DARK
}

internal fun glassModeFromKey(key: String?): GlassMode = when (key) {
    "frosted" -> GlassMode.FROSTED
    "liquid" -> GlassMode.LIQUID
    else -> GlassMode.OFF
}

internal fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.FOLLOW_SYSTEM -> systemDark
}

class ThemeStore(context: Context) {
    private val dataStore = context.applicationContext.themeDataStore

    val themeMode: Flow<ThemeMode> = dataStore.data.map { preferences ->
        themeModeFromKey(preferences[THEME_MODE_KEY])
    }

    val glassMode: Flow<GlassMode> = dataStore.data.map { preferences ->
        glassModeFromKey(preferences[GLASS_MODE_KEY])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.storageKey
        }
    }

    suspend fun setGlassMode(mode: GlassMode) {
        dataStore.edit { preferences ->
            preferences[GLASS_MODE_KEY] = mode.storageKey
        }
    }
}
