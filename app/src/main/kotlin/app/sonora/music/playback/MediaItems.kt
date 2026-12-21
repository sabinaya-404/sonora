package app.sonora.music.playback

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.sonora.model.Track

fun Track.toMediaItem(mimeType: String? = null): MediaItem {
    val audioUri = audioUri ?: error("Track has no audio URI: $id")
    val uri = audioUri.toUri()
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMimeType(mimeType)
        .setMediaMetadata(mediaMetadata())
        .build()
}

/**
 * Queue-ready item: YouTube tracks use a `ytstream://` placeholder URI that
 * the playback service resolves to a fresh stream URL on demand.
 */
fun Track.toQueueMediaItem(): MediaItem {
    if (!id.startsWith("yt:")) return toMediaItem()
    val videoId = id.removePrefix("yt:")
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri("$YOUTUBE_STREAM_SCHEME://$videoId".toUri())
        .setMediaMetadata(mediaMetadata())
        .build()
}

private const val YOUTUBE_STREAM_SCHEME = "ytstream"

private fun Track.mediaMetadata(): MediaMetadata =
    MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setTrackNumber(trackNumber)
        .setDiscNumber(discNumber)
        .setArtworkUri(artworkUri?.toUri())
        .setIsPlayable(true)
        .setIsBrowsable(false)
        .build()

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