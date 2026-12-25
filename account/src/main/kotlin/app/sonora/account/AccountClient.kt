package app.sonora.account

import java.io.Closeable

/** Account protocol operations, kept behind an interface so session logic can be tested with a fake. */
interface AccountClient : Closeable {
    fun isAuthenticated(): Boolean

    fun applySession(session: AccountSession)

    fun clearSession()

    /** Validates [candidate] on an isolated session and returns the resolved session. */
    suspend fun validate(candidate: AccountSession): AccountSession

    /** Reads the live account header, or returns null when the response has no account. */
    suspend fun fetchProfile(): AccountProfile?

    /**
     * Authenticated raw browse for account/library pages. [visitorData] pins the
     * visitor from the response that issued [continuation]; null keeps session policy.
     */
    suspend fun browseRaw(
        browseId: String,
        params: String? = null,
        continuation: String? = null,
        visitorData: String? = null,
    ): String

    /**
     * Authenticated like/unlike write for a video on the live session snapshot.
     * Non-2xx responses map to [AccountError.Http]; the body is returned raw.
     */
    suspend fun setVideoLiked(
        videoId: String,
        liked: Boolean,
    ): String
}

/** Storage for one encrypted account session. */
interface AccountSessionPersistence {
    suspend fun load(): AccountSession?

    suspend fun save(session: AccountSession)

    suspend fun clear()
}
