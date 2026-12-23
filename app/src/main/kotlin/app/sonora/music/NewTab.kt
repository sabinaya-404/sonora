package app.sonora.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sonora.model.Track
import app.sonora.music.playback.PlaybackUiState

/** "New" tab: latest/trending releases from the real home feed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewTab(
    uiState: PlaybackUiState,
    onRetryHome: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val sections = uiState.homeSections.filter { section -> section.tracks.isNotEmpty() }
    val heroTrack = sections.firstOrNull()?.tracks?.firstOrNull()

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
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "new-header") {
                Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                    Text(
                        text = "New",
                        fontSize = 34.sp,
                        fontWeight = FontWeight(750),
                        lineHeight = 39.sp,
                        letterSpacing = (-1.15).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "NEW MUSIC DAILY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight(650),
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        text = "A whole new kind of feeling.",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.45).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = "Turn it up. Discover what's next.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
                    )
                }
            }

            if (heroTrack != null) {
                item(key = "new-hero") {
                    NewHeroCard(
                        track = heroTrack,
                        eyebrow = sections.first().title.uppercase(),
                        onClick = { onPlayTrack(heroTrack) },
                    )
                }
            }

            sections.forEach { section ->
                item(key = "new-section-${section.title}") {
                    Text(
                        text = section.title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.45).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item(key = "new-row-${section.title}") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(section.tracks, key = { track -> track.id }) { track ->
                            NewAlbumCard(track = track, onClick = { onPlayTrack(track) })
                        }
                    }
                }
            }

            if (uiState.isLoadingHome && sections.isEmpty()) {
                item(key = "new-loading") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(220.dp), cornerRadius = 12)
                        ShimmerBox(modifier = Modifier.size(width = 140.dp, height = 22.dp), cornerRadius = 5)
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(3) {
                                ShimmerBox(modifier = Modifier.size(155.dp), cornerRadius = 7)
                            }
                        }
                    }
                }
            }

            if (!uiState.isLoadingHome && uiState.homeErrorMessage != null && sections.isEmpty()) {
                item(key = "new-error") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ErrorRow(message = uiState.homeErrorMessage, onRetry = onRetryHome)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewHeroCard(
    track: Track,
    eyebrow: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        TrackArtwork(
            artworkUri = track.artworkUri,
            artworkBitmap = null,
            modifier = Modifier.fillMaxSize(),
            cornerRadiusDp = 0,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.55f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                text = eyebrow,
                fontSize = 10.sp,
                fontWeight = FontWeight(650),
                letterSpacing = 0.6.sp,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = track.artist,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            PlayGlyph(color = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun NewAlbumCard(
    track: Track,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(155.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
    ) {
        TrackArtwork(
            artworkUri = track.artworkUri,
            artworkBitmap = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadiusDp = 7,
        )
        Text(
            text = track.title,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        Text(
            text = track.artist,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
