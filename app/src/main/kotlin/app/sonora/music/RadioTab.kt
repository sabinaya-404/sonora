package app.sonora.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import app.sonora.music.playback.HomeSection
import app.sonora.music.playback.PlaybackUiState

private val STATION_COLORS = listOf(
    Color(0xFFFA2D48),
    Color(0xFF5E5CE6),
    Color(0xFF30D158),
    Color(0xFF64D2FF),
    Color(0xFFFF9F0A),
    Color(0xFFBF5AF2),
)

private fun stationTagline(sectionTitle: String): String = when {
    sectionTitle.contains("Energize", ignoreCase = true) -> "Turn it up."
    sectionTitle.contains("Feel good", ignoreCase = true) -> "All the songs you love."
    sectionTitle.contains("Relax", ignoreCase = true) -> "A place to unwind."
    sectionTitle.contains("Workout", ignoreCase = true) -> "Built for the grind."
    sectionTitle.contains("Trending", ignoreCase = true) -> "New music. First."
    else -> "All the songs you love."
}

/** "Radio" tab: stations built from the real home feed sections. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RadioTab(
    uiState: PlaybackUiState,
    onRetryHome: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val stations = uiState.homeSections.filter { section -> section.tracks.isNotEmpty() }
    val heroSection = stations.firstOrNull()
    val heroTrack = heroSection?.tracks?.firstOrNull()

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
            item(key = "radio-header") {
                Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                    Text(
                        text = "Radio",
                        fontSize = 34.sp,
                        fontWeight = FontWeight(750),
                        lineHeight = 39.sp,
                        letterSpacing = (-1.15).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "ON AIR NOW",
                        fontSize = 11.sp,
                        fontWeight = FontWeight(650),
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
                    )
                }
            }

            if (heroSection != null && heroTrack != null) {
                item(key = "radio-hero") {
                    RadioHeroCard(
                        track = heroTrack,
                        onListenLive = { onPlayTrack(heroTrack, heroSection.tracks) },
                    )
                }
            }

            if (stations.isNotEmpty()) {
                item(key = "radio-listen-live-title") {
                    Text(
                        text = "Listen Live",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.45).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item(key = "radio-stations") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(stations, key = { section -> section.title }) { section ->
                            val color = STATION_COLORS[stations.indexOf(section).mod(STATION_COLORS.size)]
                            StationTile(
                                section = section,
                                color = color,
                                onClick = {
                                    val first = section.tracks.firstOrNull()
                                    if (first != null) onPlayTrack(first, section.tracks)
                                },
                            )
                        }
                    }
                }
            }

            stations.forEach { section ->
                item(key = "radio-section-${section.title}") {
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
                item(key = "radio-row-${section.title}") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(section.tracks, key = { track -> track.id }) { track ->
                            RadioAlbumCard(
                                track = track,
                                onClick = { onPlayTrack(track, section.tracks) },
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingHome && stations.isEmpty()) {
                item(key = "radio-loading") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(240.dp), cornerRadius = 10)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(3) {
                                ShimmerBox(modifier = Modifier.size(width = 170.dp, height = 150.dp), cornerRadius = 10)
                            }
                        }
                    }
                }
            }

            if (!uiState.isLoadingHome && uiState.homeErrorMessage != null && stations.isEmpty()) {
                item(key = "radio-error") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ErrorRow(message = uiState.homeErrorMessage, onRetry = onRetryHome)
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioHeroCard(
    track: Track,
    onListenLive: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onListenLive),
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
                            Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            RadioGlyph(color = Color.White, modifier = Modifier.size(22.dp))
            Text(
                text = "Sonora Music 1",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text = "${track.title} — ${track.artist}",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(
                    text = "Listen live",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
                PlayGlyph(color = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun StationTile(
    section: HomeSection,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(170.dp)
            .height(150.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            RadioGlyph(color = Color.White, modifier = Modifier.size(20.dp))
            Text(
                text = "SONORA",
                fontSize = 10.sp,
                fontWeight = FontWeight(650),
                letterSpacing = 0.6.sp,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = section.title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stationTagline(section.title),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            PlayGlyph(color = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun RadioAlbumCard(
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
