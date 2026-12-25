package app.sonora.music

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.sonora.music.backdrop.backdrops.layerBackdrop
import app.sonora.music.backdrop.backdrops.rememberLayerBackdrop
import app.sonora.music.playback.GlassMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibrary
import app.sonora.model.Track
import app.sonora.music.account.AccountLoginScreen
import app.sonora.music.account.AccountViewModel
import app.sonora.music.account.toHomeSection
import app.sonora.music.account.toTrack
import app.sonora.music.media.AudioPermissions
import app.sonora.music.playback.PlaybackUiState
import app.sonora.music.playback.PlaybackViewModel
import coil.compose.AsyncImage


private const val TAB_HOME = 0

private const val TAB_NEW = 1

private const val TAB_RADIO = 2

private const val TAB_LIBRARY = 3

private const val TAB_SEARCH = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraApp(
    viewModel: PlaybackViewModel = viewModel(),
    accountViewModel: AccountViewModel = viewModel(),
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var showAccountSheet by rememberSaveable { mutableStateOf(false) }
    var showAccountLogin by rememberSaveable { mutableStateOf(false) }
    var remotePlaylistOpenSignal by rememberSaveable { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.scan()
    }

    LaunchedEffect(Unit) {
        viewModel.loadHomeTracks()
        val permissions = (
            AudioPermissions.requiredAudioPermissions() +
                AudioPermissions.requiredNotificationPermissions()
            ).distinct()
        if (AudioPermissions.hasAudioPermission(context)) {
            viewModel.scan()
            val notificationPermission = AudioPermissions.requiredNotificationPermissions()
                .firstOrNull()
            if (notificationPermission != null &&
                context.checkSelfPermission(notificationPermission) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(arrayOf(notificationPermission))
            }
        } else {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    LaunchedEffect(accountState.session) {
        if (accountState.session != null) {
            accountViewModel.loadHome()
            accountViewModel.loadLikedSongs()
        }
    }

    BackHandler(enabled = showFullPlayer) { showFullPlayer = false }

    // Status bar icons follow what is behind them: the expanded player is always
    // artwork-dark (white icons), the tabs follow the app theme.
    val view = androidx.compose.ui.platform.LocalView.current
    val darkTheme = app.sonora.designsystem.LocalSonoraDarkTheme.current
    androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        val lightBars = !darkTheme && !showFullPlayer
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
    }

    val currentTrack = uiState.currentTrack
    val homeListState = rememberLazyListState()
    val newListState = rememberLazyListState()
    val radioListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    val signedIn = accountState.session != null
    val remoteLikedIds = remember(accountState.likedSongs.items, signedIn) {
        if (signedIn) {
            accountState.likedSongs.items.mapNotNull { item -> item.toTrack()?.id }.toSet()
        } else {
            emptySet()
        }
    }
    val accountHomeSections = remember(accountState.home.sections) {
        accountState.home.sections.mapNotNull { section -> section.toHomeSection() }
    }
    val homeUiState = if (signedIn) {
        uiState.copy(
            homeSections = accountHomeSections,
            isLoadingHome = accountState.home.isLoading,
            isLoadingMoreHome = accountState.home.isLoadingMore,
            hasMoreHome = accountState.home.continuation != null,
            homeErrorFromLoadMore = accountState.home.errorFromLoadMore,
            homeErrorMessage = accountState.home.errorMessage,
        )
    } else {
        uiState
    }
    val glassBackdrop = rememberLayerBackdrop()
    val useGlass = uiState.glassMode != GlassMode.OFF

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        val tabContentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() +
                if (currentTrack != null) 160.dp else 88.dp,
        )
        CompositionLocalProvider(
            LocalGlassMode provides uiState.glassMode,
            LocalAppBackdrop provides if (useGlass) glassBackdrop else app.sonora.music.backdrop.backdrops.emptyBackdrop(),
        ) {
        Box(
            modifier = if (useGlass) {
                Modifier.fillMaxSize().layerBackdrop(glassBackdrop)
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            if (!showFullPlayer) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 120))
                },
                label = "tab",
            ) { tab ->
            if (tab == TAB_HOME) {
                HomeTab(
                    uiState = homeUiState,
                    onRetryHome = if (signedIn) accountViewModel::refreshHome else viewModel::refreshHomeFeed,
                    onLoadMoreHome = accountViewModel::loadMoreHome,
                    onPlayTrack = { track -> viewModel.playTrack(track) },
                    onProfileClick = { showAccountSheet = true },
                    listState = homeListState,
                    contentPadding = tabContentPadding,
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    playlists = uiState.playlists,
                    onAddToPlaylist = viewModel::addToPlaylist,
                    onOpenCollection = { item ->
                        if (item.kind == RemoteItemKind.PLAYLIST) {
                            accountViewModel.openRemotePlaylist(
                                RemoteLibrary.playlistBrowseId(item),
                                item.title,
                            )
                            remotePlaylistOpenSignal++
                            selectedTab = TAB_LIBRARY
                        }
                    },
                )
            } else if (tab == TAB_NEW) {
                NewTab(
                    uiState = uiState,
                    onRetryHome = viewModel::refreshHomeFeed,
                    onPlayTrack = { track -> viewModel.playTrack(track) },
                    listState = newListState,
                    contentPadding = tabContentPadding,
                )
            } else if (tab == TAB_RADIO) {
                RadioTab(
                    uiState = uiState,
                    onRetryHome = viewModel::refreshHomeFeed,
                    onPlayTrack = { track, queue -> viewModel.playTrack(track, queue) },
                    listState = radioListState,
                    contentPadding = tabContentPadding,
                )
            } else if (tab == TAB_SEARCH) {
                SearchTab(
                    uiState = uiState,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSearch = { viewModel.searchYouTube(searchQuery) },
                    onClearSearch = {
                        searchQuery = ""
                        viewModel.searchYouTube("")
                    },
                    onFilterSelected = { filter ->
                        viewModel.searchYouTube(searchQuery, filter)
                    },
                    onLoadMore = viewModel::loadMoreSearchResults,
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    onPlayTrack = { track -> viewModel.playTrack(track) },
                    playlists = uiState.playlists,
                    onAddToPlaylist = viewModel::addToPlaylist,
                    downloadedIds = uiState.downloads.map { entry -> entry.track.id }.toSet(),
                    downloadingIds = uiState.downloadingIds,
                    onDownloadTrack = viewModel::downloadTrack,
                    onRemoveDownload = viewModel::removeDownload,
                    listState = searchListState,
                    contentPadding = tabContentPadding,
                )
            } else {
                LibraryTab(
                    uiState = uiState,
                    onRetry = {
                        if (AudioPermissions.hasAudioPermission(context)) {
                            viewModel.scan()
                        } else {
                            val permissions = (
                                AudioPermissions.requiredAudioPermissions() +
                                    AudioPermissions.requiredNotificationPermissions()
                                ).distinct()
                            permissionLauncher.launch(permissions.toTypedArray())
                        }
                    },
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    onPlayTrack = { track, queue -> viewModel.playTrack(track, queue) },
                    playlists = uiState.playlists,
                    onAddToPlaylist = viewModel::addToPlaylist,
                    downloadedIds = uiState.downloads.map { entry -> entry.track.id }.toSet(),
                    downloadingIds = uiState.downloadingIds,
                    onDownloadTrack = viewModel::downloadTrack,
                    onRemoveDownload = viewModel::removeDownload,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onRemoveFromPlaylist = viewModel::removeFromPlaylist,
                    onOpenAccount = { showAccountSheet = true },
                    accountState = accountState,
                    onLoadRemotePlaylists = accountViewModel::loadPlaylists,
                    onLoadMoreRemotePlaylists = accountViewModel::loadMorePlaylists,
                    onLoadRemoteLikedSongs = accountViewModel::loadLikedSongs,
                    onLoadMoreRemoteLikedSongs = accountViewModel::loadMoreLikedSongs,
                    onLoadRemoteArtists = accountViewModel::loadArtists,
                    onLoadMoreRemoteArtists = accountViewModel::loadMoreArtists,
                    onLoadRemoteAlbums = accountViewModel::loadAlbums,
                    onLoadMoreRemoteAlbums = accountViewModel::loadMoreAlbums,
                    onOpenRemotePlaylist = accountViewModel::openRemotePlaylist,
                    onRefreshRemotePlaylist = accountViewModel::refreshRemotePlaylist,
                    onLoadMoreRemotePlaylist = accountViewModel::loadMoreRemotePlaylist,
                    openRemotePlaylistSignal = remotePlaylistOpenSignal,
                    listState = libraryListState,
                    contentPadding = tabContentPadding,
                )
            }
            }

            }
            AnimatedVisibility(
                visible = !showFullPlayer,
                enter = fadeIn(animationSpec = tween(durationMillis = 180)) +
                    slideInVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                        initialOffsetY = { it / 2 },
                    ),
                exit = fadeOut(animationSpec = tween(durationMillis = 120)) +
                    slideOutVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                        targetOffsetY = { it / 2 },
                    ),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                BottomBar(
                    track = currentTrack,
                    artwork = uiState.artwork,
                    isPlaying = uiState.isPlaying,
                    selectedTab = selectedTab,
                    onOpen = { showFullPlayer = true },
                    onToggle = viewModel::togglePlayback,
                    onNext = viewModel::next,
                    onSelect = { selectedTab = it },
                )
            }

            AnimatedVisibility(
                visible = showFullPlayer && currentTrack != null,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    initialOffsetY = { it },
                ) + fadeIn(animationSpec = tween(durationMillis = 160)),
                exit = slideOutVertically(
                    animationSpec = spring(
                        dampingRatio = 0.9f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    targetOffsetY = { it },
                ) + fadeOut(animationSpec = tween(durationMillis = 140)),
            ) {
                currentTrack?.let { track ->
                    FullPlayerScreen(
                        track = track,
                        artwork = uiState.artwork,
                        isPlaying = uiState.isPlaying,
                        isBuffering = uiState.isBuffering,
                        errorMessage = uiState.errorMessage,
                        audioInfo = uiState.audioInfo,
                        isFavorite =
                            uiState.favorites.any { favorite -> favorite.id == track.id } ||
                                track.id in remoteLikedIds,
                        onToggleFavorite = {
                            val nowLiked =
                                uiState.favorites.none { favorite -> favorite.id == track.id } &&
                                    track.id !in remoteLikedIds
                            viewModel.setFavorite(track, nowLiked)
                            accountViewModel.setTrackLiked(track, nowLiked)
                        },
                        isShuffleEnabled = uiState.isShuffleEnabled,
                        repeatMode = uiState.repeatMode,
                        positionFlow = viewModel.positionMs,
                        durationMs = uiState.durationMs,
                        volume = uiState.volume,
                        onClose = { showFullPlayer = false },
                        onToggle = viewModel::togglePlayback,
                        onNext = viewModel::next,
                        onPrevious = viewModel::previous,
                        onSeek = viewModel::seekTo,
                        onVolumeChange = viewModel::setVolume,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onPlayNext = viewModel::playNext,
                        onAddToQueue = viewModel::addToQueue,
                        playlists = uiState.playlists,
                        onAddToPlaylist = viewModel::addToPlaylist,
                        downloadedIds = uiState.downloads.map { entry -> entry.track.id }.toSet(),
                        downloadingIds = uiState.downloadingIds,
                        onDownloadTrack = viewModel::downloadTrack,
                        onRemoveDownload = viewModel::removeDownload,
                        queueTracks = uiState.queueTracks,
                        queueIndex = uiState.queueIndex,
                        onJumpToQueueItem = viewModel::jumpToQueueItem,
                        onRemoveQueueItem = viewModel::removeQueueItem,
                        onMoveQueueItem = viewModel::moveQueueItem,
                        lyricsLines = uiState.lyricsLines,
                        isLoadingLyrics = uiState.isLoadingLyrics,
                        lyricsInstrumental = uiState.lyricsInstrumental,
                        onLoadLyrics = viewModel::loadLyrics,
                        sleepTimerMinutes = uiState.sleepTimerMinutes,
                        sleepTimerEndsAtMs = uiState.sleepTimerEndsAtMs,
                        sleepAtTrackEnd = uiState.sleepAtTrackEnd,
                        playbackSpeed = uiState.playbackSpeed,
                        showStatsForNerds = uiState.showStatsForNerds,
                        onSetSleepTimer = viewModel::setSleepTimerMinutes,
                        onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
            }

            if (showAccountSheet) {
                AccountSheet(
                    themeMode = uiState.themeMode,
                    onThemeModeChange = viewModel::setThemeMode,
                    glassMode = uiState.glassMode,
                    onGlassModeChange = viewModel::setGlassMode,
                    showStatsForNerds = uiState.showStatsForNerds,
                    onShowStatsForNerdsChange = viewModel::setStatsForNerds,
                    accountState = accountState,
                    onAddAccount = {
                        showAccountLogin = true
                        showAccountSheet = false
                    },
                    onReconnectAccount = {
                        showAccountLogin = true
                        showAccountSheet = false
                    },
                    onSignOut = accountViewModel::signOut,
                    onDismiss = { showAccountSheet = false },
                )
            }

            if (showAccountLogin) {
                AccountLoginScreen(
                    state = accountState,
                    onClose = {
                        if (accountState.isConnecting) accountViewModel.cancelPendingConnect()
                        showAccountLogin = false
                    },
                    onClearError = accountViewModel::clearConnectError,
                    onTokenLogin = accountViewModel::connectFromToken,
                    onCookieLogin = accountViewModel::connectFromCookie,
                )
            }

            uiState.connectionError?.let { message ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(
                            onClick = viewModel::retryConnection,
                            enabled = !uiState.isConnecting,
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BottomBar(
    track: Track?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    selectedTab: Int,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val navbar = navbarColors()
    val glassMode = LocalGlassMode.current
    val barShape = RoundedCornerShape(percent = 50)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = track != null,
            enter = fadeIn(animationSpec = tween(durationMillis = 200)) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it / 2 },
                ),
            exit = fadeOut(animationSpec = tween(durationMillis = 120)) +
                slideOutVertically(animationSpec = tween(durationMillis = 120), targetOffsetY = { it / 2 }),
        ) {
            track?.let { playing ->
                val miniModifier = if (glassMode == GlassMode.OFF) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth().sonoraGlass(barShape, miniPlayerSurfaceColor())
                }
                if (glassMode == GlassMode.OFF) {
                    Surface(
                        shape = barShape,
                        color = miniPlayerSurfaceColor(),
                        border = BorderStroke(0.5.dp, miniPlayerBorderColor()),
                        shadowElevation = if (navbar.isDark) 8.dp else 3.dp,
                        modifier = miniModifier,
                    ) {
                        MiniPlayerRow(
                            track = playing,
                            artwork = artwork,
                            isPlaying = isPlaying,
                            onOpen = onOpen,
                            onToggle = onToggle,
                            onNext = onNext,
                        )
                    }
                } else {
                    Box(modifier = miniModifier) {
                        MiniPlayerRow(
                            track = playing,
                            artwork = artwork,
                            isPlaying = isPlaying,
                            onOpen = onOpen,
                            onToggle = onToggle,
                            onNext = onNext,
                        )
                    }
                }
            }
        }
        val navModifier = if (glassMode == GlassMode.OFF) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.fillMaxWidth().sonoraGlass(barShape, navbar.bar.copy(alpha = 0.92f))
        }
        if (glassMode == GlassMode.OFF) {
            Surface(
                shape = barShape,
                color = navbar.bar.copy(alpha = 0.92f),
                border = BorderStroke(0.5.dp, navbar.border),
                shadowElevation = 8.dp,
                modifier = navModifier,
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(5.dp)) {
                    TabBarItem(selected = selectedTab == TAB_HOME, label = "Home", onClick = { onSelect(TAB_HOME) }, modifier = Modifier.weight(1f)) { color, _ -> FilledHomeGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_NEW, label = if (navbar.isDark) "Explore" else "New", onClick = { onSelect(TAB_NEW) }, modifier = Modifier.weight(1f)) { color, _ -> GridGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_RADIO, label = "Radio", onClick = { onSelect(TAB_RADIO) }, modifier = Modifier.weight(1f)) { color, _ -> RadioGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_LIBRARY, label = "Library", onClick = { onSelect(TAB_LIBRARY) }, modifier = Modifier.weight(1f)) { color, cutout -> LibraryBagGlyph(color, cutout, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_SEARCH, label = "Search", onClick = { onSelect(TAB_SEARCH) }, modifier = Modifier.weight(1f)) { color, _ -> SearchGlyph(color, Modifier.size(26.dp)) }
                }
            }
        } else {
            Box(modifier = navModifier) {
                Row(modifier = Modifier.fillMaxWidth().padding(5.dp)) {
                    TabBarItem(selected = selectedTab == TAB_HOME, label = "Home", onClick = { onSelect(TAB_HOME) }, modifier = Modifier.weight(1f)) { color, _ -> FilledHomeGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_NEW, label = if (navbar.isDark) "Explore" else "New", onClick = { onSelect(TAB_NEW) }, modifier = Modifier.weight(1f)) { color, _ -> GridGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_RADIO, label = "Radio", onClick = { onSelect(TAB_RADIO) }, modifier = Modifier.weight(1f)) { color, _ -> RadioGlyph(color, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_LIBRARY, label = "Library", onClick = { onSelect(TAB_LIBRARY) }, modifier = Modifier.weight(1f)) { color, cutout -> LibraryBagGlyph(color, cutout, Modifier.size(26.dp)) }
                    TabBarItem(selected = selectedTab == TAB_SEARCH, label = "Search", onClick = { onSelect(TAB_SEARCH) }, modifier = Modifier.weight(1f)) { color, _ -> SearchGlyph(color, Modifier.size(26.dp)) }
                }
            }
        }
    }
}

