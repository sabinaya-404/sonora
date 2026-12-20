package app.sonora.music.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPermissionsTest {
    @Test
    fun `android 13 and above uses read media audio`() {
        assertArrayEquals(
            arrayOf(AudioPermissions.READ_MEDIA_AUDIO),
            AudioPermissions.requiredAudioPermissions(33),
        )
    }

    @Test
    fun `android 12 and below uses legacy storage permission`() {
        assertArrayEquals(
            arrayOf(AudioPermissions.READ_EXTERNAL_STORAGE),
            AudioPermissions.requiredAudioPermissions(32),
        )
    }

    @Test
    fun `notification permission is only required on android 13 and above`() {
        assertArrayEquals(
            arrayOf(AudioPermissions.POST_NOTIFICATIONS),
            AudioPermissions.requiredNotificationPermissions(33),
        )
        assertEquals(0, AudioPermissions.requiredNotificationPermissions(32).size)
    }
}