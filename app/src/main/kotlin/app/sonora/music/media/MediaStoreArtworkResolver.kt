package app.sonora.music.media

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import androidx.core.net.toUri
import app.sonora.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreArtworkResolver(
    private val context: Context,
) {
    suspend fun resolve(track: Track): Bitmap? = withContext(Dispatchers.IO) {
        val audioUri = track.audioUri ?: return@withContext null
        runCatching {
            context.contentResolver.loadThumbnail(
                audioUri.toUri(),
                Size(1024, 1024),
                null,
            )
        }.getOrNull()
    }
}