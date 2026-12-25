package app.sonora.music

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.sonora.model.Track
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibraryItem
import app.sonora.music.account.toTrack
import app.sonora.music.playback.HomeSectionLayout
import app.sonora.music.playback.PlaybackUiState
import app.sonora.music.playback.Playlist
import coil.Coil
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HOME_MOOD_TITLES = setOf("Energize", "Feel good", "Relax", "Workout")

private const val LISTENED_TO_PREFIX = "Because you listened to "

internal data class HomeFeedSection(
    val title: String,
    val tracks: List<Track>,
    val description: String? = null,
    val key: String = title,
    val layout: HomeSectionLayout = HomeSectionLayout.CARDS,
    val remoteItems: List<RemoteLibraryItem> = emptyList(),
)

/** Splits items into swipeable columns of [rowsPerColumn] rows (YouTube Music Home pattern). */
internal fun <T> trackColumns(items: List<T>, rowsPerColumn: Int = 4): List<List<T>> =
    items.chunked(rowsPerColumn)

internal data class HomeFeed(
    val topPicks: List<Track>,
    val sections: List<HomeFeedSection>,
)

/**
 * Turns the real home feed and listening history into the Listen Now sections:
 * two editorial picks from actual tracks, then Recents, the known YouTube
 * shelves in a fixed order (albums and singles, song mixes, listen again,
 * this year, covers, community) and the remaining feed sections (artist picks as "More Like
 * <artist>"). Mood shelves are dropped.
 */
internal fun buildHomeFeed(state: PlaybackUiState): HomeFeed {
    val homeSections = state.homeSections.filter { section ->
        section.tracks.isNotEmpty() || section.remoteItems.isNotEmpty()
    }
    val homeTracks = homeSections.flatMap { section -> section.tracks }.distinctBy { track -> track.id }
    val recents = state.recents.distinctBy { track -> track.id }
    val fallbackPicks = state.favorites + state.tracks
    val topPicks = (homeTracks + recents + fallbackPicks)
        .distinctBy { track -> track.id }
        .take(2)

    val indexed = homeSections.mapIndexed { index, section -> index to section }
    val used = mutableSetOf<Int>()

    val sections = buildList {
        val recentTracks = recents.take(20)
        if (recentTracks.isNotEmpty()) {
            add(
                HomeFeedSection(
                    title = "Recents",
                    tracks = recentTracks,
                    key = "recent",
                    layout = HomeSectionLayout.COLUMNS,
                ),
            )
        }

        fun knownShelf(
            matches: (String) -> Boolean,
            layout: HomeSectionLayout,
            cap: Int,
            displayTitle: String? = null,
        ) {
            val found = indexed.firstOrNull { (index, section) ->
                index !in used && matches(section.title.lowercase())
            } ?: return
            used += found.first
            val section = found.second
            add(
                HomeFeedSection(
                    title = displayTitle ?: section.title,
                    tracks = section.tracks.distinctBy { track -> track.id }.take(cap),
                    key = "home-${found.first}-${section.title}",
                    layout = layout,
                    remoteItems = section.remoteItems.take(cap),
                ),
            )
        }

        // The album shelf arrives titled "Fresh drops" (or an album-titled shelf).
        knownShelf(
            { it.contains("album") || it == "fresh drops" },
            HomeSectionLayout.CARDS,
            10,
            displayTitle = "Albums and Singles",
        )
        knownShelf({ it.contains("song mixes") }, HomeSectionLayout.COLUMNS, 20)
        knownShelf({ it.contains("listen again") }, HomeSectionLayout.COLUMNS, 20)
        knownShelf({ it.contains("this year") }, HomeSectionLayout.CARDS, 10)
        knownShelf({ it.contains("cover") }, HomeSectionLayout.COLUMNS, 10)
        knownShelf({ it.contains("community") }, HomeSectionLayout.CARDS, 10)

        indexed
            .filter { (index, section) -> index !in used && section.title !in HOME_MOOD_TITLES }
            .sortedBy { (_, section) -> if (section.title.startsWith(LISTENED_TO_PREFIX)) 0 else 1 }
            .forEach { (index, section) ->
                val title = if (section.title.startsWith(LISTENED_TO_PREFIX)) {
                    "More Like " + section.title.removePrefix(LISTENED_TO_PREFIX)
                } else {
                    section.title
                }
                add(
                    HomeFeedSection(
                        title = title,
                        tracks = section.tracks.distinctBy { track -> track.id }.take(12),
                        key = "home-$index-${section.title}",
                        layout = section.layout,
                        remoteItems = section.remoteItems.take(12),
                    ),
                )
            }
    }
    return HomeFeed(topPicks = topPicks, sections = sections)
}

