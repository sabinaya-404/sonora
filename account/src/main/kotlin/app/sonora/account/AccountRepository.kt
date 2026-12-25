package app.sonora.account

import java.io.Closeable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Owns the connected account session: validate before saving, restore at launch,
 * sign out cleanly, and guard authenticated reads against sign-out markers and expiry.
 */
class AccountRepository(
    private val persistence: AccountSessionPersistence,
    private val client: AccountClient,
    private val mutationThrottleMillis: Long = MUTATION_THROTTLE_MS,
) : Closeable {
    private val mutex = Mutex()
    private val mutationMutex = Mutex()
    private var lastMutationNanos: Long? = null
    private val _session = MutableStateFlow<AccountSession?>(null)
    val session: StateFlow<AccountSession?> = _session.asStateFlow()

    suspend fun restore(): AccountSession? = mutex.withLock {
        val stored = persistence.load() ?: return null
        client.applySession(stored)
        try {
            val validated = client.validate(stored)
            persistence.save(validated)
            client.applySession(validated)
            _session.value = validated
            validated
        } catch (error: AccountError.SignedOut) {
            invalidateLocked()
            null
        } catch (error: CancellationException) {
            throw error
        } catch (_: AccountError) {
            // Keep a saved session across transient validation failures; reads can retry.
            _session.value = stored
            stored
        }
    }

    suspend fun connectFromToken(input: String): AccountSession {
        val token = AccountTokenParser.parse(input) ?: throw AccountError.InvalidToken
        return connect(
            AccountSession(
                cookie = token.cookie,
                visitorData = token.visitorData,
                dataSyncId = token.dataSyncId,
                authUser = token.authUser ?: "0",
            ),
        )
    }

    suspend fun connect(session: AccountSession): AccountSession = mutex.withLock {
        val validated = client.validate(session)
        persistence.save(validated)
        client.applySession(validated)
        _session.value = validated
        validated
    }

    suspend fun signOut() = mutex.withLock {
        invalidateLocked()
    }

    suspend fun browseAccountPage(
        browseId: String,
        params: String? = null,
        continuation: String? = null,
        visitorData: String? = null,
    ): JsonObject {
        val expected = _session.value ?: throw AccountError.SignedOut
        val raw =
            try {
                client.browseRaw(browseId, params, continuation, visitorData)
            } catch (error: AccountError.Http) {
                if (error.status == 401 || error.status == 403) recheckOrThrow(error)
                throw error
            }
        val root =
            try {
                Json.parseToJsonElement(raw).jsonObject
            } catch (_: Exception) {
                throw AccountError.InvalidResponse
            }
        if (SignedOutMarker.isSignedOut(root)) {
            recheckOrThrow(AccountError.SignedOut)
        }
        if (_session.value != expected) throw CancellationException("Account session changed")
        return root
    }

    /** Reads and parses an account library page. Sign-out markers are checked before parsing. */
    suspend fun browseListPage(
        browseId: String,
        continuation: String? = null,
        skipFirstItem: Boolean = false,
    ): RemotePage =
        AccountPageParser.parseLibraryPage(
            browseAccountPage(browseId, continuation = continuation),
            skipFirstItem = skipFirstItem,
        )

    /**
     * Reads and parses one page of the authenticated personalized Home feed.
     * [continuation] pins the visitor from the response that issued the cursor.
     */
    suspend fun browseHome(continuation: HomeContinuation? = null): RemoteHomePage =
        AccountPageParser.parseHomePage(
            browseAccountPage(
                RemoteLibrary.HOME_BROWSE_ID,
                continuation = continuation?.token,
                visitorData = continuation?.visitorData,
            ),
        )

    /** Reads and parses a read-only playlist detail page. */
    suspend fun browsePlaylistPage(
        browseId: String,
        continuation: String? = null,
    ): RemotePage =
        AccountPageParser.parsePlaylistPage(
            browseAccountPage(browseId, continuation = continuation),
        )

    /**
     * Writes a like or unlike for [videoId] through the shared serialized mutation path.
     * One request only: a write is never retried automatically, and a session or account
     * change while it is queued or in flight cancels it.
     */
    suspend fun setVideoLiked(
        videoId: String,
        liked: Boolean,
        expectedAccountKey: String? = null,
    ) {
        mutate(expectedAccountKey) { client.setVideoLiked(videoId, liked) }
    }

    /**
     * Shared transport for account writes: serialized, throttled, session-bound and guarded
     * against sign-out markers and auth rejections before anything is published locally.
     */
    private suspend fun mutate(
        expectedAccountKey: String? = null,
        block: suspend () -> String,
    ): JsonObject {
        val expected = _session.value ?: throw AccountError.SignedOut
        if (expectedAccountKey != null && expected.syncKey() != expectedAccountKey) {
            throw CancellationException("Account session changed")
        }
        return mutationMutex.withLock {
            if (_session.value != expected) throw CancellationException("Account session changed")
            throttleMutation()
            if (_session.value != expected) throw CancellationException("Account session changed")
            val raw =
                try {
                    block()
                } catch (error: AccountError.Http) {
                    if (error.status == 401 || error.status == 403) {
                        if (_session.value != expected) {
                            throw CancellationException("Account session changed")
                        }
                        recheckOrThrow(error)
                    }
                    throw error
                } finally {
                    lastMutationNanos = System.nanoTime()
                }
            if (_session.value != expected) throw CancellationException("Account session changed")
            val root =
                try {
                    Json.parseToJsonElement(raw).jsonObject
                } catch (_: Exception) {
                    throw AccountError.InvalidResponse
                }
            if (SignedOutMarker.isSignedOut(root)) {
                recheckOrThrow(AccountError.SignedOut)
            }
            root
        }
    }

    private suspend fun throttleMutation() {
        val last = lastMutationNanos ?: return
        val elapsedMillis = (System.nanoTime() - last) / 1_000_000
        val waitMillis = mutationThrottleMillis - elapsedMillis
        if (waitMillis > 0) delay(waitMillis)
    }

    private suspend fun recheckOrThrow(original: AccountError): Nothing {
        val profile =
            try {
                client.fetchProfile()
            } catch (error: AccountError) {
                if (isAuthRejection(error)) {
                    mutex.withLock { invalidateLocked() }
                    throw AccountError.SessionExpired
                }
                throw error
            }
        if (profile == null) {
            mutex.withLock { invalidateLocked() }
            throw AccountError.SessionExpired
        }
        val current = _session.value
        if (current != null) {
            val refreshed = current.copy(profile = profile)
            _session.value = refreshed
            try {
                persistence.save(refreshed)
            } catch (_: Exception) {
                // The live profile refresh still applies even if disk write fails.
            }
        }
        throw original
    }

    private fun isAuthRejection(error: AccountError): Boolean =
        error is AccountError.SignedOut ||
            (error is AccountError.Http && (error.status == 401 || error.status == 403))

    private suspend fun invalidateLocked() {
        _session.value = null
        client.clearSession()
        persistence.clear()
    }

    override fun close() {
        client.close()
    }

    private companion object {
        const val MUTATION_THROTTLE_MS = 500L
    }
}