private data class NavbarColors(
    val bar: Color,
    val border: Color,
    val selectedPill: Color,
    val selectedPillBrush: Brush,
    val selectedForeground: Color,
    val unselectedForeground: Color,
    val isDark: Boolean,
)

/**
 * Floating glass tab bar colors per theme.
 * Dark (default): black glass bar, light gradient selected pill, white selected
 * content, gray unselected. Light: the earlier navy-glass design with red selected content.
 */
@Composable
private fun navbarColors(): NavbarColors =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) {
        NavbarColors(
            bar = Color(0xFF0B0B0D),
            border = Color.White.copy(alpha = 0.18f),
            selectedPill = Color(0xFF636368),
            selectedPillBrush = Brush.horizontalGradient(
                listOf(Color(0xFF9E9EA4), Color(0xFF5C5C62), Color(0xFF333338)),
            ),
            selectedForeground = Color.White,
            unselectedForeground = Color(0xFFA6A6AB),
            isDark = true,
        )
    } else {
        NavbarColors(
            bar = MaterialTheme.colorScheme.surface,
            border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            selectedPill = Color(0xFF15245C),
            selectedPillBrush = Brush.horizontalGradient(
                listOf(Color(0xFF15245C), Color(0xFF15245C)),
            ),
            selectedForeground = Color(0xFFFA2D48),
            unselectedForeground = MaterialTheme.colorScheme.onSurface,
            isDark = false,
        )
    }

