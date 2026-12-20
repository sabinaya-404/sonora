package app.sonora.music.media

import app.sonora.model.AudioTrackFields

interface AudioTrackSource {
    fun query(
        selection: String? = null,
        selectionArgs: Array<String>? = null,
    ): List<AudioTrackFields>
}