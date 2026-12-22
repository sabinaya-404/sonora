package app.sonora.music.playback

/**
 * Decides whether a playback error should skip to the next item. Gives up
 * after [maxConsecutiveErrors] failures in a row so a queue of dead tracks
 * does not burn through itself; a successful start resets the streak.
 */
class ErrorSkipPolicy(
    private val maxConsecutiveErrors: Int = 3,
) {
    private var consecutiveErrors = 0

    fun onError(): Boolean {
        consecutiveErrors++
        return consecutiveErrors < maxConsecutiveErrors
    }

    fun onPlaybackStarted() {
        consecutiveErrors = 0
    }
}
