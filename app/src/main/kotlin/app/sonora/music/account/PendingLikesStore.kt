package app.sonora.music.account

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pendingLikesDataStore by preferencesDataStore(
    name = "pending_likes",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val PENDING_LIKES_KEY = stringPreferencesKey("pending_likes_v1")

/** A like/unlike owed to one account. [accountKey] is `AccountSession.syncKey()`. */
data class PendingLike(
    val accountKey: String,
    val videoId: String,
    val liked: Boolean,
)

internal fun upsertPendingLike(
    entries: List<PendingLike>,
    pending: PendingLike,
): List<PendingLike> {
    if (pending.accountKey.isBlank() || pending.videoId.isBlank()) return entries
    return entries.filterNot { existing ->
        existing.accountKey == pending.accountKey && existing.videoId == pending.videoId
    } + pending
}

internal fun removePendingLike(
    entries: List<PendingLike>,
    accountKey: String,
    videoId: String,
): List<PendingLike> =
    entries.filterNot { existing ->
        existing.accountKey == accountKey && existing.videoId == videoId
    }

internal fun pendingLikesForAccount(
    entries: List<PendingLike>,
    accountKey: String,
): List<PendingLike> = entries.filter { it.accountKey == accountKey }

object PendingLikesCodec {
    fun encode(entries: List<PendingLike>): String =
        entries.joinToString("\n") { entry ->
            listOf(entry.accountKey, entry.videoId, if (entry.liked) "1" else "0")
                .joinToString("\t")
        }

    fun decode(text: String): List<PendingLike> {
        if (text.isBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            val fields = line.split("\t")
            if (fields.size != 3) return@mapNotNull null
            val liked = when (fields[2]) {
                "1" -> true
                "0" -> false
                else -> return@mapNotNull null
            }
            if (fields[0].isBlank() || fields[1].isBlank()) return@mapNotNull null
            PendingLike(accountKey = fields[0], videoId = fields[1], liked = liked)
        }.toList()
    }
}

class PendingLikesStore(context: Context) {
    private val dataStore = context.applicationContext.pendingLikesDataStore

    val pending: Flow<List<PendingLike>> = dataStore.data.map { preferences ->
        PendingLikesCodec.decode(preferences[PENDING_LIKES_KEY].orEmpty())
    }

    suspend fun enqueue(accountKey: String, videoId: String, liked: Boolean) {
        if (accountKey.isBlank() || videoId.isBlank()) return
        dataStore.edit { preferences ->
            val entries = PendingLikesCodec.decode(preferences[PENDING_LIKES_KEY].orEmpty())
            val updated = upsertPendingLike(entries, PendingLike(accountKey, videoId, liked))
            preferences[PENDING_LIKES_KEY] = PendingLikesCodec.encode(updated)
        }
    }

    suspend fun remove(accountKey: String, videoId: String) {
        dataStore.edit { preferences ->
            val entries = PendingLikesCodec.decode(preferences[PENDING_LIKES_KEY].orEmpty())
            preferences[PENDING_LIKES_KEY] =
                PendingLikesCodec.encode(removePendingLike(entries, accountKey, videoId))
        }
    }

    suspend fun pendingFor(accountKey: String): List<PendingLike> =
        pendingLikesForAccount(pending.first(), accountKey)
}
