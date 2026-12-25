package app.sonora.music.playback

import android.app.Application
import android.content.ComponentName
import android.database.ContentObserver
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sonora.music.media.AudioPermissions
import app.sonora.music.media.LocalMusicRepository
import app.sonora.music.media.MediaStoreArtworkResolver
import app.sonora.music.media.MediaStoreAudioTrackSource
import app.sonora.music.media.MissingAudioPermissionException
import app.sonora.sources.LyricsFetcher
import app.sonora.sources.YouTubeMusicSource
import app.sonora.sources.parseSyncedLyrics
import app.sonora.model.Track
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HomeSectionLayout {
    CARDS,
    ROWS,
    COLUMNS,
}

data class LyricLine(
    val timeMs: Long?,
    val text: String,
)

internal fun activeLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    var active = -1
    lines.forEachIndexed { index, line ->
        val time = line.timeMs ?: return@forEachIndexed
        if (time <= positionMs) active = index
    }
    return active
}

data class HomeSection(
    val title: String,
    val tracks: List<Track>,
    val layout: HomeSectionLayout,
    /** Signed-in feed items in server order (songs, albums, playlists); empty for unsigned sections. */
    val remoteItems: List<app.sonora.account.RemoteLibraryItem> = emptyList(),
)

private val HOME_MOOD_QUERIES = listOf(
    "Energize" to "best energizing songs",
    "Feel good" to "feel good songs",
    "Relax" to "relaxing songs",
    "Workout" to "gym workout songs",
)

private val HOME_SPAM_WORDS = listOf("instrumental", "karaoke", "backing track", "1 hour", "loop")

private fun isFeedSong(track: Track): Boolean {
    if (track.durationMs !in 1..(10 * 60 * 1000)) return false
    val title = track.title.lowercase()
    return HOME_SPAM_WORDS.none { word -> word in title }
}

data class PlaybackUiState(
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val currentTrack: Track? = null,
    val queueTracks: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val durationMs: Long = 0L,
    val audioInfo: String? = null,
    val artwork: Bitmap? = null,
    val volume: Float = 1f,
    val recents: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val lyricsTrackId: String? = null,
    val lyricsLines: List<LyricLine> = emptyList(),
    val isLoadingLyrics: Boolean = false,
    val lyricsInstrumental: Boolean = false,
    val playlists: List<Playlist> = emptyList(),
    val sleepTimerMinutes: Int = 0,
    val sleepTimerEndsAtMs: Long = 0L,
    val sleepAtTrackEnd: Boolean = false,
    val playbackSpeed: Float = 1f,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val glassMode: GlassMode = GlassMode.OFF,
    val showStatsForNerds: Boolean = false,
    val downloads: List<DownloadedEntry> = emptyList(),
    val downloadingIds: Set<String> = emptySet(),
    val downloadErrorMessage: String? = null,
    val isConnecting: Boolean = true,
    val connectionError: String? = null,
    val homeSections: List<HomeSection> = emptyList(),
    val isLoadingHome: Boolean = false,
    val isLoadingMoreHome: Boolean = false,
    val hasMoreHome: Boolean = false,
    val homeErrorFromLoadMore: Boolean = false,
    val homeErrorMessage: String? = null,
    val searchResults: List<Track> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchFilter: String = "music_songs",
    val hasNextSearchPage: Boolean = false,
    val isLoadingMore: Boolean = false,
    val searchErrorMessage: String? = null,
)

class PlaybackViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = LocalMusicRepository(MediaStoreAudioTrackSource(application))
    private val artworkResolver = MediaStoreArtworkResolver(application)
    private val recentStore = RecentTracksStore(application)
    private val favoritesStore = FavoritesStore(application)
    private val playlistsStore = PlaylistsStore(application)
    private val youTubeSource = YouTubeMusicSource()
    private val lyricsFetcher = LyricsFetcher()
    private val downloadStore = DownloadStore(application)
    private val trackDownloader = TrackDownloader(application, downloadStore)
    private val themeStore = ThemeStore(application)
    private val settingsStore = PlaybackSettingsStore(application)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private var mediaController: MediaController? = null
    private var connecting = false
    private var connectAttempt = 0
    private var artworkTrackId: String? = null
    private var pendingTrack: Track? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var sleepJob: Job? = null
    private var sleepEndTrackId: String? = null

    // Declared before init: connect() runs during construction and needs it.
    private val controllerCallback = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (controller !== mediaController) return
            controller.removeListener(playerListener)
            controller.release()
            mediaController = null
            _uiState.update {
                it.copy(
                    currentTrack = null,
                    queueTracks = emptyList(),
                    queueIndex = -1,
                    isPlaying = false,
                    isBuffering = false,
                    sleepTimerMinutes = 0,
                    sleepTimerEndsAtMs = 0L,
                    sleepAtTrackEnd = false,
                    isConnecting = false,
                    connectionError = "Playback disconnected.",
                )
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            scope.launch { refresh() }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w("SonoraPlayback", "Player error", error)
            scope.launch {
                _uiState.update {
                    it.copy(
                        errorMessage = "Playback failed. Please try another track.",
                    )
                }
            }
        }
    }

    private var rescanJob: Job? = null

    private val libraryObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleLibraryRescan()
        }
    }

    private fun scheduleLibraryRescan() {
        if (!AudioPermissions.hasAudioPermission(getApplication())) return
        rescanJob?.cancel()
        rescanJob = viewModelScope.launch {
            delay(800L)
            scan()
        }
    }

    init {
        connect()
        getApplication<Application>().contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            libraryObserver,
        )
        scope.launch {
            recentStore.recents.collect { tracks ->
                _uiState.update { it.copy(recents = tracks) }
            }
        }
        scope.launch {
            favoritesStore.favorites.collect { tracks ->
                _uiState.update { it.copy(favorites = tracks) }
            }
        }
        scope.launch {
            playlistsStore.playlists.collect { playlists ->
                _uiState.update { it.copy(playlists = playlists) }
            }
        }
        scope.launch {
            downloadStore.downloads.collect { entries ->
                _uiState.update { it.copy(downloads = entries) }
            }
        }
        scope.launch {
            themeStore.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        scope.launch {
            themeStore.glassMode.collect { mode ->
                _uiState.update { it.copy(glassMode = mode) }
            }
        }
        scope.launch {
            settingsStore.statsForNerds.collect { enabled ->
                _uiState.update { it.copy(showStatsForNerds = enabled) }
            }
        }
        scope.launch {
            while (isActive) {
                delay(500L)
                if (mediaController?.isPlaying == true) {
                    refreshPosition()
                }
            }
        }
    }

    fun scan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.scan() }
                .onSuccess { tracks ->
                    _uiState.update { it.copy(tracks = tracks, isLoading = false) }
                    val pending = pendingTrack
                    if (pending != null && !pending.id.startsWith("yt:")) {
                        pendingTrack = null
                        playTrack(pending)
                    }
                }
                .onFailure { error ->
                    if (pendingTrack?.id?.startsWith("yt:") != true) pendingTrack = null
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (error is MissingAudioPermissionException) {
                                "Allow access to audio files to browse your library."
                            } else {
                                "Could not read your library. Please try again."
                            },
                        )
                    }
                }
        }
    }

    fun refreshHomeFeed() {
        if (_uiState.value.isLoadingHome) return
        _uiState.update { it.copy(homeSections = emptyList(), homeErrorMessage = null) }
        loadHomeTracks()
    }

    fun loadHomeTracks() {
        val state = _uiState.value
        if (state.isLoadingHome) return
        if (state.homeSections.isNotEmpty() && state.homeErrorMessage == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHome = true, homeErrorMessage = null) }
            val recents = try {
                recentStore.recents.first()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.value.recents
            }
            val sections = try {
                // Home is the streaming feed; local plays stay in Library only.
                loadNetworkHomeSections(recents.filter { track -> track.id.startsWith("yt:") })
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("SonoraPlayback", "Home sections load failed", error)
                emptyList()
            }
            _uiState.update {
                it.copy(
                    homeSections = sections,
                    isLoadingHome = false,
                    homeErrorMessage = if (sections.isEmpty()) {
                        "Could not load your home feed."
                    } else {
                        null
                    },
                )
            }
        }
    }

    // Fresh source instances per query: search() keeps pagination state per instance.
    private suspend fun loadNetworkHomeSections(recents: List<Track>): List<HomeSection> =
        coroutineScope {
            val recentsIds = recents.map { track -> track.id }.toSet()
            val trending = async(Dispatchers.IO) {
                sectionTracks { YouTubeMusicSource().trendingSongs(12) }
                    ?.takeIf { tracks -> tracks.isNotEmpty() }
                    ?.let { tracks -> HomeSection("Trending songs", tracks, HomeSectionLayout.CARDS) }
            }
            val artistName = recents.firstOrNull { track -> track.artist.isNotBlank() }?.artist
            val artistSection = async(Dispatchers.IO) {
                artistName?.let { name ->
                    sectionTracks {
                        YouTubeMusicSource().search(name, 8).results
                            .map { result -> result.track }
                            .filter { track -> track.id !in recentsIds }
                            .distinctBy { track -> "${track.title.lowercase()}|${track.artist.lowercase()}" }
                            .take(6)
                    }?.takeIf { tracks -> tracks.isNotEmpty() }
                        ?.let { tracks -> HomeSection("Because you listened to $name", tracks, HomeSectionLayout.ROWS) }
                }
            }
            val moods = HOME_MOOD_QUERIES.map { (title, query) ->
                async(Dispatchers.IO) {
                    sectionTracks {
                        YouTubeMusicSource().search(query, 10).results
                            .map { result -> result.track }
                            .filter { track -> isFeedSong(track) }
                            .distinctBy { track -> "${track.title.lowercase()}|${track.artist.lowercase()}" }
                            .take(8)
                    }?.takeIf { tracks -> tracks.isNotEmpty() }
                        ?.let { tracks -> HomeSection(title, tracks, HomeSectionLayout.CARDS) }
                }
            }
            val covers = async(Dispatchers.IO) {
                sectionTracks {
                    YouTubeMusicSource().search("popular cover songs", 10).results
                        .map { result -> result.track }
                        .filter { track -> track.durationMs in 1..(15 * 60 * 1000) }
                        .distinctBy { track -> track.id }
                        .take(8)
                }?.takeIf { tracks -> tracks.isNotEmpty() }
                    ?.let { tracks -> HomeSection("Covers and remixes", tracks, HomeSectionLayout.CARDS) }
            }
            listOfNotNull(trending.await(), artistSection.await()) +
                moods.awaitAll().filterNotNull() +
                listOfNotNull(covers.await())
        }

    private suspend fun sectionTracks(block: suspend () -> List<Track>): List<Track>? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("SonoraPlayback", "Home section load failed", error)
            null
        }

    fun searchYouTube(query: String, filter: String? = null) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            searchJob = null
            moreJob?.cancel()
            moreJob = null
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    isSearching = false,
                    isLoadingMore = false,
                    hasNextSearchPage = false,
                    hasSearched = false,
                    searchErrorMessage = null,
                )
            }
            return
        }
        val effectiveFilter = filter ?: _uiState.value.searchFilter
        searchJob?.cancel()
        moreJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    isLoadingMore = false,
                    hasNextSearchPage = false,
                    searchFilter = effectiveFilter,
                    searchErrorMessage = null,
                )
            }
            try {
                val page = withContext(Dispatchers.IO) {
                    youTubeSource.search(trimmed, 20, effectiveFilter)
                }
                ensureActive()
                _uiState.update {
                    it.copy(
                        searchResults = page.results.map { result -> result.track },
                        isSearching = false,
                        hasSearched = true,
                        hasNextSearchPage = page.hasNextPage,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchErrorMessage = "YouTube Music search failed. Check your connection and try again.",
                    )
                }
            }
        }
    }

    fun loadMoreSearchResults() {
        val state = _uiState.value
        if (!state.hasNextSearchPage || state.isSearching || state.isLoadingMore) return
        moreJob?.cancel()
        moreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, searchErrorMessage = null) }
            try {
                val page = withContext(Dispatchers.IO) { youTubeSource.searchNextPage() }
                ensureActive()
                _uiState.update { current ->
                    val merged = (current.searchResults + page.results.map { result -> result.track })
                        .distinctBy { track -> track.id }
                    current.copy(
                        searchResults = merged,
                        isLoadingMore = false,
                        hasNextSearchPage = page.hasNextPage,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        searchErrorMessage = "Could not load more results. Please try again.",
                    )
                }
            }
        }
    }

    fun playTrack(track: Track, queue: List<Track>? = null) {
        if (track.id.startsWith("yt:")) {
            playYouTubeTrack(track)
            return
        }
        val tracks = queue?.takeIf { candidate ->
            candidate.any { queued -> queued.id == track.id }
        } ?: _uiState.value.tracks
        if (tracks.isEmpty()) {
            pendingTrack = track
            scan()
            return
        }
        val index = tracks.indexOfFirst { it.id == track.id }
        val controller = mediaController
        if (index < 0) {
            if (pendingTrack?.id == track.id) pendingTrack = null
            _uiState.update {
                it.copy(errorMessage = "That file is no longer in your library.")
            }
            return
        }
        if (controller == null) {
            pendingTrack = track
            _uiState.update { it.copy(errorMessage = null) }
            return
        }
        pendingTrack = null
        playJob?.cancel()
        playJob = null
        _uiState.update { it.copy(errorMessage = null) }
        controller.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
        controller.prepare()
        controller.play()
    }

    private fun playYouTubeTrack(track: Track) {
        val controller = mediaController
        if (controller == null) {
            Log.w("SonoraPlayback", "Controller not ready, queueing ${track.id}")
            pendingTrack = track
            _uiState.update { it.copy(searchErrorMessage = null) }
            return
        }
        pendingTrack = null
        playJob?.cancel()
        playJob = null
        val queue = queueFor(track)
        val index = queue.indexOfFirst { queued -> queued.id == track.id }.coerceAtLeast(0)
        Log.i("SonoraPlayback", "Play yt ${track.id} queue=${queue.size} index=$index")
        _uiState.update { it.copy(errorMessage = null, searchErrorMessage = null) }
        controller.setMediaItems(queue.map { queued -> queued.queueItem() }, index, 0L)
        controller.prepare()
        controller.play()
    }

    private fun queueFor(track: Track): List<Track> {
        val state = _uiState.value
        val homeSection = state.homeSections.firstOrNull { section ->
            section.tracks.any { it.id == track.id }
        }
        return when {
            state.searchResults.any { it.id == track.id } -> state.searchResults
            homeSection != null -> homeSection.tracks
            state.recents.any { it.id == track.id } -> state.recents
            else -> listOf(track)
        }
    }

    fun togglePlayback() {
        val controller = mediaController
        if (controller == null) {
            _uiState.update { it.copy(errorMessage = "Playback is starting. Please try again.") }
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        sleepJob = null
        sleepEndTrackId = null
        when {
            minutes == 0 -> {
                _uiState.update {
                    it.copy(sleepTimerMinutes = 0, sleepTimerEndsAtMs = 0L, sleepAtTrackEnd = false)
                }
            }
            minutes < 0 -> {
                sleepEndTrackId = _uiState.value.currentTrack?.id
                _uiState.update {
                    it.copy(sleepTimerMinutes = -1, sleepTimerEndsAtMs = 0L, sleepAtTrackEnd = true)
                }
            }
            else -> {
                val endsAt = System.currentTimeMillis() + minutes * 60_000L
                _uiState.update {
                    it.copy(
                        sleepTimerMinutes = minutes,
                        sleepTimerEndsAtMs = endsAt,
                        sleepAtTrackEnd = false,
                    )
                }
                sleepJob = viewModelScope.launch {
                    delay(minutes * 60_000L)
                    mediaController?.pause()
                    sleepEndTrackId = null
                    _uiState.update {
                        it.copy(sleepTimerMinutes = 0, sleepTimerEndsAtMs = 0L, sleepAtTrackEnd = false)
                    }
                }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _uiState.update { it.copy(playbackSpeed = speed) }
        mediaController?.playbackParameters = PlaybackParameters(speed, 1f)
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch { themeStore.setThemeMode(mode) }
    }

    fun setGlassMode(mode: GlassMode) {
        _uiState.update { it.copy(glassMode = mode) }
        viewModelScope.launch { themeStore.setGlassMode(mode) }
    }

    fun setStatsForNerds(enabled: Boolean) {
        _uiState.update { it.copy(showStatsForNerds = enabled) }
        viewModelScope.launch { settingsStore.setStatsForNerds(enabled) }
    }

    fun downloadedUriFor(trackId: String): String? =
        _uiState.value.downloads
            .firstOrNull { entry -> entry.track.id == trackId }
            ?.let { entry -> android.net.Uri.fromFile(downloadStore.fileFor(entry)).toString() }

    private fun Track.queueItem(): androidx.media3.common.MediaItem =
        toQueueMediaItem(downloadedUriFor(id))

    fun downloadTrack(track: Track) {
        if (!track.id.startsWith("yt:")) return
        val state = _uiState.value
        if (track.id in state.downloadingIds) return
        if (state.downloads.any { entry -> entry.track.id == track.id }) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingIds = it.downloadingIds + track.id,
                    downloadErrorMessage = null,
                )
            }
            try {
                val entry = trackDownloader.download(track)
                downloadStore.add(entry)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(downloadErrorMessage = "Download failed. Check your connection and try again.")
                }
            } finally {
                _uiState.update { it.copy(downloadingIds = it.downloadingIds - track.id) }
            }
        }
    }

    fun removeDownload(track: Track) {
        viewModelScope.launch { downloadStore.remove(track.id) }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch { favoritesStore.toggle(track) }
    }

    fun setFavorite(track: Track, liked: Boolean) {
        viewModelScope.launch { favoritesStore.set(track, liked) }
    }

    fun loadLyrics(track: Track) {
        val state = _uiState.value
        if (state.lyricsTrackId == track.id && (state.isLoadingLyrics || state.lyricsLines.isNotEmpty())) {
            return
        }
        lyricsJob?.cancel()
        _uiState.update {
            it.copy(
                lyricsTrackId = track.id,
                lyricsLines = emptyList(),
                isLoadingLyrics = true,
                lyricsInstrumental = false,
            )
        }
        lyricsJob = viewModelScope.launch {
            val result = lyricsFetcher.fetch(track.title, track.artist, track.durationMs)
            if (_uiState.value.lyricsTrackId != track.id) return@launch
            val synced = result?.syncedLyrics?.let { parseSyncedLyrics(it) }.orEmpty()
            val plain = result?.plainLyrics
            val lines = when {
                result == null -> emptyList()
                synced.isNotEmpty() -> synced.map { line -> LyricLine(line.timeMs, line.text) }
                !plain.isNullOrBlank() -> plain
                    .lines()
                    .map { line -> line.trim() }
                    .filter { line -> line.isNotEmpty() }
                    .map { line -> LyricLine(null, line) }
                else -> emptyList()
            }
            _uiState.update {
                it.copy(
                    lyricsLines = lines,
                    isLoadingLyrics = false,
                    lyricsInstrumental = result?.instrumental == true,
                )
            }
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { playlistsStore.create(name) }
    }

    fun addToPlaylist(track: Track, playlistId: String) {
        viewModelScope.launch { playlistsStore.addTrack(playlistId, track) }
    }

    fun removeFromPlaylist(track: Track, playlistId: String) {
        viewModelScope.launch { playlistsStore.removeTrack(playlistId, track.id) }
    }

    fun jumpToQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.seekTo(index, 0L)
        controller.play()
    }

    fun removeQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.removeMediaItem(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until controller.mediaItemCount) return
        if (toIndex !in 0 until controller.mediaItemCount) return
        var from = fromIndex
        while (from < toIndex) {
            controller.moveMediaItem(from, from + 1)
            from++
        }
        while (from > toIndex) {
            controller.moveMediaItem(from, from - 1)
            from--
        }
    }

    fun next() {
        mediaController?.seekToNextMediaItem()
    }

    fun previous() {
        mediaController?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val enabled = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = enabled
        _uiState.update { it.copy(isShuffleEnabled = enabled) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextMode
        _uiState.update { it.copy(repeatMode = nextMode) }
    }

    fun playNext(track: Track) {
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playTrack(track)
            return
        }
        controller.addMediaItem(controller.currentMediaItemIndex + 1, track.queueItem())
    }

    fun addToQueue(track: Track) {
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            playTrack(track)
            return
        }
        controller.addMediaItem(track.queueItem())
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _uiState.update { it.copy(volume = clamped) }
    }

    override fun onCleared() {
        rescanJob?.cancel()
        getApplication<Application>().contentResolver.unregisterContentObserver(libraryObserver)
        connectAttempt++
        connecting = false
        mediaController?.removeListener(playerListener)
        mediaController?.release()
        mediaController = null
        scope.cancel()
        super.onCleared()
    }

    fun retryConnection() {
        if (mediaController != null || connecting) return
        connect()
    }

    private fun connect() {
        if (mediaController != null || connecting) return
        connecting = true
        val attempt = ++connectAttempt
        _uiState.update { it.copy(isConnecting = true, connectionError = null) }
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(controllerCallback)
            .buildAsync()
        future.addListener({
            val controller = try {
                future.get()
            } catch (_: Exception) {
                null
            }
            connecting = false
            val isCurrent = scope.isActive && attempt == connectAttempt
            if (controller == null) {
                if (isCurrent) {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            connectionError = "Playback service is unavailable.",
                        )
                    }
                }
                return@addListener
            }
            if (!isCurrent) {
                controller.release()
                return@addListener
            }
            mediaController = controller
            controller.addListener(playerListener)
            _uiState.update { it.copy(isConnecting = false, connectionError = null) }
            refresh()
            pendingTrack?.let { pending ->
                pendingTrack = null
                playTrack(pending)
            }
        }, context.mainExecutor)
    }

    private fun refreshPosition() {
        val controller = mediaController ?: return
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        val duration = controller.duration
            .takeIf { it != C.TIME_UNSET }
            ?.coerceAtLeast(0L)
            ?: return
        if (duration != _uiState.value.durationMs) {
            _uiState.update { it.copy(durationMs = duration) }
        }
    }

    private fun refresh() {
        val controller = mediaController ?: return
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        val track = controller.currentMediaItem?.toTrack(controller.duration)
        val trackId = track?.id
        val audioInfo = trackId
            ?.takeIf { candidate -> candidate.startsWith("yt:") }
            ?.removePrefix("yt:")
            ?.let { videoId -> ResolvingDataSource.streamUrlCache.getLabel(videoId) }
        val queueTracks = (0 until controller.mediaItemCount).map { index ->
            controller.getMediaItemAt(index).toTrack(
                if (index == controller.currentMediaItemIndex) controller.duration else 0L,
            )
        }
        val sleepFired = _uiState.value.sleepAtTrackEnd &&
            sleepEndTrackId != null &&
            trackId != null &&
            trackId != sleepEndTrackId
        if (sleepFired) {
            controller.pause()
            sleepEndTrackId = null
        }
        _uiState.update {
            it.copy(
                sleepTimerMinutes = if (sleepFired) 0 else it.sleepTimerMinutes,
                sleepAtTrackEnd = if (sleepFired) false else it.sleepAtTrackEnd,
                currentTrack = track,
                queueTracks = queueTracks,
                queueIndex = controller.currentMediaItemIndex,
                audioInfo = audioInfo,
                errorMessage = if (trackId != artworkTrackId) null else it.errorMessage,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                isShuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                durationMs = controller.duration
                    .takeIf { it != C.TIME_UNSET }
                    ?.coerceAtLeast(0L)
                    ?: 0L,
                volume = controller.volume,
            )
        }

        if (trackId != artworkTrackId) {
            artworkTrackId = trackId
            viewModelScope.launch {
                val artwork = if (track == null || track.id.startsWith("yt:")) {
                    null
                } else {
                    artworkResolver.resolve(track)
                }
                if (artworkTrackId == trackId) {
                    _uiState.update { it.copy(artwork = artwork) }
                }
            }
        }
    }
}