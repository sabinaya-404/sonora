package app.sonora.music.media

import android.content.Context
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import app.sonora.model.AudioTrackFields

class MediaStoreAudioTrackSource(
    private val context: Context,
) : AudioTrackSource {
    override fun query(
        selection: String?,
        selectionArgs: Array<String>?,
    ): List<AudioTrackFields> {
        if (!AudioPermissions.hasAudioPermission(context)) {
            throw MissingAudioPermissionException()
        }

        val musicSelection = buildString {
            append(MediaStore.Audio.Media.IS_ALARM).append(" = 0")
            append(" AND ")
            append(MediaStore.Audio.Media.IS_NOTIFICATION).append(" = 0")
            append(" AND ")
            append(MediaStore.Audio.Media.IS_RINGTONE).append(" = 0")
            if (!selection.isNullOrBlank()) {
                append(" AND (")
                append(selection)
                append(")")
            }
        }

        val cursor = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection(),
            musicSelection,
            selectionArgs,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC, " +
                "${MediaStore.Audio.Media.ARTIST} COLLATE NOCASE ASC",
        ) ?: return emptyList()

        return cursor.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val discIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISC_NUMBER)
            val albumIdIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

            val tracks = mutableListOf<AudioTrackFields>()
            while (cursor.moveToNext()) {
                val durationMs = cursor.getLong(durationIndex)
                if (durationMs <= 0L) continue

                val id = cursor.getLong(idIndex)
                tracks.add(
                    AudioTrackFields(
                        id = id,
                        title = cursor.getString(titleIndex),
                        artist = cursor.getString(artistIndex),
                        album = cursor.getString(albumIndex),
                        durationMs = durationMs,
                        trackNumber = cursor.getInt(trackIndex).takeIf { it > 0 },
                        discNumber = cursor.getInt(discIndex).takeIf { it > 0 },
                        audioUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id,
                        ).toString(),
                        artworkUri = cursor.getLong(albumIdIndex)
                            .takeIf { albumId -> albumId > 0L }
                            ?.let { albumId ->
                                ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString()
                            },
                        albumId = cursor.getLong(albumIdIndex).takeIf { albumId -> albumId > 0L },
                    ),
                )
            }
            tracks
        }
    }

    private fun projection(): Array<String> = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.TRACK,
        MediaStore.Audio.Media.DISC_NUMBER,
        MediaStore.Audio.Media.ALBUM_ID,
    )

    private companion object {
        val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
    }
}