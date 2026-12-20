package app.sonora.model

data class PlaybackQueue(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
) {
    val currentTrack: Track?
        get() = tracks.getOrNull(currentIndex)

    val isEmpty: Boolean
        get() = tracks.isEmpty()

    val hasNext: Boolean
        get() = currentIndex in 0 until tracks.lastIndex

    val hasPrevious: Boolean
        get() = currentIndex > 0

    fun setTracks(
        newTracks: List<Track>,
        startIndex: Int = 0,
        positionMs: Long = 0L,
    ): PlaybackQueue {
        if (newTracks.isEmpty()) return PlaybackQueue()
        val safeStart = startIndex.coerceIn(0, newTracks.lastIndex)
        return copy(
            tracks = newTracks,
            currentIndex = safeStart,
            positionMs = positionMs.coerceAtLeast(0L),
        )
    }

    fun playTrack(track: Track): PlaybackQueue {
        val existingIndex = tracks.indexOfFirst { it.id == track.id }
        return if (existingIndex >= 0) {
            copy(currentIndex = existingIndex, positionMs = 0L)
        } else {
            val newTracks = tracks + track
            copy(
                tracks = newTracks,
                currentIndex = newTracks.lastIndex,
                positionMs = 0L,
            )
        }
    }

    fun next(): PlaybackQueue {
        val nextIndex = currentIndex + 1
        return if (currentIndex >= 0 && nextIndex < tracks.size) {
            copy(currentIndex = nextIndex, positionMs = 0L)
        } else {
            this
        }
    }

    fun previous(): PlaybackQueue {
        val previousIndex = currentIndex - 1
        return if (currentIndex > 0 && previousIndex >= 0) {
            copy(currentIndex = previousIndex, positionMs = 0L)
        } else {
            this
        }
    }

    fun remove(index: Int): PlaybackQueue? {
        if (index !in tracks.indices) return null
        val newTracks = tracks.filterIndexed { trackIndex, _ -> trackIndex != index }
        if (newTracks.isEmpty()) return PlaybackQueue()
        val newCurrent = when {
            currentIndex < index -> currentIndex
            currentIndex == index -> minOf(index, newTracks.lastIndex)
            else -> currentIndex - 1
        }
        return copy(
            tracks = newTracks,
            currentIndex = newCurrent,
            positionMs = if (currentIndex == index) 0L else positionMs,
        )
    }

    fun clear(): PlaybackQueue = PlaybackQueue()

    fun toSnapshot(): PlaybackSnapshot = PlaybackSnapshot(
        mediaIds = tracks.map { it.id },
        currentIndex = currentIndex,
        positionMs = positionMs,
    )
}