/** Colors sampled from a track's artwork for the color-blended editorial card. */
internal data class ArtworkBlend(
    val vibrant: Color,
    val average: Color,
    val shadow: Color,
)

/**
 * Maps quantised artwork swatches into the card's blend: the accent keeps its
 * hue but is pushed into a legible band, the page colour is the sleeve's
 * dominant note and the shadow is its bottom edge.
 */
internal fun artworkBlendFromSeed(seed: ArtworkSeed): ArtworkBlend = ArtworkBlend(
    vibrant = seed.vibrant.withHsl(
        saturation = { adaptedArtworkSaturation(it, minimum = 0.55f, maximum = 1f) },
        lightness = { it.coerceIn(0.55f, 0.8f) },
    ),
    average = seed.dominant,
    shadow = seed.edge,
)

internal fun scaleColor(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = 1f,
)

internal fun mixColors(first: Color, second: Color, firstWeight: Float): Color {
    val w = firstWeight.coerceIn(0f, 1f)
    return Color(
        red = first.red * w + second.red * (1f - w),
        green = first.green * w + second.green * (1f - w),
        blue = first.blue * w + second.blue * (1f - w),
        alpha = 1f,
    )
}

/** Darkens a color until its perceived luminance is at or below [maxLuminance]. */
internal fun darkenForBackground(color: Color, maxLuminance: Float): Color {
    var result = color
    var guard = 0
    while (luminance(result) > maxLuminance && guard < 24) {
        result = scaleColor(result, 0.85f)
        guard++
    }
    return result
}

internal fun luminance(color: Color): Float =
    0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

/** Gradient stops for the editorial card: vibrant at the top, shadow at the bottom. */
internal fun editorialGradientColors(blend: ArtworkBlend?): List<Color> {
    if (blend == null) {
        return listOf(Color(0xFF17181B), Color(0xFF1C1E21), Color(0xFF17181B))
    }
    return listOf(
        darkenForBackground(mixColors(blend.vibrant, blend.average, 0.55f), 0.42f),
        darkenForBackground(blend.average, 0.34f),
        darkenForBackground(mixColors(blend.shadow, blend.average, 0.7f), 0.24f),
    )
}

@Composable
private fun rememberArtworkBlend(artworkUri: String?): ArtworkBlend? {
    val context = LocalContext.current
    var blend by remember(artworkUri) { mutableStateOf<ArtworkBlend?>(null) }
    LaunchedEffect(artworkUri) {
        blend = null
        val uri = artworkUri?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val bitmap = try {
            withContext(Dispatchers.IO) {
                val request = ImageRequest.Builder(context)
                    .data(if (uri.startsWith("http")) upscaleArtworkUrl(uri) else uri)
                    .size(48)
                    .allowHardware(false)
                    .build()
                Coil.imageLoader(context).execute(request).drawable?.toBitmap()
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
                blend = artworkSeedOf(software)?.let(::artworkBlendFromSeed)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Keep the neutral card colors when sampling fails.
            }
        }
    }
    return blend
}

@Immutable
private data class HomePalette(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val secondary: Color,
    val muted: Color,
    val primary: Color,
)

