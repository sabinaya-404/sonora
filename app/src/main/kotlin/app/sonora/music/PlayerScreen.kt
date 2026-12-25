package app.sonora.music

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sonora.model.Track
import app.sonora.music.media.AudioPermissions
import app.sonora.music.playback.LyricLine
import app.sonora.music.playback.activeLyricIndex
import app.sonora.music.playback.PlaybackUiState
import app.sonora.music.playback.PlaybackViewModel
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.compose.AsyncImage
import app.sonora.music.icons.BitChordIcons
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


private data class ArtworkState(
    val id: String,
    val uri: String?,
    val bitmap: Bitmap?,
)

internal fun averageTintColor(
    pixels: IntArray,
    fallback: Color = Color(0xFF1C1C1E),
): Color {
    if (pixels.isEmpty()) return fallback
    var red = 0L
    var green = 0L
    var blue = 0L
    for (pixel in pixels) {
        red += (pixel shr 16) and 0xFF
        green += (pixel shr 8) and 0xFF
        blue += pixel and 0xFF
    }
    val count = pixels.size.toFloat()
    val scale = 0.35f / 255f
    return Color(
        red = (red / count) * scale,
        green = (green / count) * scale,
        blue = (blue / count) * scale,
        alpha = 1f,
    )
}

@Composable
internal fun FullPlayerScreen(
    track: Track,
    artwork: Bitmap?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    errorMessage: String? = null,
    audioInfo: String? = null,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationMs: Long,
    volume: Float,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    playlists: List<app.sonora.music.playback.Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDownloadTrack: (Track) -> Unit = {},
    onRemoveDownload: (Track) -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    queueTracks: List<Track> = emptyList(),
    queueIndex: Int = -1,
    onJumpToQueueItem: (Int) -> Unit = {},
    onRemoveQueueItem: (Int) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    lyricsLines: List<LyricLine> = emptyList(),
    isLoadingLyrics: Boolean = false,
    lyricsInstrumental: Boolean = false,
    onLoadLyrics: (Track) -> Unit = {},
    sleepTimerMinutes: Int = 0,
    sleepTimerEndsAtMs: Long = 0L,
    sleepAtTrackEnd: Boolean = false,
    playbackSpeed: Float = 1f,
    onSetSleepTimer: (Int) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {},
    showStatsForNerds: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mesh = rememberArtworkMesh(track.artworkUri, artwork)
    var tint by remember(track.id) { mutableStateOf(Color(0xFF1C1C1E)) }
    val accent = remember(tint) {
        // tint is the average color darkened for backgrounds; normalize it back
        // up so artwork-derived accents stay visible on dark artwork too.
        val brightest = maxOf(tint.red, tint.green, tint.blue)
        val factor = if (brightest > 0.01f) (0.9f / brightest).coerceAtMost(6f) else 1f
        Color(
            red = (tint.red * factor).coerceAtMost(1f),
            green = (tint.green * factor).coerceAtMost(1f),
            blue = (tint.blue * factor).coerceAtMost(1f),
            alpha = 1f,
        )
    }
    LaunchedEffect(track.id, artwork) {
        tint = Color(0xFF1C1C1E)
        val bitmap = try {
            artwork ?: track.artworkUri
                ?.takeIf { it.startsWith("http") }
                ?.let { url ->
                    withContext(Dispatchers.IO) {
                        val request = ImageRequest.Builder(context)
                            .data(upscaleArtworkUrl(url))
                            .size(64)
                            .allowHardware(false)
                            .build()
                        Coil.imageLoader(context).execute(request).drawable?.toBitmap()
                    }
                }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        if (bitmap != null) {
            try {
                val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    bitmap
                }
                val small = Bitmap.createScaledBitmap(software, 32, 32, true)
                val pixels = IntArray(32 * 32)
                small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
                tint = averageTintColor(pixels)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Keep the fallback tint when sampling fails.
            }
        }
    }

    var dragOffset by remember { mutableFloatStateOf(0f) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    LaunchedEffect(track.id) {
        onLoadLyrics(track)
    }
    LaunchedEffect(showLyrics, track.id) {
        if (showLyrics) onLoadLyrics(track)
    }
    val sharpArtworkAlpha by animateFloatAsState(
        targetValue = if (showLyrics) 0f else 1f,
        animationSpec = tween(durationMillis = 300),
        label = "sharpArtwork",
    )
    BoxWithConstraints(
        modifier = modifier
            .offset { IntOffset(0, dragOffset.roundToInt()) },
    ) {
        val artworkSeam = maxWidth
        val artworkSpacer = (maxHeight - 380.dp).coerceIn(0.dp, 340.dp)
        val lyricsAreaHeight = if (showLyrics) artworkSpacer.coerceAtLeast(240.dp) else artworkSpacer
        val backdropState = ArtworkState(track.id, track.artworkUri, artwork)
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = backdropState,
                contentKey = { state -> state.id },
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 240)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 160))
                },
                label = "backdrop",
            ) { state ->
                // Seamless wash: a mesh of the artwork's own colours, anchored
                // at the artwork's bottom edge, so the colour under the sleeve
                // is the colour the sleeve ended on.
                ArtworkMeshBackdrop(
                    mesh = mesh,
                    seam = { artworkSeam },
                    modifier = Modifier.fillMaxSize(),
                    fallback = tint,
                )
                // Sharp artwork fading into the blurred underlay: the gradient
                // mask erases the bottom of this layer, revealing the identical
                // blurred image beneath, so there is no visible seam.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = sharpArtworkAlpha
                        }
                        .drawWithContent {
                            drawContent()
                            // Smootherstep rather than a straight ramp: both ends
                            // flatten, so neither where the fade starts nor where
                            // it finishes reads as a line.
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = List(FADE_CURVE_STOPS + 1) { index ->
                                        val t = index / FADE_CURVE_STOPS.toFloat()
                                        Color.Black.copy(alpha = smootherStep(t))
                                    },
                                    startY = size.height * 0.35f,
                                    endY = size.height,
                                ),
                                blendMode = BlendMode.DstOut,
                            )
                        },
                ) {
                    when {
                        state.uri != null && state.uri.startsWith("http") -> AsyncImage(
                            model = upscaleArtworkUrl(state.uri),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        state.bitmap != null -> Image(
                            bitmap = state.bitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        state.uri != null -> AsyncImage(
                            model = state.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                            ),
                        ),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                    .pointerInput(onClose) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                if (dragAmount > 0f || dragOffset > 0f) {
                                    dragOffset = (dragOffset + dragAmount).coerceAtLeast(0f)
                                    change.consume()
                                }
                            },
                            onDragEnd = {
                                if (dragOffset > 150.dp.toPx()) onClose() else dragOffset = 0f
                            },
                            onDragCancel = { dragOffset = 0f },
                        )
                    },
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = SonoraVectorIcons.ChevronDown,
                        contentDescription = "Close player",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lyricsAreaHeight),
            ) {
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 260)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 200))
                    },
                    label = "lyricsArea",
                ) { lyricsVisible ->
                    if (lyricsVisible) {
                        LyricsInline(
                            lines = lyricsLines,
                            isLoading = isLoadingLyrics,
                            instrumental = lyricsInstrumental,
                            positionFlow = positionFlow,
                            onLineClick = { line -> line.timeMs?.let(onSeek) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val artworkUri = track.artworkUri
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 24.dp, vertical = 8.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            ) {
                                when {
                                    artworkUri != null && artworkUri.startsWith("http") -> AsyncImage(
                                        model = upscaleArtworkUrl(artworkUri),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    artwork != null -> Image(
                                        bitmap = artwork.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    artworkUri != null -> AsyncImage(
                                        model = artworkUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            if (showStatsForNerds && audioInfo != null) {
                Text(
                    text = audioInfo,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 26.sp,
                        letterSpacing = (-0.3).sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) {
                            SonoraVectorIcons.StarFilled
                        } else {
                            SonoraVectorIcons.Star
                        },
                        contentDescription = if (isFavorite) {
                            "Remove from favorites"
                        } else {
                            "Add to favorites"
                        },
                        tint = Color.White.copy(alpha = if (isFavorite) 1f else 0.75f),
                        modifier = Modifier.size(25.dp),
                    )
                }
                TrackOverflowMenu(
                    track = track,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    playlists = playlists,
                    onAddToPlaylist = onAddToPlaylist,
                    downloadedIds = downloadedIds,
                    downloadingIds = downloadingIds,
                    onDownload = onDownloadTrack,
                    onRemoveDownload = onRemoveDownload,
                    onSleepTimer = { showTimer = true },
                    onToggleShuffle = onToggleShuffle,
                    shuffleEnabled = isShuffleEnabled,
                    onCycleRepeat = onCycleRepeat,
                    repeatMode = repeatMode,
                )
            }
            if (!showLyrics) {
                val positionMs by positionFlow.collectAsStateWithLifecycle()
                val activeLyric = remember(lyricsLines, positionMs) {
                    lyricsLines
                        .getOrNull(activeLyricIndex(lyricsLines, positionMs))
                        ?.text
                        ?.takeIf { it.isNotBlank() }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 14.dp, end = 12.dp)
                        .clickable { showLyrics = !showLyrics }
                        .semantics { contentDescription = "Lyrics" },
                ) {
                    Text(
                        text = activeLyric
                            ?: lyricsLines.firstOrNull { it.text.isNotBlank() }?.text
                            ?: "Lyrics",
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = SonoraVectorIcons.ChevronRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFF9F9E),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            SeekSlider(
                trackId = track.id,
                positionFlow = positionFlow,
                durationMs = durationMs,
                onSeek = onSeek,
                showRemaining = false,
                trackColor = accent,
                labelColor = Color.White.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = BitChordIcons.Shuffle,
                        contentDescription = "Shuffle",
                        tint = Color.White.copy(alpha = if (isShuffleEnabled) 1f else 0.45f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = SonoraVectorIcons.PlayerPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onToggle)
                        .semantics {
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) {
                                SonoraVectorIcons.PlayerPause
                            } else {
                                SonoraVectorIcons.PlayerPlay
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = SonoraVectorIcons.PlayerNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = BitChordIcons.Repeat,
                        contentDescription = "Repeat",
                        tint = Color.White.copy(alpha = if (repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) 1f else 0.45f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = SonoraVectorIcons.SpeakerQuiet,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
                VolumeBar(
                    volume = volume,
                    onVolumeChange = onVolumeChange,
                    modifier = Modifier.weight(1f),
                    progressColor = accent,
                )
                Icon(
                    imageVector = SonoraVectorIcons.SpeakerLoud,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        imageVector = SonoraVectorIcons.LyricsQuote,
                        contentDescription = "Lyrics",
                        tint = Color.White.copy(alpha = if (showLyrics) 0.85f else 0.55f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Audio output: This phone" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SonoraVectorIcons.AirPlay,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = SonoraVectorIcons.Queue,
                        contentDescription = "Queue",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text(
                text = "This phone",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            )
            }
        }
        if (showTimer) {
            TimerSheet(
                selectedMinutes = sleepTimerMinutes,
                endsAtMs = sleepTimerEndsAtMs,
                atTrackEnd = sleepAtTrackEnd,
                playbackSpeed = playbackSpeed,
                positionFlow = positionFlow,
                onDismiss = { showTimer = false },
                onSelectMinutes = onSetSleepTimer,
                onSelectSpeed = onSetPlaybackSpeed,
            )
        }
        if (showQueue) {
            QueueSheet(
                tracks = queueTracks,
                currentIndex = queueIndex,
                onDismiss = { showQueue = false },
                onJump = { index ->
                    onJumpToQueueItem(index)
                    showQueue = false
                },
                onRemove = onRemoveQueueItem,
                onMove = onMoveQueueItem,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerSheet(
    selectedMinutes: Int,
    endsAtMs: Long,
    atTrackEnd: Boolean,
    playbackSpeed: Float,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
) {
    val positionMs by positionFlow.collectAsStateWithLifecycle()
    val remainingMs = (endsAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
    val timerOptions = listOf(
        0 to "Off",
        -1 to "End of track",
        5 to "5 minutes",
        10 to "10 minutes",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        60 to "1 hour",
    )
    val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Sleep timer",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (atTrackEnd) {
                Text(
                    text = "Playback stops when this track ends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else if (endsAtMs > 0L) {
                Text(
                    text = "Stops in ${formatDuration(remainingMs)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            timerOptions.forEach { (minutes, label) ->
                val selected = minutes == selectedMinutes
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectMinutes(minutes)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp)
                        .semantics {
                            contentDescription = if (selected) "$label, selected" else label
                        },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Text(
                            text = "✓",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { contentDescription = "Selected" },
                        )
                    }
                }
            }
            Text(
                text = "Playback speed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                speedOptions.forEach { speed ->
                    val selected = speed == playbackSpeed
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            )
                            .clickable {
                                onSelectSpeed(speed)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .semantics {
                                contentDescription = "Playback speed ${formatSpeed(speed)}" +
                                    if (selected) ", selected" else ""
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = formatSpeed(speed),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) {
        "${speed.toInt()}×"
    } else {
        "${speed}×"
    }

@Composable
private fun LyricsInline(
    lines: List<LyricLine>,
    isLoading: Boolean,
    instrumental: Boolean,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    onLineClick: (LyricLine) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs by positionFlow.collectAsStateWithLifecycle()
    val activeIndex = activeLyricIndex(lines, positionMs)
    val listState = rememberLazyListState()
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    var autoScrollSuppressedUntil by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                autoScrollSuppressedUntil = System.currentTimeMillis() + 4_000L
            }
        }
    }
    LaunchedEffect(activeIndex, lines) {
        if (activeIndex >= 0 && System.currentTimeMillis() > autoScrollSuppressedUntil) {
            val offset = (viewportHeightPx * 0.32f).toInt()
            listState.animateScrollToItem(activeIndex, offset)
        }
    }
    Box(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.45f)),
    ) {
        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f))
                }
            }
            instrumental -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Instrumental",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
            lines.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No lyrics found.",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size -> viewportHeightPx = size.height.toFloat() }
                        .fadingVerticalEdges(height = 56.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    itemsIndexed(lines, key = { index, line -> "$index-${line.timeMs}" }) { index, line ->
                        if (line.text.isBlank()) {
                            Spacer(Modifier.height(18.dp))
                        } else {
                            val isActive = index == activeIndex
                            val isPast = activeIndex >= 0 && index < activeIndex
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = if (isActive) 24.sp else 20.sp,
                                ),
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                color = Color.White.copy(
                                    alpha = when {
                                        isActive -> 1f
                                        isPast -> 0.32f
                                        else -> 0.55f
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (isActive) Modifier else Modifier.blur(1.2.dp))
                                    .clickable(enabled = line.timeMs != null) { onLineClick(line) }
                                    .padding(vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    tracks: List<Track>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val keys = remember(tracks) {
        val seen = mutableMapOf<String, Int>()
        tracks.map { track ->
            val occurrence = seen.getOrDefault(track.id, 0)
            seen[track.id] = occurrence + 1
            "${track.id}#$occurrence"
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Text(
                text = "Queue",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Text(
                text = if (tracks.size == 1) "1 song" else "${tracks.size} songs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
            )
            if (tracks.isEmpty()) {
                Text(
                    text = "Nothing queued yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    itemsIndexed(tracks, key = { index, _ -> keys[index] }) { index, track ->
                        val isDragging = dragIndex == index
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                                .zIndex(if (isDragging) 1f else 0f)
                                .animateItem()
                                .onSizeChanged { size ->
                                    if (rowHeightPx == 0f) rowHeightPx = size.height.toFloat()
                                }
                                .pointerInput(index, tracks.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragIndex = index
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            dragOffsetY += dragAmount.y
                                            change.consume()
                                            val current = dragIndex ?: index
                                            if (rowHeightPx > 0f) {
                                                val steps = (dragOffsetY / rowHeightPx).roundToInt()
                                                if (steps != 0) {
                                                    val target = (current + steps)
                                                        .coerceIn(0, tracks.lastIndex)
                                                    if (target != current) {
                                                        onMove(current, target)
                                                        dragIndex = target
                                                        dragOffsetY -= steps * rowHeightPx
                                                    }
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            dragIndex = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            dragIndex = null
                                            dragOffsetY = 0f
                                        },
                                    )
                                }
                                .clickable { if (dragIndex == null) onJump(index) }
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArtwork(track.artworkUri, null, Modifier.size(44.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp),
                            ) {
                                Text(
                                    text = track.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (index == currentIndex) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    },
                                    color = if (index == currentIndex) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            DragHandleGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(onClick = { onRemove(index) }) {
                                Text(
                                    text = "✕",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics {
                                        contentDescription = "Remove ${track.title} from queue"
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    progressColor: Color = Color.White,
) {
    ThinSlider(
        value = volume,
        onValueChange = onVolumeChange,
        modifier = modifier,
        activeColor = Color.White.copy(alpha = 0.92f),
        inactiveColor = Color.White.copy(alpha = 0.26f),
    )
}

@Composable
private fun SeekSlider(
    trackId: String,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    showRemaining: Boolean = false,
    trackColor: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val positionMs by positionFlow.collectAsStateWithLifecycle()
    var dragFraction by remember(trackId) { mutableStateOf<Float?>(null) }
    val fraction = dragFraction
        ?: if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    Column {
        ThinSlider(
            value = fraction,
            onValueChange = { dragFraction = it },
            onValueChangeFinished = {
                dragFraction?.let { endFraction ->
                    if (durationMs > 0L) {
                        onSeek((endFraction * durationMs).toLong())
                    }
                }
                dragFraction = null
            },
            modifier = Modifier.fillMaxWidth(),
            activeColor = trackColor,
            activeBrush = Brush.horizontalGradient(
                listOf(
                    trackColor.withHsl(
                        saturation = { it.coerceAtMost(0.85f) },
                        lightness = { 0.6f },
                    ),
                    trackColor.withHsl(
                        saturation = { (it * 0.9f).coerceAtMost(0.8f) },
                        lightness = { 0.78f },
                    ),
                ),
            ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = formatDuration(dragFraction?.let { it * durationMs }?.toLong() ?: positionMs),
                fontSize = 11.sp,
                color = labelColor,
            )
            Text(
                text = if (showRemaining) {
                    "-" + formatDuration((durationMs - positionMs).coerceAtLeast(0L))
                } else {
                    formatDuration(durationMs)
                },
                fontSize = 11.sp,
                color = labelColor,
            )
        }
    }
}
