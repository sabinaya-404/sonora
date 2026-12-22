package app.sonora.music.playback

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.sonora.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.downloadsDataStore by preferencesDataStore(
    name = "downloads",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val DOWNLOADS_KEY = stringPreferencesKey("downloads_v1")

data class DownloadedEntry(
    val track: Track,
    val fileName: String,
)

internal fun downloadFileName(videoId: String, mimeType: String): String {
    val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")
    val extension = when (mimeType.substringBefore(";").trim().lowercase()) {
        "audio/webm" -> "webm"
        "audio/mp4", "audio/x-m4a" -> "m4a"
        "audio/mpeg" -> "mp3"
        "audio/ogg" -> "ogg"
        "audio/aac" -> "aac"
        else -> "audio"
    }
    return "$safeId.$extension"
}

internal fun encodeDownloads(entries: List<DownloadedEntry>): String =
    entries.joinToString("\n") { entry ->
        entry.fileName + "\t" + RecentTracksCodec.encode(listOf(RecentEntry(entry.track, 0L)))
    }

internal fun decodeDownloads(text: String): List<DownloadedEntry> =
    text.lines().mapNotNull { line ->
        val separator = line.indexOf('\t')
        if (separator < 0) return@mapNotNull null
        val track = RecentTracksCodec.decode(line.substring(separator + 1)).firstOrNull()?.track
            ?: return@mapNotNull null
        DownloadedEntry(track = track, fileName = line.substring(0, separator))
    }

class DownloadStore(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.downloadsDataStore

    val downloadsDir: File = File(appContext.filesDir, "downloads")

    val downloads: Flow<List<DownloadedEntry>> = dataStore.data.map { preferences ->
        decodeDownloads(preferences[DOWNLOADS_KEY].orEmpty())
            .filter { entry -> File(downloadsDir, entry.fileName).exists() }
    }

    fun fileFor(entry: DownloadedEntry): File = File(downloadsDir, entry.fileName)

    suspend fun add(entry: DownloadedEntry) {
        dataStore.edit { preferences ->
            val existing = decodeDownloads(preferences[DOWNLOADS_KEY].orEmpty())
                .filter { current -> current.track.id != entry.track.id }
            preferences[DOWNLOADS_KEY] = encodeDownloads(existing + entry)
        }
    }

    suspend fun remove(trackId: String) {
        val removed = mutableListOf<DownloadedEntry>()
        dataStore.edit { preferences ->
            val existing = decodeDownloads(preferences[DOWNLOADS_KEY].orEmpty())
            removed += existing.filter { entry -> entry.track.id == trackId }
            preferences[DOWNLOADS_KEY] = encodeDownloads(
                existing.filter { entry -> entry.track.id != trackId },
            )
        }
        withContext(Dispatchers.IO) {
            removed.forEach { entry -> fileFor(entry).delete() }
        }
    }
}
