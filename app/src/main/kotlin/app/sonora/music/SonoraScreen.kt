package app.sonora.music

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sonora.model.Track
import app.sonora.music.media.AudioPermissions
import app.sonora.music.playback.PlaybackUiState
import app.sonora.music.playback.PlaybackViewModel
import coil.compose.AsyncImage


private const val TAB_HOME = 0

private const val TAB_LIBRARY = 1

private const val TAB_SEARCH = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraApp(viewModel: PlaybackViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }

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
        } else {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    BackHandler(enabled = showFullPlayer) { showFullPlayer = false }

    val currentTrack = uiState.currentTrack
    val homeListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val activeListState = when (selectedTab) {
        TAB_SEARCH -> searchListState
        TAB_LIBRARY -> libraryListState
        else -> homeListState
    }
    val collapsed by remember(activeListState) {
        derivedStateOf {
            activeListState.firstVisibleItemIndex > 0 ||
                activeListState.firstVisibleItemScrollOffset > 40
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        val tabContentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() +
                if (currentTrack != null) 150.dp else 86.dp,
        )
        Box(modifier = Modifier.fillMaxSize()) {
            if (!showFullPlayer) {
            if (selectedTab == TAB_HOME) {
                HomeTab(
                    uiState = uiState,
                    onRetryHome = viewModel::loadHomeTracks,
                    onPlayNext = viewModel::playNext,
                    onAddToQueue = viewModel::addToQueue,
                    onMoodClick = { moodQuery ->
                        searchQuery = moodQuery
                        selectedTab = TAB_SEARCH
                        viewModel.searchYouTube(moodQuery)
                    },
                    onPlayTrack = viewModel::playTrack,
                    listState = homeListState,
                    contentPadding = tabContentPadding,
                )
            } else if (selectedTab == TAB_SEARCH) {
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
                    onPlayTrack = viewModel::playTrack,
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
                    onPlayTrack = viewModel::playTrack,
                    listState = libraryListState,
                    contentPadding = tabContentPadding,
                )
            }

            }
            AnimatedVisibility(
                visible = !showFullPlayer,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (collapsed && currentTrack != null) {
                    CollapsedChrome(
                        track = currentTrack,
                        artwork = uiState.artwork,
                        isPlaying = uiState.isPlaying,
                        onOpen = { showFullPlayer = true },
                        onToggle = viewModel::togglePlayback,
                        onHome = { selectedTab = TAB_HOME },
                        onSearch = { selectedTab = TAB_SEARCH },
                    )
                } else {
                    if (currentTrack != null) {
                        MiniPlayerPill(
                            track = currentTrack,
                            artwork = uiState.artwork,
                            isPlaying = uiState.isPlaying,
                            onOpen = { showFullPlayer = true },
                            onToggle = viewModel::togglePlayback,
                        )
                    }
                    NavPill(
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
            }

            AnimatedVisibility(
                visible = showFullPlayer && currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                currentTrack?.let { track ->
                    FullPlayerScreen(
                        track = track,
                        artwork = uiState.artwork,
                        isPlaying = uiState.isPlaying,
                        isBuffering = uiState.isBuffering,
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
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun chromeSurfaceColor(): Color =
    if (isSystemInDarkTheme()) Color(0xE81A1A1C) else MaterialTheme.colorScheme.surfaceVariant

@Composable
private fun chromeSelectedColor(): Color =
    if (isSystemInDarkTheme()) Color(0xFF2C2C2E) else Color(0xFFE3E3E6)

@Composable
private fun chromeBorderColor(): Color =
    if (isSystemInDarkTheme()) Color(0x1FFFFFFF) else Color(0x14000000)

@Composable
private fun NavPill(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = chromeSurfaceColor(),
        border = BorderStroke(1.dp, chromeBorderColor()),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavPillItem(
                selected = selectedTab == TAB_HOME,
                label = "Home",
                onClick = { onSelect(TAB_HOME) },
                modifier = Modifier.weight(1f),
            ) { color -> HomeGlyph(color) }
            NavPillItem(
                selected = selectedTab == TAB_LIBRARY,
                label = "Library",
                onClick = { onSelect(TAB_LIBRARY) },
                modifier = Modifier.weight(1f),
            ) { color -> NoteGlyph(color) }
            NavPillItem(
                selected = selectedTab == TAB_SEARCH,
                label = "Search",
                onClick = { onSelect(TAB_SEARCH) },
                modifier = Modifier.weight(1f),
            ) { color -> SearchGlyph(color) }
        }
    }
}

@Composable
private fun NavPillItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    val iconColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(if (selected) chromeSelectedColor() else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        icon(iconColor)
    }
}

@Composable
private fun MiniPlayerPill(
    track: Track,
    artwork: Bitmap?,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = chromeSurfaceColor(),
        border = BorderStroke(1.dp, chromeBorderColor()),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable(onClick = onOpen)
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
                TrackArtwork(track.artworkUri, artwork, Modifier.size(44.dp))
                Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = track.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onToggle) {
                if (isPlaying) {
                    PauseGlyph(
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { contentDescription = "Pause" },
                    )
                } else {
                    PlayGlyph(
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { contentDescription = "Play" },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollapsedChrome(
    track: Track,
    artwork: Bitmap?,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onHome: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChromeCircleButton(label = "Home", onClick = onHome) { color ->
            HomeGlyph(color)
        }
        Surface(
            shape = CircleShape,
            color = chromeSurfaceColor(),
            border = BorderStroke(1.dp, chromeBorderColor()),
            shadowElevation = 8.dp,
            modifier = Modifier.weight(1f),
        ) {
            Row(
                modifier = Modifier.padding(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable(onClick = onOpen),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(track.artworkUri, artwork, Modifier.size(40.dp))
                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = track.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = track.artist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onToggle) {
                    if (isPlaying) {
                        PauseGlyph(
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { contentDescription = "Pause" },
                        )
                    } else {
                        PlayGlyph(
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { contentDescription = "Play" },
                        )
                    }
                }
            }
        }
        ChromeCircleButton(label = "Search", onClick = onSearch) { color ->
            SearchGlyph(color)
        }
    }
}

@Composable
private fun ChromeCircleButton(
    label: String,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = chromeSurfaceColor(),
        border = BorderStroke(1.dp, chromeBorderColor()),
        shadowElevation = 8.dp,
        modifier = Modifier.size(52.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            content(MaterialTheme.colorScheme.onSurface)
        }
    }
}
