package app.sonora.music.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSettingsStoreTest {
    @Test
    fun statsForNerdsIsOffWhenNothingIsStored() {
        assertFalse(statsForNerdsFrom(null))
    }

    @Test
    fun statsForNerdsFollowsStoredValue() {
        assertTrue(statsForNerdsFrom(true))
        assertFalse(statsForNerdsFrom(false))
    }
}
