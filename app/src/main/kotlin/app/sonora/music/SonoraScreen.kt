package app.sonora.music

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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

private const val TAB_LIBRARY = 0
private const val TAB_SEARCH = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraApp(viewModel: PlaybackViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(TAB_LIBRARY) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.scan()
    }

    LaunchedEffect(Unit) {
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
    if (showFullPlayer && currentTrack != null) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
            FullPlayerScreen(
                track = currentTrack,
                artwork = uiState.artwork,
                isPlaying = uiState.isPlaying,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                volume = uiState.volume,
                onClose = { showFullPlayer = false },
                onToggle = viewModel::togglePlayback,
                onNext = viewModel::next,
                onPrevious = viewModel::previous,
                onSeek = viewModel::seekTo,
                onVolumeChange = viewModel::setVolume,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
        return
    }

    val libraryListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val activeListState = if (selectedTab == TAB_SEARCH) searchListState else libraryListState
    val collapsed by remember(activeListState) {
        derivedStateOf {
            activeListState.firstVisibleItemIndex > 0 ||
                activeListState.firstVisibleItemScrollOffset > 40
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (selectedTab == TAB_SEARCH) {
                SearchTab(
                    uiState = uiState,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onSearch = { viewModel.searchYouTube(searchQuery) },
                    onPlayTrack = viewModel::playTrack,
                    listState = searchListState,
                    contentPadding = innerPadding,
                )
            } else {
                LibraryTab(
                    uiState = uiState,
                    onRetry = viewModel::scan,
                    onPlayTrack = viewModel::playTrack,
                    listState = libraryListState,
                    contentPadding = innerPadding,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
                        onLibrary = { selectedTab = TAB_LIBRARY },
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
    }
}

private val ChromeColor = Color(0xE81A1A1C)
private val ChromeSelectedColor = Color(0xFF2C2C2E)
private val ChromeBorderColor = Color(0x1FFFFFFF)

@Composable
private fun NavPill(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = ChromeColor,
        border = BorderStroke(1.dp, ChromeBorderColor),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavPillItem(
                selected = selectedTab == TAB_LIBRARY,
                label = "Library",
                onClick = { onSelect(TAB_LIBRARY) },
            ) { color -> NoteGlyph(color) }
            NavPillItem(
                selected = selectedTab == TAB_SEARCH,
                label = "Search",
                onClick = { onSelect(TAB_SEARCH) },
            ) { color -> SearchGlyph(color) }
        }
    }
}

@Composable
private fun NavPillItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val iconColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .width(96.dp)
            .height(44.dp)
            .clip(CircleShape)
            .background(if (selected) ChromeSelectedColor else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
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
        color = ChromeColor,
        border = BorderStroke(1.dp, ChromeBorderColor),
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
                    .clickable(onClick = onOpen),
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
    onLibrary: () -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChromeCircleButton(label = "Library", onClick = onLibrary) { color ->
            HomeGlyph(color)
        }
        Surface(
            shape = CircleShape,
            color = ChromeColor,
            border = BorderStroke(1.dp, ChromeBorderColor),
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
        color = ChromeColor,
        border = BorderStroke(1.dp, ChromeBorderColor),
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

@Composable
private fun LibraryTab(
    uiState: PlaybackUiState,
    onRetry: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        }

        if (uiState.isLoading) {
            item {
                Text(
                    text = "Scanning library…",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        uiState.errorMessage?.let { message ->
            item {
                ErrorRow(message = message, onRetry = onRetry)
            }
        }

        if (!uiState.isLoading && uiState.errorMessage == null && uiState.tracks.isEmpty()) {
            item {
                Text(
                    text = "No audio files found.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }

        items(uiState.tracks, key = { track -> track.id }) { track ->
            ListItem(
                headlineContent = {
                    Text(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        text = listOfNotNull(track.artist, track.album)
                            .joinToString(" • "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingContent = {
                    Text(text = formatDuration(track.durationMs))
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayTrack(track) },
            )
        }
    }
}

@Composable
private fun SearchTab(
    uiState: PlaybackUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        label = { Text("Songs, artists, albums") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = onSearch) {
                        Text("Search")
                    }
                }
                Text(
                    text = "YouTube Music",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (uiState.isSearching) {
                    Text(
                        text = "Searching YouTube Music…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                uiState.searchErrorMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (uiState.searchResults.isEmpty() && !uiState.isSearching) {
            item {
                Text(
                    text = "Search millions of songs on YouTube Music.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }

        items(uiState.searchResults, key = { track -> track.id }) { track ->
            ListItem(
                headlineContent = {
                    Text(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        text = listOfNotNull(track.artist, track.album)
                            .joinToString(" • "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingContent = { TrackArtwork(track.artworkUri, null, Modifier.size(48.dp)) },
                trailingContent = {
                    Text(text = formatDuration(track.durationMs))
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayTrack(track) },
            )
        }
    }
}

@Composable
private fun FullPlayerScreen(
    track: Track,
    artwork: Bitmap?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    volume: Float,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        ArtworkBackdrop(artworkUri = track.artworkUri, artwork = artwork)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.2f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            IconButton(onClick = onClose) {
                ChevronDownGlyph(
                    color = Color.White,
                    modifier = Modifier.semantics { contentDescription = "Close player" },
                )
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(20.dp))
            SeekSlider(
                trackId = track.id,
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = onSeek,
                showRemaining = true,
                trackColor = Color.White,
                labelColor = Color.White.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onPrevious) {
                    PreviousGlyph(
                        color = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .semantics { contentDescription = "Previous" },
                    )
                }
                Spacer(Modifier.size(32.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle)
                        .semantics {
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPlaying) {
                        PauseGlyph(color = Color.White, modifier = Modifier.size(36.dp))
                    } else {
                        PlayGlyph(color = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
                Spacer(Modifier.size(32.dp))
                IconButton(onClick = onNext) {
                    NextGlyph(
                        color = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .semantics { contentDescription = "Next" },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpeakerGlyph(color = Color.White.copy(alpha = 0.7f))
                VolumeBar(
                    volume = volume,
                    onVolumeChange = onVolumeChange,
                    modifier = Modifier.weight(1f),
                )
                SpeakerGlyph(color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun ArtworkBackdrop(artworkUri: String?, artwork: Bitmap?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        when {
            artworkUri != null && artworkUri.startsWith("http") -> {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            artwork != null -> {
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun VolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onVolumeChange((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onVolumeChange((offset.x / size.width).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        onVolumeChange((change.position.x / size.width).coerceIn(0f, 1f))
                        change.consume()
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.3f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(maxWidth * volume.coerceIn(0f, 1f))
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White),
        )
    }
}

@Composable
private fun SeekSlider(
    trackId: String,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    showRemaining: Boolean = false,
    trackColor: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    var dragFraction by remember(trackId) { mutableStateOf<Float?>(null) }
    val fraction = dragFraction
        ?: if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatDuration(positionMs),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
        Spacer(Modifier.size(8.dp))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .pointerInput(trackId, durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val tapFraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onSeek((tapFraction * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(trackId, durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            change.consume()
                        },
                        onDragEnd = {
                            dragFraction?.let { endFraction ->
                                if (durationMs > 0L) {
                                    onSeek((endFraction * durationMs).toLong())
                                }
                            }
                            dragFraction = null
                        },
                        onDragCancel = { dragFraction = null },
                    )
                },
        ) {
            val thumbSize = if (dragFraction != null) 16.dp else 10.dp
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor.copy(alpha = 0.2f)),
            )
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(maxWidth * fraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(trackColor),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (maxWidth * fraction - thumbSize / 2).coerceIn(0.dp, maxWidth - thumbSize))
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(trackColor),
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            text = if (showRemaining) {
                "-" + formatDuration((durationMs - positionMs).coerceAtLeast(0L))
            } else {
                formatDuration(durationMs)
            },
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
        )
    }
}

@Composable
private fun TrackArtwork(artworkUri: String?, artworkBitmap: Bitmap?, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            artworkUri != null && artworkUri.startsWith("http") -> {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            artworkBitmap != null -> {
                Image(
                    bitmap = artworkBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Text(
                    text = "♪",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ErrorRow(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onRetry) {
            Text("Retry")
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val secondsText = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        "$hours:${minutes.toString().padStart(2, '0')}:$secondsText"
    } else {
        "$minutes:$secondsText"
    }
}
