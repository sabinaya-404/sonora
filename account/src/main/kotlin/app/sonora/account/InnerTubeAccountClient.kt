package app.sonora.account

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.innertubex.bodyAsTextLimited
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.AccountMenuResponse
import com.metrolist.innertubex.models.response.AccountsListResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.HttpResponse
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/**
 * Sonora-owned wrapper around InnerTubeX for account sessions and authenticated
 * account/library reads. It never logs cookies, auth headers, or response bodies.
 */
class InnerTubeAccountClient internal constructor(
    private val httpClient: HttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : AccountClient {
    private val innerTube = InnerTube(httpClient)

    constructor() : this(createDefaultHttpClient())

    override fun isAuthenticated(): Boolean = innerTube.hasSapCookieAuth()

    fun sessionSnapshot(): com.metrolist.innertubex.InnerTube.SessionSnapshot = innerTube.sessionSnapshot()

    override fun applySession(session: AccountSession) {
        innerTube.replaceSession(
            cookie = session.cookie,
            visitorData = session.visitorData,
            dataSyncId = session.dataSyncId,
            authUser = session.authUser,
            useLoginForBrowse = true,
            delegatedSessionId = session.delegatedSessionId,
        )
    }

    override fun clearSession() {
        innerTube.replaceSession(
            cookie = null,
            visitorData = null,
            dataSyncId = null,
            authUser = "0",
            useLoginForBrowse = false,
            delegatedSessionId = null,
        )
    }

    /**
     * Validates credentials on an isolated session, resolves the account identity when
     * dataSyncId is missing, and returns the resolved session without touching the live one.
     */
    override suspend fun validate(candidate: AccountSession): AccountSession =
        validate(candidate, accountLookupTimeoutMs = 2_500L)

    suspend fun validate(
        candidate: AccountSession,
        accountLookupTimeoutMs: Long,
    ): AccountSession {
        if (candidate.cookie.isBlank() || !AccountTokenParser.hasSupportedAuthCookie(candidate.cookie)) {
            throw AccountError.SignedOut
        }
        val isolated = innerTube.createIsolatedSession(includeAccount = false)
        try {
            isolated.replaceSession(
                cookie = candidate.cookie,
                visitorData = candidate.visitorData,
                dataSyncId = candidate.dataSyncId,
                authUser = candidate.authUser,
                useLoginForBrowse = true,
                delegatedSessionId = candidate.delegatedSessionId,
            )
            val profile =
                try {
                    fetchProfile(isolated)
                } catch (error: AccountError.Http) {
                    if (error.status == 401 || error.status == 403) throw AccountError.SignedOut
                    throw error
                } ?: throw AccountError.SignedOut
            val resolvedVisitorData =
                candidate.visitorData?.takeIf(String::isNotBlank)
                    ?: try {
                        isolated.fetchFreshVisitorData(isolated.sessionSnapshot(), forceRefresh = true)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
            val currentDataSyncId = AccountTokenParser.sanitizeDataSyncId(candidate.dataSyncId.orEmpty())
            var resolvedDataSyncId = currentDataSyncId
            var resolvedDelegatedSessionId =
                candidate.delegatedSessionId?.takeIf { !it.isNullOrBlank() }
            if (currentDataSyncId.isBlank()) {
                val accounts =
                    try {
                        withTimeoutOrNull(accountLookupTimeoutMs) { fetchAccounts(isolated) }.orEmpty()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        emptyList()
                    }
                resolvedDataSyncId = activeAccountDataSyncId(currentDataSyncId, accounts)
                resolvedDelegatedSessionId =
                    delegatedSessionIdFor(resolvedDataSyncId, accounts)?.takeIf(String::isNotBlank)
                        ?: delegatedSessionIdFromDataSyncId(resolvedDataSyncId)
            } else if (resolvedDelegatedSessionId == null) {
                resolvedDelegatedSessionId = delegatedSessionIdFromDataSyncId(currentDataSyncId)
            }
            return candidate.copy(
                visitorData = resolvedVisitorData?.takeIf(String::isNotBlank),
                dataSyncId = resolvedDataSyncId.takeIf(String::isNotBlank),
                delegatedSessionId = resolvedDelegatedSessionId?.takeIf(String::isNotBlank),
                profile = profile,
            )
        } finally {
            isolated.close()
        }
    }

    /** Reads the live account menu. Returns null when the response carries no account header. */
    override suspend fun fetchProfile(): AccountProfile? = fetchProfile(innerTube)

    private suspend fun fetchProfile(client: InnerTube): AccountProfile? {
        val response = request("accountMenu") { client.accountMenu(YouTubeClient.WEB_REMIX) }
        if (response.status.value !in 200..299) {
            throw AccountError.Http("accountMenu", response.status.value)
        }
        val text = readBody(response)
        val decoded =
            try {
                json.decodeFromString<AccountMenuResponse>(text)
            } catch (_: Exception) {
                throw AccountError.InvalidResponse
            }
        return extractProfile(decoded)
    }

    private suspend fun fetchAccounts(client: InnerTube): List<RemoteAccountIdentity> {
        val response = request("accountsList") { client.accountsList(YouTubeClient.WEB_REMIX) }
        if (response.status.value !in 200..299) {
            throw AccountError.Http("accountsList", response.status.value)
        }
        val text = readBody(response)
        val decoded =
            try {
                json.decodeFromString<AccountsListResponse>(text)
            } catch (_: Exception) {
                throw AccountError.InvalidResponse
            }
        return decoded.extractAccounts().map { account ->
            RemoteAccountIdentity(
                name = account.displayName,
                isSelected = account.isSelected,
                pageId = account.pageId,
                dataSyncId = account.dataSyncId,
            )
        }
    }

    /**
     * Raw authenticated browse for account/library pages. Non-2xx responses map to [AccountError.Http].
     * Callers check [SignedOutMarker] before parsing the returned JSON text.
     */
    override suspend fun browseRaw(
        browseId: String,
        params: String?,
        continuation: String?,
        visitorData: String?,
    ): String {
        if (continuation == null) {
            try {
                innerTube.fetchFreshVisitorData(innerTube.sessionSnapshot())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Browse can proceed with the session's existing visitor data.
            }
        }
        val response =
            request("browse") {
                innerTube.browse(
                    client = YouTubeClient.WEB_REMIX,
                    browseId = if (continuation == null) browseId else null,
                    params = params,
                    continuation = continuation,
                    setLogin = true,
                    requestVisitorData = visitorData,
                )
            }
        if (response.status.value !in 200..299) {
            throw AccountError.Http("browse", response.status.value)
        }
        return readBody(response)
    }

    /**
     * Runs a like or unlike write against a session-bound snapshot. InnerTubeX already
     * retries nothing and cancels when the session changes mid-request.
     */
    override suspend fun setVideoLiked(
        videoId: String,
        liked: Boolean,
    ): String {
        val operation = if (liked) "likeVideo" else "unlikeVideo"
        val response =
            request(operation) {
                val snapshot = innerTube.sessionSnapshot()
                if (liked) {
                    innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId, snapshot)
                } else {
                    innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, videoId, snapshot)
                }
            }
        if (response.status.value !in 200..299) {
            throw AccountError.Http(operation, response.status.value)
        }
        return readBody(response)
    }

    override fun close() {
        innerTube.close()
        httpClient.close()
    }

    private suspend fun request(
        operation: String,
        block: suspend () -> HttpResponse,
    ): HttpResponse =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: AccountError) {
            throw error
        } catch (error: InnerTubeHttpException) {
            throw AccountError.Http(error.operation, error.status.value)
        } catch (_: Exception) {
            throw AccountError.Network
        }

    private suspend fun readBody(response: HttpResponse): String =
        try {
            response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            throw AccountError.Network
        }

    private fun extractProfile(response: AccountMenuResponse): AccountProfile? {
        for (action in response.actions) {
            val popup = action.openPopupAction?.popup ?: continue
            val renderer =
                popup.multiPageMenuRenderer ?: popup.popupContent?.multiPageMenuRenderer ?: continue
            val header = renderer.header?.activeAccountHeaderRenderer ?: continue
            val info = header.toAccountInfo()
            return AccountProfile(
                name = info.name.takeIf { it.isNotBlank() && it != "Unknown" } ?: "Google account",
                email = info.email?.takeIf(String::isNotBlank),
                channelHandle = info.channelHandle?.takeIf(String::isNotBlank),
                thumbnailUrl = info.thumbnailUrl?.takeIf(String::isNotBlank),
            )
        }
        return null
    }

    private companion object {
        const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
    }
}

private fun createDefaultHttpClient(): HttpClient =
    HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
            requestTimeoutMillis = 20_000
        }
    }
