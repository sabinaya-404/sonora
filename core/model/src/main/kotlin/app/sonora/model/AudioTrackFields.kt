package app.sonora.model

data class AudioTrackFields(
    val id: Long,
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val trackNumber: Int?,
    val discNumber: Int?,
    val audioUri: String,
    val artworkUri: String? = null,
    val albumId: Long? = null,
)

fun AudioTrackFields.toTrack(): Track {
    val safeTrackNumber = trackNumber?.takeIf { it > 0 }
    val safeDiscNumber = discNumber?.takeIf { it > 0 }
    return Track(
        id = "local:$id",
        title = title?.takeIf { it.isNotBlank() } ?: "Unknown title",
        artist = artist?.takeIf { it.isNotBlank() } ?: "Unknown artist",
        album = album?.takeIf { it.isNotBlank() },
        artworkUri = artworkUri,
        durationMs = durationMs,
        trackNumber = safeTrackNumber,
        discNumber = safeDiscNumber,
        audioUri = audioUri,
        albumId = albumId,
    )
}