package app.sonora.model

data class PlaybackSnapshot(
    val mediaIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
    val tracks: List<Track> = emptyList(),
    val shuffleModeEnabled: Boolean = false,
    // Mirrors androidx.media3.common.Player repeat modes (0 off, 1 all, 2 one);
    // core:model stays free of the Media3 dependency.
    val repeatMode: Int = 0,
)
