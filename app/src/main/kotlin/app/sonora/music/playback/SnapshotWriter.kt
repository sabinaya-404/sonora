package app.sonora.music.playback

import app.sonora.model.PlaybackSnapshot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes snapshot persistence. Queue snapshots are written only when the
 * queue itself (tracks or modes) changes; position updates go through a
 * separate cheap path. The mutex keeps a newer snapshot from being
 * overwritten by an older one whose write started later (callers enqueue in
 * capture order).
 */
class SnapshotWriter(
    private val writeQueue: suspend (PlaybackSnapshot) -> Unit,
    private val writePosition: suspend (Int, Long) -> Unit,
) {
    private val mutex = Mutex()
    private var lastQueueCore: PlaybackSnapshot? = null
    private var lastPosition: Pair<Int, Long>? = null

    suspend fun saveQueue(snapshot: PlaybackSnapshot) {
        val core = snapshot.copy(currentIndex = -1, positionMs = 0L)
        mutex.withLock {
            if (core == lastQueueCore) return
            writeQueue(snapshot)
            lastQueueCore = core
        }
    }

    suspend fun savePosition(currentIndex: Int, positionMs: Long) {
        val position = currentIndex to positionMs
        mutex.withLock {
            if (position == lastPosition) return
            writePosition(currentIndex, positionMs)
            lastPosition = position
        }
    }
}