@Composable
private fun TabBarItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color, Color) -> Unit,
) {
    val navbar = navbarColors()
    val color = if (selected) navbar.selectedForeground else navbar.unselectedForeground
    val cutout = if (selected) navbar.selectedPill else navbar.bar
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        label = "tabScale",
    )
    Column(
        modifier = modifier
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .then(if (selected) Modifier.background(navbar.selectedPillBrush, CircleShape) else Modifier)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(color, cutout)
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun MiniPlayerRow(
    track: Track,
    artwork: Bitmap?,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpen,
                )
                .pointerInput(onOpen) {
                    var totalDrag = 0f
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            totalDrag += dragAmount
                            change.consume()
                        },
                        onDragEnd = {
                            if (totalDrag < -80f) onOpen()
                            totalDrag = 0f
                        },
                        onDragCancel = { totalDrag = 0f },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(track.artworkUri, artwork, Modifier.size(46.dp), cornerRadiusDp = 8)
            Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                Text(
                    text = track.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = miniPlayerTitleColor(),
                )
                Text(
                    text = track.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = miniPlayerArtistColor(),
                )
            }
        }
        IconButton(onClick = onToggle) {
            if (isPlaying) {
                PauseGlyph(
                    color = miniPlayerIconColor(),
                    modifier = Modifier
                        .size(28.dp)
                        .semantics { contentDescription = "Pause" },
                )
            } else {
                PlayGlyph(
                    color = miniPlayerIconColor(),
                    modifier = Modifier
                        .size(28.dp)
                        .semantics { contentDescription = "Play" },
                )
            }
        }
        IconButton(onClick = onNext) {
            NextGlyph(
                color = miniPlayerIconColor(),
                modifier = Modifier
                    .size(26.dp)
                    .semantics { contentDescription = "Next track" },
            )
        }
    }
}

@Composable
private fun miniPlayerSurfaceColor(): Color =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) {
        Color(0xFF0B0B0D).copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }

@Composable
private fun miniPlayerBorderColor(): Color =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color(0xFFE3E3E6)
    }

@Composable
private fun miniPlayerTitleColor(): Color =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) Color.White else MaterialTheme.colorScheme.onSurface

@Composable
private fun miniPlayerArtistColor(): Color =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) {
        Color.White.copy(alpha = 0.62f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

@Composable
private fun miniPlayerIconColor(): Color =
    if (app.sonora.designsystem.LocalSonoraDarkTheme.current) Color.White else MaterialTheme.colorScheme.onSurface
