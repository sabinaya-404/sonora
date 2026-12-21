package app.sonora.music.playback

import app.sonora.model.PlaybackSnapshot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes snapshot persistence: identical snapshots are skipped, and the
 * mutex keeps a newer snapshot from being overwritten by an older one whose
 * write started later (callers enqueue in capture order).
 */
class SnapshotWriter(
    private val write: suspend (PlaybackSnapshot) -> Unit,
) {
    private val mutex = Mutex()
    private var lastWritten: PlaybackSnapshot? = null

    suspend fun save(snapshot: PlaybackSnapshot) {
        mutex.withLock {
            if (snapshot == lastWritten) return
            write(snapshot)
            lastWritten = snapshot
        }
    }
}
