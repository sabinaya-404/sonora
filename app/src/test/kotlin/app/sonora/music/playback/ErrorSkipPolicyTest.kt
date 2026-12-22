package app.sonora.music.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorSkipPolicyTest {
    @Test
    fun `skips while below failure limit`() {
        val policy = ErrorSkipPolicy(maxConsecutiveErrors = 3)

        assertTrue(policy.onError())
        assertTrue(policy.onError())
        assertFalse(policy.onError())
        assertFalse(policy.onError())
    }

    @Test
    fun `successful playback resets the streak`() {
        val policy = ErrorSkipPolicy(maxConsecutiveErrors = 3)
        policy.onError()
        policy.onError()

        policy.onPlaybackStarted()

        assertTrue(policy.onError())
        assertTrue(policy.onError())
        assertFalse(policy.onError())
    }
}
