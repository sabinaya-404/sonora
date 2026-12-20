package app.sonora.model

data class PlaybackSnapshot(
    val mediaIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
)