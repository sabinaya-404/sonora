package app.sonora.model

import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

object PlaybackSnapshotCodec {
    private const val VERSION = "1"
    private const val COUNT = "count"
    private const val CURRENT_INDEX = "currentIndex"
    private const val POSITION_MS = "positionMs"

    fun encode(snapshot: PlaybackSnapshot): String {
        val properties = Properties()
        properties.setProperty("version", VERSION)
        properties.setProperty(COUNT, snapshot.mediaIds.size.toString())
        properties.setProperty(CURRENT_INDEX, snapshot.currentIndex.toString())
        properties.setProperty(POSITION_MS, snapshot.positionMs.toString())
        snapshot.mediaIds.forEachIndexed { index, mediaId ->
            properties.setProperty("id.$index", mediaId)
        }
        val writer = StringWriter()
        properties.store(writer, "Sonora playback snapshot")
        return writer.toString()
    }

    fun decode(value: String): PlaybackSnapshot? {
        val properties = Properties()
        return try {
            properties.load(StringReader(value))
            if (properties.getProperty("version") != VERSION) return null
            val count = properties.getProperty(COUNT)?.toIntOrNull() ?: return null
            val currentIndex = properties.getProperty(CURRENT_INDEX)?.toIntOrNull() ?: return null
            val positionMs = properties.getProperty(POSITION_MS)?.toLongOrNull() ?: return null
            if (count < 0 || positionMs < 0L) return null
            if (count == 0) {
                if (currentIndex != -1) return null
                PlaybackSnapshot(emptyList(), -1, 0L)
            } else {
                if (currentIndex < 0 || currentIndex >= count) return null
                val mediaIds = List(count) { index ->
                    properties.getProperty("id.$index") ?: return null
                }
                PlaybackSnapshot(mediaIds, currentIndex, positionMs)
            }
        } catch (_: Exception) {
            null
        }
    }
}