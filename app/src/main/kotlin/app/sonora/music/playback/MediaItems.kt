package app.sonora.music.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.sonora.model.Track

fun Track.toMediaItem(mimeType: String? = null): MediaItem {
    val audioUri = audioUri ?: error("Track has no audio URI: $id")
    val uri = Uri.parse(audioUri)
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMimeType(mimeType)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setTrackNumber(trackNumber)
                .setDiscNumber(discNumber)
                .setArtworkUri(artworkUri?.let { Uri.parse(it) })
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build(),
        )
        .build()
}

fun MediaItem.toTrack(durationMs: Long): Track {
    val metadata = mediaMetadata
    return Track(
        id = mediaId,
        title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown title",
        artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown artist",
        album = metadata.albumTitle?.toString(),
        durationMs = durationMs.coerceAtLeast(0L),
        artworkUri = metadata.artworkUri?.toString(),
        audioUri = localConfiguration?.uri?.toString(),
    )
}