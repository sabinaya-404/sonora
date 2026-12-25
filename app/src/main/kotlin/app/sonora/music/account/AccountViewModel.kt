package app.sonora.music.account

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import app.sonora.account.AccountError
import app.sonora.account.AccountRepository
import app.sonora.account.AccountSession
import app.sonora.account.AccountSessionStore
import app.sonora.account.AccountTokenParser
import app.sonora.account.InnerTubeAccountClient
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibrary
import app.sonora.account.RemoteLibraryItem
import app.sonora.account.RemotePage
import app.sonora.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_PAGES_PER_SECTION = 10

private enum class RemoteSection(
    val browseId: String,
    val skipFirstItem: Boolean,
    val isPlaylist: Boolean = false,
) {
    PLAYLISTS(RemoteLibrary.LIKED_PLAYLISTS_BROWSE_ID, skipFirstItem = true),
    LIKED_SONGS(RemoteLibrary.LIKED_SONGS_BROWSE_ID, skipFirstItem = false, isPlaylist = true),
    ARTISTS(RemoteLibrary.SUBSCRIBED_ARTISTS_BROWSE_ID, skipFirstItem = false),
    ALBUMS(RemoteLibrary.SUBSCRIBED_ALBUMS_BROWSE_ID, skipFirstItem = false),
}

/**
 * Owns the connected Google account state and the read-only remote library sections.
 * Signed-out launches only read local encrypted storage; no network call happens without a session.
 */
class AccountViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AccountSessionStore(application)
    private val repository = AccountRepository(store, InnerTubeAccountClient())
    private val pendingLikesStore = PendingLikesStore(application)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    /** Bumped whenever the connected account changes or expires so in-flight results are dropped. */
    private var generation = 0L
    private var restoreJob: Job? = null
    private var connectJob: Job? = null
    private var homeJob: Job? = null
    private var playlistsJob: Job? = null
    private var likedSongsJob: Job? = null
    private var artistsJob: Job? = null
    private var albumsJob: Job? = null
    private var detailJob: Job? = null
    private var pendingLikesJob: Job? = null

    init {
        restoreJob = scope.launch {
            val hadStored =
                try {
                    store.load() != null
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    false
                }
            if (!hadStored) return@launch
            val token = generation
            val restored =
                try {
                    repository.restore()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            if (generation != token) return@launch
            if (restored != null) {
                generation++
                _uiState.update { it.copy(session = restored, needsReconnect = false) }
                flushPendingLikes()
            } else {
                _uiState.update { it.copy(session = null, needsReconnect = true) }
            }
        }
    }

    fun connectFromToken(input: String) {
        startConnect(clearWeb = false) { repository.connectFromToken(input) }
    }

    fun connectFromCookie(
        cookie: String,
        visitorData: String?,
        dataSyncId: String?,
        authUser: String?,
    ) {
        val cleanCookie = AccountTokenParser.sanitizeCookie(cookie)
        if (cleanCookie.isBlank() || !AccountTokenParser.hasSupportedAuthCookie(cleanCookie)) {
            _uiState.update {
                it.copy(
                    connectErrorMessage =
                        "Google sign-in finished without a YouTube Music session. Try another account or paste a token.",
                )
            }
            return
        }
        val session =
            AccountSession(
                cookie = cleanCookie,
                visitorData =
                    visitorData
                        ?.let(AccountTokenParser::sanitizeVisitorData)
                        ?.takeIf(String::isNotBlank),
                dataSyncId =
                    dataSyncId
                        ?.let(AccountTokenParser::sanitizeDataSyncId)
                        ?.takeIf(String::isNotBlank),
                authUser = authUser?.let(AccountTokenParser::sanitizeAuthUser) ?: "0",
            )
        startConnect(clearWeb = true) { repository.connect(session) }
    }

    private fun startConnect(
        clearWeb: Boolean,
        block: suspend () -> AccountSession,
    ) {
        if (_uiState.value.isConnecting) return
        restoreJob?.cancel()
        connectJob?.cancel()
        _uiState.update { it.copy(isConnecting = true, connectErrorMessage = null) }
        connectJob = scope.launch {
            try {
                val session = block()
                cancelRemoteJobs()
                generation++
                _uiState.update {
                    it.copy(
                        session = session,
                        isConnecting = false,
                        connectErrorMessage = null,
                        needsReconnect = false,
                        connectSuccessCount = it.connectSuccessCount + 1,
                        home = AccountHomeState(),
                        playlists = RemoteListState(),
                        likedSongs = RemoteListState(),
                        artists = RemoteListState(),
                        albums = RemoteListState(),
                        playlistDetail = RemotePlaylistState(),
                    )
                }
                if (clearWeb) clearWebSignInData()
                flushPendingLikes()
            } catch (error: CancellationException) {
                throw error
            } catch (error: AccountError) {
                _uiState.update {
                    it.copy(isConnecting = false, connectErrorMessage = connectErrorText(error))
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectErrorMessage = "Couldn't connect the account. Try again.",
                    )
                }
            }
        }
    }

    fun cancelPendingConnect() {
        connectJob?.cancel()
        connectJob = null
        _uiState.update { it.copy(isConnecting = false) }
    }

    fun clearConnectError() {
        if (_uiState.value.connectErrorMessage != null) {
            _uiState.update { it.copy(connectErrorMessage = null) }
        }
    }

    fun signOut() {
        restoreJob?.cancel()
        connectJob?.cancel()
        cancelRemoteJobs()
        generation++
        _uiState.value = AccountUiState()
        scope.launch {
            try {
                repository.signOut()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The UI is signed out; never keep showing account data after a clear failure.
            }
            clearWebSignInData()
        }
    }

    private fun expireSession() {
        pendingLikesJob?.cancel()
        pendingLikesJob = null
        cancelRemoteJobs()
        generation++
        _uiState.update {
            it.copy(
                session = null,
                isConnecting = false,
                needsReconnect = true,
                home = AccountHomeState(),
                playlists = RemoteListState(),
                likedSongs = RemoteListState(),
                artists = RemoteListState(),
                albums = RemoteListState(),
                playlistDetail = RemotePlaylistState(),
            )
        }
    }

    // Liked-songs sync (Phase 3b): local favorites stay authoritative; remote writes
    // go through the pending ledger, tied to the account that queued them.

    /**
     * Records a favorite toggle for remote sync. Only `yt:` tracks with a connected
     * account that has a stable [AccountSession.syncKey] create ledger entries;
     * everything else stays local-only. The write itself never blocks the toggle.
     */
    fun setTrackLiked(track: Track, liked: Boolean) {
        val videoId = track.id.removePrefix("yt:").takeIf { track.id.startsWith("yt:") } ?: return
        if (videoId.isBlank()) return
        val accountKey = _uiState.value.session?.syncKey() ?: return
        pendingLikesJob?.cancel()
        pendingLikesJob =
            scope.launch {
                try {
                    pendingLikesStore.enqueue(accountKey, videoId, liked)
                    // This job is pendingLikesJob; clear it so flushPendingLikes doesn't skip itself.
                    pendingLikesJob = null
                    flushPendingLikes()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Best effort: the entry stays queued for the next flush.
                }
            }
    }

    /** Drains this account's pending likes. Failures stay queued; auth failures expire the session. */
    fun flushPendingLikes() {
        val accountKey = _uiState.value.session?.syncKey() ?: return
        if (pendingLikesJob?.isActive == true) return
        val token = generation
        pendingLikesJob =
            scope.launch {
                try {
                    val pending = pendingLikesStore.pendingFor(accountKey)
                    var drainedAny = false
                    for (entry in pending) {
                        if (generation != token) return@launch
                        repository.setVideoLiked(
                            entry.videoId,
                            entry.liked,
                            expectedAccountKey = accountKey,
                        )
                        if (generation != token) return@launch
                        pendingLikesStore.remove(entry.accountKey, entry.videoId)
                        drainedAny = true
                    }
                    if (drainedAny && generation == token) loadLikedSongs(refresh = true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AccountError) {
                    if (generation != token) return@launch
                    if (error.isExpiredSession()) expireSession()
                    // Network/HTTP/invalid failures keep their entries queued.
                } catch (_: Exception) {
                    // Keep entries queued for a later flush.
                }
            }
    }

    // Personalized Home

    fun loadHome(refresh: Boolean = false) {
        if (_uiState.value.session == null) return
        val existing = _uiState.value.home
        if (existing.isLoading || existing.isLoadingMore) return
        if (!refresh && existing.hasLoaded) return
        val token = generation
        homeJob?.cancel()
        _uiState.update {
            it.copy(home = it.home.copy(isLoading = true, errorMessage = null, errorFromLoadMore = false))
        }
        homeJob =
            scope.launch {
                try {
                    val page = repository.browseHome()
                    if (generation != token) return@launch
                    _uiState.update { state ->
                        state.copy(home = state.home.withFirstPage(page))
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AccountError) {
                    if (generation != token) return@launch
                    if (error.isExpiredSession()) {
                        expireSession()
                    } else {
                        _uiState.update {
                            it.copy(
                                home =
                                    it.home.copy(
                                        isLoading = false,
                                        errorMessage = remoteErrorText(error),
                                        errorFromLoadMore = false,
                                    ),
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (generation != token) return@launch
                    _uiState.update {
                        it.copy(
                            home =
                                it.home.copy(
                                    isLoading = false,
                                    errorMessage = "Couldn't load your home feed. Try again.",
                                    errorFromLoadMore = false,
                                ),
                        )
                    }
                }
            }
    }

    fun refreshHome() = loadHome(refresh = true)

    fun loadMoreHome() {
        if (_uiState.value.session == null) return
        val current = _uiState.value.home
        val cursor = current.continuation ?: return
        if (current.isLoading || current.isLoadingMore) return
        val token = generation
        _uiState.update {
            it.copy(home = it.home.copy(isLoadingMore = true, errorMessage = null, errorFromLoadMore = false))
        }
        homeJob =
            scope.launch {
                try {
                    val page = repository.browseHome(cursor)
                    if (generation != token) return@launch
                    _uiState.update { state ->
                        state.copy(home = state.home.appendPage(cursor, page))
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AccountError) {
                    if (generation != token) return@launch
                    if (error.isExpiredSession()) {
                        expireSession()
                    } else {
                        _uiState.update {
                            it.copy(
                                home =
                                    it.home.copy(
                                        isLoadingMore = false,
                                        errorMessage = remoteErrorText(error),
                                        errorFromLoadMore = true,
                                    ),
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (generation != token) return@launch
                    _uiState.update {
                        it.copy(
                            home =
                                it.home.copy(
                                    isLoadingMore = false,
                                    errorMessage = "Couldn't load more. Try again.",
                                    errorFromLoadMore = true,
                                ),
                        )
                    }
                }
            }
    }

    // Read-only remote library sections

    fun loadPlaylists(refresh: Boolean = false) = loadSection(RemoteSection.PLAYLISTS, refresh)

    fun loadMorePlaylists() = loadMoreSection(RemoteSection.PLAYLISTS)

    fun loadLikedSongs(refresh: Boolean = false) = loadSection(RemoteSection.LIKED_SONGS, refresh)

    fun loadMoreLikedSongs() = loadMoreSection(RemoteSection.LIKED_SONGS)

    fun loadArtists(refresh: Boolean = false) = loadSection(RemoteSection.ARTISTS, refresh)

    fun loadMoreArtists() = loadMoreSection(RemoteSection.ARTISTS)

    fun loadAlbums(refresh: Boolean = false) = loadSection(RemoteSection.ALBUMS, refresh)

    fun loadMoreAlbums() = loadMoreSection(RemoteSection.ALBUMS)

    private fun listState(section: RemoteSection): RemoteListState =
        when (section) {
            RemoteSection.PLAYLISTS -> _uiState.value.playlists
            RemoteSection.LIKED_SONGS -> _uiState.value.likedSongs
            RemoteSection.ARTISTS -> _uiState.value.artists
            RemoteSection.ALBUMS -> _uiState.value.albums
        }

    private fun updateList(
        section: RemoteSection,
        transform: (RemoteListState) -> RemoteListState,
    ) {
        _uiState.update { state ->
            when (section) {
                RemoteSection.PLAYLISTS -> state.copy(playlists = transform(state.playlists))
                RemoteSection.LIKED_SONGS -> state.copy(likedSongs = transform(state.likedSongs))
                RemoteSection.ARTISTS -> state.copy(artists = transform(state.artists))
                RemoteSection.ALBUMS -> state.copy(albums = transform(state.albums))
            }
        }
    }

    private fun sectionJob(section: RemoteSection): Job? =
        when (section) {
            RemoteSection.PLAYLISTS -> playlistsJob
            RemoteSection.LIKED_SONGS -> likedSongsJob
            RemoteSection.ARTISTS -> artistsJob
            RemoteSection.ALBUMS -> albumsJob
        }

    private fun setSectionJob(section: RemoteSection, job: Job?) {
        when (section) {
            RemoteSection.PLAYLISTS -> playlistsJob = job
            RemoteSection.LIKED_SONGS -> likedSongsJob = job
            RemoteSection.ARTISTS -> artistsJob = job
            RemoteSection.ALBUMS -> albumsJob = job
        }
    }

    private fun cancelSection(section: RemoteSection) {
        sectionJob(section)?.cancel()
        setSectionJob(section, null)
    }

    private fun cancelRemoteJobs() {
        pendingLikesJob?.cancel()
        pendingLikesJob = null
        RemoteSection.entries.forEach(::cancelSection)
        homeJob?.cancel()
        homeJob = null
        detailJob?.cancel()
        detailJob = null
    }

    private fun loadSection(section: RemoteSection, refresh: Boolean) {
        if (_uiState.value.session == null) return
        val existing = listState(section)
        if (existing.isLoading || existing.isLoadingMore) return
        if (!refresh && existing.hasLoaded) return
        val token = generation
        cancelSection(section)
        updateList(section) { it.copy(isLoading = true, errorMessage = null, errorFromLoadMore = false) }
        val job = scope.launch {
            try {
                val page =
                    if (section.isPlaylist) {
                        repository.browsePlaylistPage(browseId = section.browseId)
                    } else {
                        repository.browseListPage(
                            browseId = section.browseId,
                            skipFirstItem = section.skipFirstItem,
                        )
                    }
                if (generation != token) return@launch
                val items = section.displayItems(page.items)
                updateList(section) {
                    it.copy(
                        items = items,
                        isLoading = false,
                        hasLoaded = true,
                        nextContinuation = page.continuation?.takeIf(String::isNotBlank),
                        pagesLoaded = 1,
                        errorMessage = null,
                        errorFromLoadMore = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: AccountError) {
                if (generation != token) return@launch
                if (error.isExpiredSession()) {
                    expireSession()
                } else {
                    updateList(section) {
                        it.copy(
                            isLoading = false,
                            errorMessage = remoteErrorText(error),
                            errorFromLoadMore = false,
                        )
                    }
                }
            } catch (_: Exception) {
                if (generation != token) return@launch
                updateList(section) {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Couldn't load your library. Try again.",
                        errorFromLoadMore = false,
                    )
                }
            }
        }
        setSectionJob(section, job)
    }

    private fun loadMoreSection(section: RemoteSection) {
        if (_uiState.value.session == null) return
        val current = listState(section)
        val continuation = current.nextContinuation ?: return
        if (current.isLoading || current.isLoadingMore) return
        if (current.pagesLoaded >= MAX_PAGES_PER_SECTION) return
        val token = generation
        updateList(section) { it.copy(isLoadingMore = true, errorMessage = null, errorFromLoadMore = false) }
        val job = scope.launch {
            try {
                val page =
                    if (section.isPlaylist) {
                        repository.browsePlaylistPage(
                            browseId = section.browseId,
                            continuation = continuation,
                        )
                    } else {
                        repository.browseListPage(
                            browseId = section.browseId,
                            continuation = continuation,
                            skipFirstItem = false,
                        )
                    }
                if (generation != token) return@launch
                val newItems = section.displayItems(page.items)
                updateList(section) { latest ->
                    if (latest.nextContinuation != continuation) {
                        latest.copy(isLoadingMore = false)
                    } else {
                        latest.copy(
                            items = mergeUnique(latest.items, newItems),
                            isLoadingMore = false,
                            nextContinuation =
                                page.continuation?.takeIf { it.isNotBlank() && it != continuation },
                            pagesLoaded = latest.pagesLoaded + 1,
                            errorMessage = null,
                            errorFromLoadMore = false,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: AccountError) {
                if (generation != token) return@launch
                if (error.isExpiredSession()) {
                    expireSession()
                } else {
                    updateList(section) {
                        it.copy(
                            isLoadingMore = false,
                            errorMessage = remoteErrorText(error),
                            errorFromLoadMore = true,
                        )
                    }
                }
            } catch (_: Exception) {
                if (generation != token) return@launch
                updateList(section) {
                    it.copy(
                        isLoadingMore = false,
                        errorMessage = "Couldn't load more. Try again.",
                        errorFromLoadMore = true,
                    )
                }
            }
        }
        setSectionJob(section, job)
    }

    private fun RemoteSection.displayItems(items: List<RemoteLibraryItem>): List<RemoteLibraryItem> =
        when (this) {
            RemoteSection.PLAYLISTS -> RemoteLibrary.visiblePlaylists(items)
            RemoteSection.LIKED_SONGS ->
                items.filter { item -> item.kind == RemoteItemKind.SONG && item.id.isNotBlank() }
            else -> items
        }

    private fun mergeUnique(
        existing: List<RemoteLibraryItem>,
        incoming: List<RemoteLibraryItem>,
    ): List<RemoteLibraryItem> {
        val seen = existing.mapTo(HashSet()) { it.kind to it.id }
        return existing + incoming.filter { seen.add(it.kind to it.id) }
    }

    // Read-only playlist detail

    fun openRemotePlaylist(
        browseId: String,
        title: String = "",
    ) {
        if (_uiState.value.session == null) return
        detailJob?.cancel()
        val token = generation
        _uiState.update {
            it.copy(
                playlistDetail =
                    RemotePlaylistState(
                        browseId = browseId,
                        title = title,
                        isLoading = true,
                    ),
            )
        }
        detailJob =
            scope.launch {
                fetchPlaylistFirstPage(browseId, token)
            }
    }

    fun refreshRemotePlaylist() {
        val detail = _uiState.value.playlistDetail
        val browseId = detail.browseId ?: return
        openRemotePlaylist(browseId, detail.title)
    }

    fun loadMoreRemotePlaylist() {
        val detail = _uiState.value.playlistDetail
        val browseId = detail.browseId ?: return
        val continuation = detail.nextContinuation ?: return
        if (_uiState.value.session == null) return
        if (detail.isLoading || detail.isLoadingMore) return
        if (detail.pagesLoaded >= MAX_PAGES_PER_SECTION) return
        val token = generation
        _uiState.update {
            it.copy(
                playlistDetail =
                    it.playlistDetail.copy(
                        isLoadingMore = true,
                        errorMessage = null,
                        errorFromLoadMore = false,
                    ),
            )
        }
        detailJob =
            scope.launch {
                try {
                    val page = repository.browsePlaylistPage(browseId, continuation = continuation)
                    if (generation != token) return@launch
                    val songs = page.songs()
                    _uiState.update { state ->
                        val latest = state.playlistDetail
                        if (latest.browseId != browseId || latest.nextContinuation != continuation) {
                            state
                        } else {
                            state.copy(
                                playlistDetail =
                                    latest.copy(
                                        items = mergeUnique(latest.items, songs),
                                        isLoadingMore = false,
                                        nextContinuation =
                                            page.continuation?.takeIf { it.isNotBlank() && it != continuation },
                                        pagesLoaded = latest.pagesLoaded + 1,
                                        errorMessage = null,
                                        errorFromLoadMore = false,
                                    ),
                            )
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AccountError) {
                    if (generation != token) return@launch
                    if (error.isExpiredSession()) {
                        expireSession()
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                playlistDetail =
                                    state.playlistDetail.copy(
                                        isLoadingMore = false,
                                        errorMessage = remoteErrorText(error),
                                        errorFromLoadMore = true,
                                    ),
                            )
                        }
                    }
                } catch (_: Exception) {
                    if (generation != token) return@launch
                    _uiState.update { state ->
                        state.copy(
                            playlistDetail =
                                state.playlistDetail.copy(
                                    isLoadingMore = false,
                                    errorMessage = "Couldn't load more. Try again.",
                                    errorFromLoadMore = true,
                                ),
                        )
                    }
                }
            }
    }

    private suspend fun fetchPlaylistFirstPage(browseId: String, token: Long) {
        try {
            val page = repository.browsePlaylistPage(browseId)
            if (generation != token) return
            val songs = page.songs()
            _uiState.update { state ->
                val latest = state.playlistDetail
                if (latest.browseId != browseId) {
                    state
                } else {
                    state.copy(
                        playlistDetail =
                            latest.copy(
                                title = page.title?.takeIf(String::isNotBlank) ?: latest.title,
                                thumbnailUrl = page.thumbnailUrl,
                                items = songs,
                                isLoading = false,
                                nextContinuation = page.continuation?.takeIf(String::isNotBlank),
                                pagesLoaded = 1,
                                errorMessage = null,
                                errorFromLoadMore = false,
                            ),
                    )
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: AccountError) {
            if (generation != token) return
            if (error.isExpiredSession()) {
                expireSession()
            } else {
                _uiState.update { state ->
                    if (state.playlistDetail.browseId != browseId) {
                        state
                    } else {
                        state.copy(
                            playlistDetail =
                                state.playlistDetail.copy(
                                    isLoading = false,
                                    errorMessage = remoteErrorText(error),
                                    errorFromLoadMore = false,
                                ),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            if (generation != token) return
            _uiState.update { state ->
                if (state.playlistDetail.browseId != browseId) {
                    state
                } else {
                    state.copy(
                        playlistDetail =
                            state.playlistDetail.copy(
                                isLoading = false,
                                errorMessage = "Couldn't load this playlist. Try again.",
                                errorFromLoadMore = false,
                            ),
                    )
                }
            }
        }
    }

    private fun RemotePage.songs(): List<RemoteLibraryItem> =
        items.filter { it.kind == RemoteItemKind.SONG && it.id.isNotBlank() }

    private fun remoteErrorText(error: AccountError): String =
        when (error) {
            AccountError.Network -> "Couldn't reach YouTube Music. Check your connection and try again."
            is AccountError.Http -> "YouTube Music couldn't load this right now (HTTP ${error.status})."
            AccountError.InvalidResponse -> "YouTube Music returned an unexpected response. Try again."
            AccountError.SignedOut, AccountError.SessionExpired ->
                "Your Google account session expired. Reconnect to see your library."
            AccountError.InvalidToken -> "Couldn't read the account token."
        }

    private fun connectErrorText(error: AccountError): String =
        when (error) {
            AccountError.InvalidToken ->
                "That doesn't look like a YouTube Music account token. Paste the full cookie or token block."
            AccountError.SignedOut ->
                "That sign-in didn't include a YouTube Music session. Try again or paste a token."
            AccountError.SessionExpired -> "Your Google account session expired. Try signing in again."
            AccountError.Network -> "Couldn't reach Google. Check your connection and try again."
            is AccountError.Http -> "Google rejected the sign-in (HTTP ${error.status}). Try again."
            AccountError.InvalidResponse -> "Google returned an unexpected response. Try again."
        }

    private fun AccountError.isExpiredSession(): Boolean =
        this is AccountError.SessionExpired || this is AccountError.SignedOut

    private fun clearWebSignInData() {
        clearWebSignInCookies()
        runCatching {
            WebView(getApplication()).apply {
                clearCache(true)
                clearFormData()
                clearHistory()
                destroy()
            }
        }
    }

    override fun onCleared() {
        scope.cancel()
        runCatching { repository.close() }
        super.onCleared()
    }
}
