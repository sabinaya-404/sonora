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

    /** Authenticated raw browse for account/library pages. */
    suspend fun browseRaw(
        browseId: String,
        params: String? = null,
        continuation: String? = null,
    ): String
}

/** Storage for one encrypted account session. */
interface AccountSessionPersistence {
    suspend fun load(): AccountSession?

    suspend fun save(session: AccountSession)

    suspend fun clear()
}
