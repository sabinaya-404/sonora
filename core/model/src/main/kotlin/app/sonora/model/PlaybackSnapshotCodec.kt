package app.sonora.model

import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

object PlaybackSnapshotCodec {
    private const val VERSION = "2"
    private const val VERSION_1 = "1"
    private const val COUNT = "count"
    private const val CURRENT_INDEX = "currentIndex"
    private const val POSITION_MS = "positionMs"
    private const val SHUFFLE = "shuffleModeEnabled"
    private const val REPEAT_MODE = "repeatMode"

    fun encode(snapshot: PlaybackSnapshot): String {
        val tracks = snapshot.tracks
        val ids = if (tracks.isNotEmpty()) tracks.map { track -> track.id } else snapshot.mediaIds
        val properties = Properties()
        properties.setProperty("version", VERSION)
        properties.setProperty(COUNT, ids.size.toString())
        properties.setProperty(CURRENT_INDEX, snapshot.currentIndex.toString())
        properties.setProperty(POSITION_MS, snapshot.positionMs.toString())
        properties.setProperty(SHUFFLE, snapshot.shuffleModeEnabled.toString())
        properties.setProperty(REPEAT_MODE, snapshot.repeatMode.toString())
        ids.forEachIndexed { index, mediaId ->
            properties.setProperty("id.$index", mediaId)
        }
        tracks.forEachIndexed { index, track ->
            val prefix = "track.$index"
            properties.setProperty("$prefix.id", track.id)
            properties.setProperty("$prefix.title", track.title)
            properties.setProperty("$prefix.artist", track.artist)
            track.album?.let { album -> properties.setProperty("$prefix.album", album) }
            track.artworkUri?.let { uri -> properties.setProperty("$prefix.artworkUri", uri) }
            properties.setProperty("$prefix.durationMs", track.durationMs.toString())
            track.trackNumber?.let { number -> properties.setProperty("$prefix.trackNumber", number.toString()) }
            track.discNumber?.let { number -> properties.setProperty("$prefix.discNumber", number.toString()) }
            track.audioUri?.let { uri -> properties.setProperty("$prefix.audioUri", uri) }
            track.albumId?.let { albumId -> properties.setProperty("$prefix.albumId", albumId.toString()) }
        }
        val writer = StringWriter()
        properties.store(writer, "Sonora playback snapshot")
        return writer.toString()
    }

    fun encodePosition(currentIndex: Int, positionMs: Long): String =
        "$currentIndex:$positionMs"

    fun decodePosition(value: String): Pair<Int, Long>? {
        val parts = value.split(":")
        if (parts.size != 2) return null
        val index = parts[0].toIntOrNull() ?: return null
        val positionMs = parts[1].toLongOrNull() ?: return null
        if (index < 0 || positionMs < 0L) return null
        return index to positionMs
    }

    fun decode(value: String): PlaybackSnapshot? {
        val properties = Properties()
        return try {
            properties.load(StringReader(value))
            val version = properties.getProperty("version") ?: return null
            if (version != VERSION && version != VERSION_1) return null
            val count = properties.getProperty(COUNT)?.toIntOrNull() ?: return null
            val currentIndex = properties.getProperty(CURRENT_INDEX)?.toIntOrNull() ?: return null
            val positionMs = properties.getProperty(POSITION_MS)?.toLongOrNull() ?: return null
            if (count < 0 || positionMs < 0L) return null
            val shuffle = properties.getProperty(SHUFFLE)?.toBooleanStrictOrNull() ?: false
            val repeatMode = properties.getProperty(REPEAT_MODE)?.toIntOrNull() ?: 0
            if (repeatMode !in 0..2) return null
            if (count == 0) {
                if (currentIndex != -1) return null
                PlaybackSnapshot(emptyList(), -1, 0L, shuffleModeEnabled = shuffle, repeatMode = repeatMode)
            } else {
                if (currentIndex < 0 || currentIndex >= count) return null
                val mediaIds = List(count) { index ->
                    properties.getProperty("id.$index") ?: return null
                }
                val tracks = if (version == VERSION && properties.getProperty("track.0.id") != null) {
                    List(count) { index ->
                        val prefix = "track.$index"
                        Track(
                            id = properties.getProperty("$prefix.id") ?: return null,
                            title = properties.getProperty("$prefix.title") ?: return null,
                            artist = properties.getProperty("$prefix.artist") ?: return null,
                            album = properties.getProperty("$prefix.album"),
                            artworkUri = properties.getProperty("$prefix.artworkUri"),
                            durationMs = properties.getProperty("$prefix.durationMs")?.toLongOrNull() ?: return null,
                            trackNumber = properties.getProperty("$prefix.trackNumber")?.let { raw ->
                                raw.toIntOrNull() ?: return null
                            },
                            discNumber = properties.getProperty("$prefix.discNumber")?.let { raw ->
                                raw.toIntOrNull() ?: return null
                            },
                            audioUri = properties.getProperty("$prefix.audioUri"),
                            albumId = properties.getProperty("$prefix.albumId")?.let { raw ->
                                raw.toLongOrNull() ?: return null
                            },
                        )
                    }
                } else {
                    emptyList()
                }
                PlaybackSnapshot(
                    mediaIds = if (tracks.isNotEmpty()) tracks.map { track -> track.id } else mediaIds,
                    currentIndex = currentIndex,
                    positionMs = positionMs,
                    tracks = tracks,
                    shuffleModeEnabled = shuffle,
                    repeatMode = repeatMode,
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
