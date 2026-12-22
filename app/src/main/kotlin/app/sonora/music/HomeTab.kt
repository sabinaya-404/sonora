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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import app.sonora.music.playback.HomeSectionLayout
import app.sonora.music.media.AudioPermissions
import app.sonora.music.playback.PlaybackUiState
import app.sonora.music.playback.PlaybackViewModel
import coil.compose.AsyncImage


private val MOODS = listOf(
    "Sleep" to "sleep music",
    "Relax" to "relaxing music",
    "Sad" to "sad songs",
    "Romance" to "romantic songs",
    "Energize" to "workout music",
    "Focus" to "focus music",
    "Happy" to "feel good music",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeTab(
    uiState: PlaybackUiState,
    onRetryHome: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onMoodClick: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    PullToRefreshBox(
        isRefreshing = uiState.isLoadingHome,
        onRefresh = onRetryHome,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                text = "Home",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = feedItemEnter().padding(top = 8.dp, bottom = 12.dp),
            )
        }

        item {
            LazyRow(
                modifier = feedItemEnter(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                items(MOODS, key = { mood -> mood.first }) { (label, query) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onMoodClick(query) },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        if (uiState.errorMessage != null) {
            item {
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }

        val topPicks = (uiState.homeSections.firstOrNull()?.tracks ?: emptyList())
            .take(3)
        if (topPicks.isNotEmpty()) {
            item {
                Text(
                    text = "Top Picks for You",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = feedItemEnter().padding(top = 12.dp, bottom = 8.dp),
                )
            }
            item {
                LazyRow(
                    modifier = feedItemEnter(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 8.dp),
                ) {
                    items(topPicks, key = { track -> "pick-${track.id}" }) { track ->
                        TopPickCard(
                            track = track,
                            eyebrow = "Made for You",
                            onClick = { onPlayTrack(track) },
                        )
                    }
                }
            }
        }

        val homeRecents = uiState.recents.filter { track -> track.id.startsWith("yt:") }
        if (homeRecents.isNotEmpty()) {
            item {
                Text(
                    text = "Recents",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = feedItemEnter().padding(top = 20.dp, bottom = 8.dp),
                )
            }
            items(
                homeRecents.take(6).chunked(2),
                key = { pair -> pair.first().id },
            ) { pair ->
                Box(modifier = feedItemEnter()) {
                    HomePairRow(tracks = pair, onPlayTrack = onPlayTrack)
                }
            }
        }

        when {
            uiState.isLoadingHome && uiState.homeSections.isEmpty() -> {
                item {
                    Box(modifier = feedItemEnter()) {
                        LoadingHomeCards()
                    }
                }
            }
            uiState.homeSections.isEmpty() && uiState.homeErrorMessage != null -> {
                item {
                    ErrorRow(message = uiState.homeErrorMessage, onRetry = onRetryHome)
                }
            }
            else -> {
                uiState.homeSections.forEach { section ->
                    item {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = feedItemEnter().padding(top = 20.dp, bottom = 8.dp),
                        )
                    }
                    when (section.layout) {
                        HomeSectionLayout.CARDS -> {
                            item {
                                LazyRow(
                                    modifier = feedItemEnter(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(end = 8.dp),
                                ) {
                                    items(section.tracks, key = { track -> track.id }) { track ->
                                        HomeTrackCard(track = track, onPlayTrack = onPlayTrack)
                                    }
                                }
                            }
                        }
                        HomeSectionLayout.ROWS -> {
                            items(
                                section.tracks.chunked(2),
                                key = { pair -> pair.first().id },
                            ) { pair ->
                                Box(modifier = feedItemEnter()) {
                                    HomePairRow(tracks = pair, onPlayTrack = onPlayTrack)
                                }
                            }
                        }
                    }
                }
                if (uiState.homeErrorMessage != null) {
                    item {
                        ErrorRow(message = uiState.homeErrorMessage, onRetry = onRetryHome)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun HomeTrackCard(
    track: Track,
    onPlayTrack: (Track) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onPlayTrack(track) },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TrackArtwork(
            track.artworkUri,
            null,
            Modifier
                .width(160.dp)
                .aspectRatio(1f),
            cornerRadiusDp = 12,
        )
        Text(
            text = track.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = listOfNotNull(track.artist, track.album)
                .joinToString(" • "),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun TopPickCard(
    track: Track,
    eyebrow: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(200.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        Box {
            TrackArtwork(
                track.artworkUri,
                null,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                cornerRadiusDp = 0,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ),
                    ),
            )
        }
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomePairRow(
    tracks: List<Track>,
    onPlayTrack: (Track) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tracks.forEach { track ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onPlayTrack(track) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(track.artworkUri, null, Modifier.size(52.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                ) {
                    Text(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = listOfNotNull(track.artist, track.album)
                            .joinToString(" • "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (tracks.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}
