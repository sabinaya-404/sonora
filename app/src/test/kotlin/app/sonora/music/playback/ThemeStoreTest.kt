package app.sonora.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeStoreTest {
    @Test
    fun defaultsToDarkWhenNoPreferenceIsStored() {
        assertEquals(ThemeMode.DARK, themeModeFromKey(null))
        assertEquals(ThemeMode.DARK, themeModeFromKey("unknown"))
    }

    @Test
    fun parsesEveryStoredKey() {
        assertEquals(ThemeMode.FOLLOW_SYSTEM, themeModeFromKey("system"))
        assertEquals(ThemeMode.LIGHT, themeModeFromKey("light"))
        assertEquals(ThemeMode.DARK, themeModeFromKey("dark"))
    }

    @Test
    fun resolvesDarkThemeForEachMode() {
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.FOLLOW_SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.FOLLOW_SYSTEM, systemDark = false))
    }

    @Test
    fun storageKeysRoundTrip() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, themeModeFromKey(mode.storageKey))
        }
    }
}
