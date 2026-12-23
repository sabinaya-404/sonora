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
import androidx.compose.foundation.lazy.LazyItemScope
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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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


@Composable
internal fun TrackArtwork(
    artworkUri: String?,
    artworkBitmap: Bitmap?,
    modifier: Modifier,
    cornerRadiusDp: Int = 6,
    imageAlignment: Alignment = Alignment.Center,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadiusDp.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            artworkBitmap != null -> {
                Image(
                    bitmap = artworkBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = imageAlignment,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            artworkUri != null -> {
                var useOriginal by remember(artworkUri) { mutableStateOf(false) }
                val isHttp = artworkUri.startsWith("http")
                AsyncImage(
                    model = if (isHttp && !useOriginal) {
                        upscaleArtworkUrl(artworkUri)
                    } else {
                        artworkUri
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = imageAlignment,
                    onError = { useOriginal = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Text(
                    text = "♪",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** Fade-and-settle entrance for lazy list items, applied to each item's root modifier. */
@Composable
internal fun LazyItemScope.feedItemEnter(): Modifier = Modifier.animateItem(
    fadeInSpec = tween(durationMillis = 320),
    placementSpec = spring(
        dampingRatio = 0.9f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
    ),
    fadeOutSpec = tween(durationMillis = 160),
)

@Composable
internal fun ShimmerBox(
    modifier: Modifier,
    cornerRadius: Int = 8,
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    val dark = app.sonora.designsystem.LocalSonoraDarkTheme.current
    val base = if (dark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFE8E8ED)
    val highlight = if (dark) Color(0xFF3A3A3C) else Color(0xFFF7F7FA)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = androidx.compose.ui.geometry.Offset(shift - 300f, 0f),
                    end = androidx.compose.ui.geometry.Offset(shift, 300f),
                ),
            ),
    )
}

@Composable
internal fun LoadingTrackRows(count: Int = 6) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(modifier = Modifier.size(56.dp), cornerRadius = 8)
                Spacer(Modifier.size(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp), cornerRadius = 4)
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(12.dp), cornerRadius = 4)
                }
            }
        }
    }
}

@Composable
internal fun LoadingHomeCards(count: Int = 4) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(List(count) { it }) { _ ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(modifier = Modifier.size(width = 160.dp, height = 160.dp), cornerRadius = 12)
                ShimmerBox(modifier = Modifier.width(120.dp).height(14.dp), cornerRadius = 4)
                ShimmerBox(modifier = Modifier.width(90.dp).height(12.dp), cornerRadius = 4)
            }
        }
    }
}

internal fun upscaleArtworkUrl(url: String): String {
    if ("ytimg.com" in url) {
        return url
            .replace("/hqdefault.jpg", "/maxresdefault.jpg")
            .replace("/mqdefault.jpg", "/maxresdefault.jpg")
            .replace("/sddefault.jpg", "/maxresdefault.jpg")
            .replace("/default.jpg", "/maxresdefault.jpg")
    }
    return Regex("""=[ws]\d+(?:-h\d+)?""").replaceFirst(url, "=w1080-h1080")
}

@Composable
internal fun TrackOverflowMenu(
    track: Track,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    playlists: List<app.sonora.music.playback.Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    onRemoveFromPlaylist: ((Track) -> Unit)? = null,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDownload: (Track) -> Unit = {},
    onRemoveDownload: (Track) -> Unit = {},
    onSleepTimer: (() -> Unit)? = null,
    onToggleShuffle: (() -> Unit)? = null,
    shuffleEnabled: Boolean = false,
    onCycleRepeat: (() -> Unit)? = null,
    repeatMode: Int = 0,
) {
    var expanded by remember { mutableStateOf(false) }
    var choosingPlaylist by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Text(
                text = "•••",
                modifier = Modifier.semantics {
                    contentDescription = "More actions for ${track.title}"
                },
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                choosingPlaylist = false
            },
        ) {
            if (choosingPlaylist) {
                if (playlists.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No playlists yet") },
                        onClick = {},
                        enabled = false,
                    )
                } else {
                    playlists.forEach { playlist ->
                        DropdownMenuItem(
                            text = { Text(playlist.name) },
                            onClick = {
                                expanded = false
                                choosingPlaylist = false
                                onAddToPlaylist(track, playlist.id)
                            },
                        )
                    }
                }
            } else {
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    onClick = {
                        expanded = false
                        onPlayNext(track)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    onClick = {
                        expanded = false
                        onAddToQueue(track)
                    },
                )
                if (onToggleShuffle != null) {
                    DropdownMenuItem(
                        text = { Text(if (shuffleEnabled) "Shuffle off" else "Shuffle on") },
                        onClick = {
                            expanded = false
                            onToggleShuffle()
                        },
                    )
                }
                if (onCycleRepeat != null) {
                    val repeatLabel = when (repeatMode) {
                        1 -> "Repeat one"
                        2 -> "Repeat all"
                        else -> "Repeat off"
                    }
                    DropdownMenuItem(
                        text = { Text(repeatLabel) },
                        onClick = {
                            expanded = false
                            onCycleRepeat()
                        },
                    )
                }
                if (onSleepTimer != null) {
                    DropdownMenuItem(
                        text = { Text("Sleep timer") },
                        onClick = {
                            expanded = false
                            onSleepTimer()
                        },
                    )
                }
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Remove from Playlist") },
                        onClick = {
                            expanded = false
                            onRemoveFromPlaylist(track)
                        },
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        onClick = { choosingPlaylist = true },
                    )
                }
                if (track.id.startsWith("yt:")) {
                    when {
                        track.id in downloadingIds -> {
                            DropdownMenuItem(
                                text = { Text("Downloading…") },
                                onClick = {},
                                enabled = false,
                            )
                        }
                        track.id in downloadedIds -> {
                            DropdownMenuItem(
                                text = { Text("Remove Download") },
                                onClick = {
                                    expanded = false
                                    onRemoveDownload(track)
                                },
                            )
                        }
                        else -> {
                            DropdownMenuItem(
                                text = { Text("Download") },
                                onClick = {
                                    expanded = false
                                    onDownload(track)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ErrorRow(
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

internal fun formatDuration(durationMs: Long): String {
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
