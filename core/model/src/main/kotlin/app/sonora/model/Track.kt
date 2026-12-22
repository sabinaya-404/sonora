package app.sonora.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUri: String? = null,
    val durationMs: Long = 0L,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val audioUri: String? = null,
    val albumId: Long? = null,
)

data class SourceCapabilities(
    val search: Boolean = true,
    val playback: Boolean = true,
    val lyrics: Boolean = false,
    val offline: Boolean = false,
)

data class SearchResult(
    val track: Track,
    val sourceId: String,
    val sourceDisplayName: String,
)

data class SearchPage(
    val results: List<SearchResult>,
    val hasNextPage: Boolean = false,
)