@Composable
private fun homePalette(): HomePalette = if (app.sonora.designsystem.LocalSonoraDarkTheme.current) {
    HomePalette(
        background = Color(0xFF040404),
        foreground = Color(0xFFF8F8F8),
        card = Color(0xFF17181B),
        secondary = Color(0xFF1C1E21),
        muted = Color(0xFF848689),
        primary = Color(0xFFFF3561),
    )
} else {
    HomePalette(
        background = Color(0xFFFFFFFF),
        foreground = Color(0xFF0B0B0B),
        card = Color(0xFFF2F2F2),
        secondary = Color(0xFFE9EBEE),
        muted = Color(0xFF707274),
        primary = Color(0xFFF81F55),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeTab(
    uiState: PlaybackUiState,
    onRetryHome: () -> Unit,
    onLoadMoreHome: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onProfileClick: () -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    playlists: List<Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    onOpenCollection: (RemoteLibraryItem) -> Unit = {},
) {
    val palette = homePalette()
    val feed = remember(uiState.homeSections, uiState.recents, uiState.favorites, uiState.tracks) {
        buildHomeFeed(uiState)
    }
    val nearEnd by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            layout.totalItemsCount > 0 && lastVisible >= layout.totalItemsCount - 3
        }
    }
    val canLoadMore =
        nearEnd &&
            uiState.hasMoreHome &&
            !uiState.isLoadingHome &&
            !uiState.isLoadingMoreHome &&
            uiState.homeErrorMessage == null
    LaunchedEffect(canLoadMore) {
        if (canLoadMore) onLoadMoreHome()
    }

    PullToRefreshBox(
        isRefreshing = uiState.isLoadingHome,
        onRefresh = onRetryHome,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(contentPadding),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "header") {
                Box(modifier = feedItemEnter()) {
                    HomeHeader(palette = palette, onProfileClick = onProfileClick)
                }
            }

            if (feed.topPicks.isNotEmpty()) {
                item(key = "top-picks") {
                    Box(modifier = feedItemEnter()) {
                        TopPicksRow(
                            tracks = feed.topPicks,
                            palette = palette,
                            onPlayTrack = onPlayTrack,
                        )
                    }
                }
            }

            uiState.errorMessage?.let { message ->
                item(key = "library-error") {
                    Text(
                        text = message,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            itemsIndexed(
                items = feed.sections,
                key = { _, section -> section.key },
            ) { _, section ->
                Box(modifier = feedItemEnter()) {
                    HomeMusicSection(
                        section = section,
                        palette = palette,
                        onPlayTrack = onPlayTrack,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        playlists = playlists,
                        onAddToPlaylist = onAddToPlaylist,
                        onOpenCollection = onOpenCollection,
                    )
                }
            }

            if (uiState.isLoadingMoreHome) {
                item(key = "home-loading-more") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Loading more",
                            fontSize = 13.sp,
                            color = palette.muted,
                        )
                    }
                }
            }

            if (uiState.isLoadingHome && uiState.homeSections.isEmpty()) {
                item(key = "loading") {
                    HomeFeedSkeleton(
                        showTopPicksSkeleton = feed.topPicks.isEmpty(),
                        palette = palette,
                    )
                }
            }

            if (!uiState.isLoadingHome && uiState.homeErrorMessage != null) {
                item(key = "home-error") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ErrorRow(
                            message = uiState.homeErrorMessage,
                            onRetry = if (uiState.homeErrorFromLoadMore) onLoadMoreHome else onRetryHome,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    palette: HomePalette,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Listen Now",
            fontSize = 34.sp,
            fontWeight = FontWeight(750),
            lineHeight = 39.sp,
            letterSpacing = (-1.15).sp,
            color = palette.foreground,
        )
        Box(
            modifier = Modifier
                .size(31.dp)
                .clip(CircleShape)
                .background(palette.secondary)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onProfileClick)
                .semantics { contentDescription = "Account" },
            contentAlignment = Alignment.Center,
        ) {
            PersonGlyph(color = palette.primary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TopPicksRow(
    tracks: List<Track>,
    palette: HomePalette,
    onPlayTrack: (Track) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Top Picks for You",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            letterSpacing = (-0.45).sp,
            color = palette.foreground,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = tracks,
                key = { _, track -> "pick-${track.id}" },
            ) { index, track ->
                if (index == 0) {
                    EditorialTrackCard(
                        track = track,
                        eyebrow = if (!track.album.isNullOrBlank()) "FEATURED ALBUM" else "FEATURED TRACK",
                        caption = track.album?.takeIf { album -> album.isNotBlank() } ?: "Play now",
                        showBottom = true,
                        palette = palette,
                        onClick = { onPlayTrack(track) },
                    )
                } else {
                    EditorialTrackCard(
                        track = track,
                        eyebrow = "MADE FOR YOU",
                        caption = null,
                        showBottom = false,
                        palette = palette,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialTrackCard(
    track: Track,
    eyebrow: String,
    caption: String?,
    showBottom: Boolean,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    val blend = rememberArtworkBlend(track.artworkUri)
    val targetColors = editorialGradientColors(blend)
    val topColor by animateColorAsState(targetColors[0], label = "topPickTop")
    val midColor by animateColorAsState(targetColors[1], label = "topPickMid")
    val bottomColor by animateColorAsState(targetColors[2], label = "topPickBottom")
    val glowColor = (blend?.vibrant ?: palette.secondary).copy(alpha = 0.55f)
    val haloColor = (blend?.average ?: palette.card).copy(alpha = 0.45f)
    val onArtwork = Color.White
    val onArtworkMuted = Color.White.copy(alpha = 0.72f)

    Box(
        modifier = Modifier
            .width(312.dp)
            .height(398.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(topColor, midColor, bottomColor),
                ),
            )
            .clickable(onClick = onClick),
    ) {
        // Soft pools of the artwork's own colors blended into the card.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = (-50).dp)
                .size(260.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-70).dp, y = 60.dp)
                .size(240.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(haloColor, Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 15.dp, bottom = 12.dp),
            ) {
                Text(
                    text = eyebrow,
                    fontSize = 10.sp,
                    fontWeight = FontWeight(650),
                    lineHeight = 11.sp,
                    letterSpacing = 0.6.sp,
                    color = onArtworkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight(650),
                    lineHeight = 33.sp,
                    letterSpacing = (-0.5).sp,
                    color = onArtwork,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 13.dp),
                )
                Text(
                    text = track.artist,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = onArtworkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TrackArtwork(
                    artworkUri = track.artworkUri,
                    artworkBitmap = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp),
                    cornerRadiusDp = 0,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, end = 13.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBottom) {
                    Text(
                        text = caption.orEmpty(),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = (-0.15).sp,
                        color = onArtwork,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Box(
                    modifier = Modifier
                        .size(27.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CardPlayGlyph(color = onArtwork, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeMusicSection(
    section: HomeFeedSection,
    palette: HomePalette,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    playlists: List<Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    onOpenCollection: (RemoteLibraryItem) -> Unit = {},
) {
    val rowState = rememberLazyListState()
    val columns = trackColumns(section.tracks)
    val remoteColumns = section.remoteItems.takeIf { it.isNotEmpty() }?.let { trackColumns(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 36.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = if (section.description != null) 8.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = section.title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 24.sp,
                letterSpacing = (-0.4).sp,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (section.description != null) {
            Text(
                text = section.description,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.muted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
        if (section.layout == HomeSectionLayout.COLUMNS && remoteColumns != null) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = remoteColumns,
                    key = { index, column -> "rcolumn-$index-${column.firstOrNull()?.id.orEmpty()}" },
                ) { _, column ->
                    Column(modifier = Modifier.width(345.dp)) {
                        column.forEach { item ->
                            RemoteTrackRow(
                                item = item,
                                palette = palette,
                                onClick = item.toTrack()?.let { track -> { onPlayTrack(track) } }
                                    ?: if (item.kind == RemoteItemKind.PLAYLIST) {
                                        { onOpenCollection(item) }
                                    } else {
                                        null
                                    },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                playlists = playlists,
                                onAddToPlaylist = onAddToPlaylist,
                            )
                        }
                    }
                }
            }
        } else if (section.layout == HomeSectionLayout.COLUMNS) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = columns,
                    key = { index, column -> "column-$index-${column.firstOrNull()?.id.orEmpty()}" },
                ) { _, column ->
                    Column(modifier = Modifier.width(345.dp)) {
                        column.forEach { track ->
                            TrackListRow(
                                track = track,
                                palette = palette,
                                onClick = { onPlayTrack(track) },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                playlists = playlists,
                                onAddToPlaylist = onAddToPlaylist,
                            )
                        }
                    }
                }
            }
        } else if (section.remoteItems.isNotEmpty()) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = section.remoteItems,
                    key = { index, item -> "remote-$index-${item.id}" },
                ) { _, item ->
                    val track = item.toTrack()
                    if (track != null) {
                        AlbumCard(track = track, palette = palette, onClick = { onPlayTrack(track) })
                    } else {
                        CollectionCard(
                            item = item,
                            palette = palette,
                            onClick = if (item.kind == RemoteItemKind.PLAYLIST) {
                                { onOpenCollection(item) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        } else {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = section.tracks,
                    key = { _, track -> track.id },
                ) { _, track ->
                    AlbumCard(
                        track = track,
                        palette = palette,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackListRow(
    track: Track,
    palette: HomePalette,
    onClick: () -> Unit,
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    playlists: List<Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    EntryRow(
        artworkUri = track.artworkUri,
        title = track.title,
        subtitle = track.artist,
        palette = palette,
        onClick = onClick,
        menuTrack = track,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        playlists = playlists,
        onAddToPlaylist = onAddToPlaylist,
        modifier = modifier,
    )
}

@Composable
private fun RemoteTrackRow(
    item: RemoteLibraryItem,
    palette: HomePalette,
    onClick: (() -> Unit)?,
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    playlists: List<Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    EntryRow(
        artworkUri = item.thumbnailUrl,
        title = item.title,
        subtitle = remoteRowSubtitle(item),
        palette = palette,
        onClick = onClick,
        menuTrack = item.toTrack(),
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        playlists = playlists,
        onAddToPlaylist = onAddToPlaylist,
        modifier = modifier,
    )
}

private val ROW_TYPE_PREFIXES = setOf("Song", "Single", "Album", "Playlist", "Video", "Episode")

/** Row byline like Bitchord: full "Song \u2022 Artist" only for typed bylines, otherwise artists only. */
internal fun remoteRowSubtitle(item: RemoteLibraryItem): String {
    val subtitle = item.subtitle?.takeIf { it.isNotBlank() }
        ?: return item.artists.joinToString(", ")
    return if (subtitle.substringBefore(" \u2022 ") in ROW_TYPE_PREFIXES) {
        subtitle
    } else {
        item.artists.joinToString(", ").ifBlank { subtitle }
    }
}

internal fun remoteCardSubtitle(item: RemoteLibraryItem): String =
    item.subtitle?.takeIf { it.isNotBlank() } ?: item.artists.joinToString(", ")

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(
    artworkUri: String?,
    title: String,
    subtitle: String,
    palette: HomePalette,
    onClick: (() -> Unit)?,
    menuTrack: Track? = null,
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    playlists: List<Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var choosingPlaylist by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rowScale by animateFloatAsState(targetValue = if (pressed && (onClick != null || menuTrack != null)) 0.985f else 1f, label = "rowPress")
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(6.dp))
                .graphicsLayer { scaleX = rowScale; scaleY = rowScale }
                .then(
                    if (onClick != null || menuTrack != null) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick ?: {},
                            onLongClick = if (menuTrack != null) {
                                { menuExpanded = true }
                            } else {
                                null
                            },
                        )
                    } else {
                        Modifier
                    },
                )
                .semantics { contentDescription = "$title by $subtitle" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(
                artworkUri = artworkUri,
                artworkBitmap = null,
                modifier = Modifier.size(52.dp),
                cornerRadiusDp = 6,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    color = palette.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (menuTrack != null) {
                VerticalDotsGlyph(color = palette.muted, modifier = Modifier.size(20.dp))
            }
        }
        if (menuTrack != null) {
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = {
                    menuExpanded = false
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
                                    menuExpanded = false
                                    choosingPlaylist = false
                                    onAddToPlaylist(menuTrack, playlist.id)
                                },
                            )
                        }
                    }
                } else {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        onClick = {
                            menuExpanded = false
                            onPlayNext(menuTrack)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue(menuTrack)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        onClick = { choosingPlaylist = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalDotsGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension * 0.09f
        val centerX = size.width / 2f
        listOf(0.22f, 0.5f, 0.78f).forEach { fraction ->
            drawCircle(
                color = color,
                radius = radius,
                center = Offset(centerX, size.height * fraction),
            )
        }
    }
}

@Composable
private fun CollectionCard(
    item: RemoteLibraryItem,
    palette: HomePalette,
    onClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed && onClick != null) 0.97f else 1f, label = "cardPress")
    Column(
        modifier = Modifier
            .width(150.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick) else Modifier),
    ) {
        TrackArtwork(
            artworkUri = item.thumbnailUrl,
            artworkBitmap = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadiusDp = 10,
        )
        Text(
            text = item.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = remoteCardSubtitle(item),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumCard(
    track: Track,
    palette: HomePalette,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.97f else 1f, label = "albumPress")
    Column(
        modifier = Modifier
            .width(150.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        TrackArtwork(
            artworkUri = track.artworkUri,
            artworkBitmap = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadiusDp = 10,
        )
        Text(
            text = track.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = track.artist,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeFeedSkeleton(
    showTopPicksSkeleton: Boolean,
    palette: HomePalette,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showTopPicksSkeleton) {
            Text(
                text = "Top Picks for You",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp,
                letterSpacing = (-0.45).sp,
                color = palette.foreground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(List(2) { it }) { _, _ ->
                    ShimmerBox(
                        modifier = Modifier
                            .width(312.dp)
                            .height(398.dp),
                        cornerRadius = 10,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .padding(top = 36.dp)
                .fillMaxWidth(),
        ) {
            ShimmerBox(
                modifier = Modifier
                    .padding(start = 16.dp)
                    .width(140.dp)
                    .height(22.dp),
                cornerRadius = 5,
            )
            Spacer(Modifier.height(12.dp))
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(List(4) { it }) { _, _ ->
                    Column(modifier = Modifier.width(150.dp)) {
                        ShimmerBox(modifier = Modifier.size(150.dp), cornerRadius = 10)
                        Spacer(Modifier.height(8.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .width(110.dp)
                                .height(14.dp),
                            cornerRadius = 4,
                        )
                        Spacer(Modifier.height(5.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .width(80.dp)
                                .height(12.dp),
                            cornerRadius = 4,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardPlayGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.2f, size.height * 0.12f)
            lineTo(size.width * 0.9f, size.height * 0.5f)
            lineTo(size.width * 0.2f, size.height * 0.88f)
            close()
        }
        drawPath(path, color)
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 1.4.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
