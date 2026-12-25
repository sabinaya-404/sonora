package app.sonora.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibrary
import app.sonora.account.RemoteLibraryItem
import app.sonora.model.Track
import app.sonora.music.account.AccountUiState
import app.sonora.music.account.RemoteListState
import app.sonora.music.account.RemotePlaylistState
import app.sonora.music.account.toTrack
import app.sonora.music.playback.PlaybackUiState

private const val SECTION_GROUPS = "groups"
private const val SECTION_SONGS = "songs"
private const val SECTION_ARTISTS = "artists"
private const val SECTION_ALBUMS = "albums"
private const val SECTION_PLAYLISTS = "playlists"
private const val SECTION_LIKED = "liked"
private const val SECTION_PLAYLIST_DETAIL = "playlist_detail"
private const val SECTION_DOWNLOADS = "downloads"
private const val SECTION_LOCAL_FILES = "local_files"
private const val SECTION_ARTIST_DETAIL = "artist_detail"
private const val SECTION_ALBUM_DETAIL = "album_detail"
private const val SECTION_REMOTE_PLAYLISTS = "remote_playlists"
private const val SECTION_REMOTE_ARTISTS = "remote_artists"
private const val SECTION_REMOTE_ALBUM_DETAIL = "remote_album_detail"
private const val SECTION_REMOTE_PLAYLIST_DETAIL = "remote_playlist_detail"

private val REMOTE_SECTIONS = setOf(
    SECTION_REMOTE_ARTISTS,
    SECTION_REMOTE_ALBUM_DETAIL,
    SECTION_REMOTE_PLAYLIST_DETAIL,
)

internal fun groupTracksByArtist(tracks: List<Track>): List<Pair<String, List<Track>>> =
    tracks
        .groupBy { track -> track.artist.takeIf { it.isNotBlank() } ?: "Unknown artist" }
        .entries
        .map { entry -> entry.key to entry.value }
        .sortedBy { (name, _) -> name.lowercase() }

data class AlbumGroup(
    val key: String,
    val name: String,
    val tracks: List<Track>,
)

internal fun albumKey(track: Track): String {
    val name = track.album?.takeIf { it.isNotBlank() } ?: "Unknown album"
    return track.albumId?.let { albumId -> "id:$albumId" } ?: "name:${name.lowercase()}"
}

internal fun groupTracksByAlbum(tracks: List<Track>): List<AlbumGroup> =
    tracks
        .groupBy { track -> albumKey(track) to (track.album?.takeIf { it.isNotBlank() } ?: "Unknown album") }
        .entries
        .map { entry -> AlbumGroup(entry.key.first, entry.key.second, entry.value) }
        .sortedBy { group -> group.name.lowercase() }

internal fun filterLibraryTracks(tracks: List<Track>, query: String): List<Track> {
    val normalized = query.trim().lowercase()
    if (normalized.isEmpty()) return tracks
    return tracks.filter { track ->
        track.title.lowercase().contains(normalized) ||
            track.artist.lowercase().contains(normalized) ||
            track.album?.lowercase()?.contains(normalized) == true
    }
}

internal fun mergeLikedTracks(local: List<Track>, remote: List<Track>): List<Track> {
    val seen = HashSet<String>()
    return (local + remote).filter { track -> seen.add(track.id) }
}

internal fun sortAlbumTracks(tracks: List<Track>): List<Track> = tracks.sortedWith(
    compareBy<Track> { track -> track.discNumber ?: Int.MAX_VALUE }
        .thenBy { track -> track.trackNumber ?: Int.MAX_VALUE }
        .thenBy { track -> track.title.lowercase() },
)

@Composable
internal fun LibraryTab(
    uiState: PlaybackUiState,
    onRetry: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    playlists: List<app.sonora.music.playback.Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDownloadTrack: (Track) -> Unit = {},
    onRemoveDownload: (Track) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onRemoveFromPlaylist: (Track, String) -> Unit = { _, _ -> },
    onOpenAccount: (() -> Unit)? = null,
    accountState: AccountUiState = AccountUiState(),
    onLoadRemotePlaylists: (Boolean) -> Unit = {},
    onLoadMoreRemotePlaylists: () -> Unit = {},
    onLoadRemoteLikedSongs: (Boolean) -> Unit = {},
    onLoadMoreRemoteLikedSongs: () -> Unit = {},
    onLoadRemoteArtists: (Boolean) -> Unit = {},
    onLoadMoreRemoteArtists: () -> Unit = {},
    onLoadRemoteAlbums: (Boolean) -> Unit = {},
    onLoadMoreRemoteAlbums: () -> Unit = {},
    onOpenRemotePlaylist: (String, String) -> Unit = { _, _ -> },
    onRefreshRemotePlaylist: () -> Unit = {},
    onLoadMoreRemotePlaylist: () -> Unit = {},
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    var section by rememberSaveable { mutableStateOf(SECTION_GROUPS) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var sectionKey by rememberSaveable { mutableStateOf("") }
    var sectionTitle by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }

    fun goBack() {
        section = when (section) {
            SECTION_ARTIST_DETAIL -> SECTION_ARTISTS
            SECTION_ARTISTS -> SECTION_LOCAL_FILES
            SECTION_ALBUM_DETAIL -> SECTION_ALBUMS
            SECTION_ALBUMS -> SECTION_LOCAL_FILES
            SECTION_SONGS -> SECTION_LOCAL_FILES
            SECTION_LOCAL_FILES -> SECTION_GROUPS
            SECTION_PLAYLIST_DETAIL -> SECTION_PLAYLISTS
            SECTION_REMOTE_PLAYLIST_DETAIL -> SECTION_PLAYLISTS
            SECTION_REMOTE_ARTISTS, SECTION_REMOTE_ALBUM_DETAIL -> SECTION_GROUPS
            else -> SECTION_GROUPS
        }
        if (section == SECTION_GROUPS) {
            sectionKey = ""
            sectionTitle = ""
        }
    }

    BackHandler(enabled = section != SECTION_GROUPS) { goBack() }

    val hasRemoteAccount = accountState.session != null
    LaunchedEffect(section, hasRemoteAccount) {
        if (!hasRemoteAccount) return@LaunchedEffect
        when (section) {
            SECTION_GROUPS -> onLoadRemoteAlbums(false)
            SECTION_PLAYLISTS -> onLoadRemotePlaylists(false)
            SECTION_LIKED -> onLoadRemoteLikedSongs(false)
            SECTION_REMOTE_ARTISTS -> onLoadRemoteArtists(false)
        }
    }

    val tracks = remember(uiState.tracks, query) {
        filterLibraryTracks(uiState.tracks, query)
    }
    val artists = remember(tracks) { groupTracksByArtist(tracks) }
    val albums = remember(tracks) { groupTracksByAlbum(tracks) }
    val remoteLikedTracks = remember(accountState.likedSongs.items) {
        accountState.likedSongs.items
            .mapNotNull { item -> item.toTrack() }
            .distinctBy { track -> track.id }
    }
    val likedTracks = remember(uiState.favorites, remoteLikedTracks, hasRemoteAccount) {
        if (hasRemoteAccount) {
            mergeLikedTracks(uiState.favorites, remoteLikedTracks)
        } else {
            uiState.favorites
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            LibraryHeader(
                title = when (section) {
                    SECTION_SONGS -> "Songs"
                    SECTION_ARTISTS -> "Artists"
                    SECTION_ALBUMS -> "Albums"
                    SECTION_PLAYLISTS -> "Playlists"
                    SECTION_LIKED -> "Liked Songs"
                    SECTION_DOWNLOADS -> "Downloads"
                    SECTION_LOCAL_FILES -> "Local Files"
                    SECTION_PLAYLIST_DETAIL -> sectionTitle.ifBlank { sectionKey }
                    SECTION_ARTIST_DETAIL -> sectionKey
                    SECTION_ALBUM_DETAIL -> sectionTitle.ifBlank { sectionKey }
                    SECTION_REMOTE_PLAYLISTS -> "Account playlists"
                    SECTION_REMOTE_ARTISTS -> "Subscribed artists"
                    SECTION_REMOTE_PLAYLIST_DETAIL, SECTION_REMOTE_ALBUM_DETAIL ->
                        accountState.playlistDetail.title.ifBlank { sectionTitle.ifBlank { "Playlist" } }
                    else -> "Library"
                },
                showBack = section != SECTION_GROUPS,
                onBack = { goBack() },
                onOpenAccount = onOpenAccount,
            )
        }

        if (section == SECTION_GROUPS || section == SECTION_LOCAL_FILES || section == SECTION_SONGS) {
            item {
                LibrarySearchField(
                    query = query,
                    onQueryChange = { query = it },
                )
            }
        }

        if (section in REMOTE_SECTIONS) {
            if (accountState.session == null) {
                item(key = "remote-disconnected") {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Reconnect your Google account to see your YouTube Music library.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (onOpenAccount != null) {
                            TextButton(onClick = onOpenAccount) { Text("Reconnect account") }
                        }
                    }
                }
            } else {
                when (section) {
                    SECTION_REMOTE_ARTISTS ->
                        remoteListContent(
                            state = accountState.artists,
                            emptyText = "No subscribed artists yet.",
                            onRefresh = { onLoadRemoteArtists(true) },
                            onLoadMore = onLoadMoreRemoteArtists,
                        ) { item ->
                            RemoteReadOnlyRow(
                                title = item.title,
                                subtitle = item.subtitle?.takeIf(String::isNotBlank) ?: "Artist",
                                artworkUri = item.thumbnailUrl,
                            )
                        }
                    SECTION_REMOTE_PLAYLIST_DETAIL, SECTION_REMOTE_ALBUM_DETAIL ->
                        remotePlaylistDetailContent(
                            detail = accountState.playlistDetail,
                            onRefresh = onRefreshRemotePlaylist,
                            onLoadMore = onLoadMoreRemotePlaylist,
                            onPlayTrack = onPlayTrack,
                        )
                }
            }
            return@LazyColumn
        }

        if (section != SECTION_GROUPS && (section == SECTION_SONGS ||
                section == SECTION_ARTIST_DETAIL || section == SECTION_ALBUM_DETAIL ||
                section == SECTION_LIKED || section == SECTION_PLAYLIST_DETAIL ||
                section == SECTION_DOWNLOADS)
        ) {
            val likedState = accountState.likedSongs
            val showRemoteLiked = section == SECTION_LIKED && hasRemoteAccount
            val likedPending =
                showRemoteLiked &&
                    !likedState.hasLoaded &&
                    likedState.errorMessage == null
            val detailTracks = when (section) {
                SECTION_PLAYLIST_DETAIL ->
                    playlists.firstOrNull { playlist -> playlist.id == sectionKey }?.tracks
                        ?: emptyList()
                SECTION_LIKED -> likedTracks
                SECTION_DOWNLOADS -> uiState.downloads.map { entry -> entry.track }
                SECTION_ARTIST_DETAIL -> tracks.filter { track ->
                    (track.artist.takeIf { it.isNotBlank() } ?: "Unknown artist") == sectionKey
                }
                SECTION_ALBUM_DETAIL -> sortAlbumTracks(
                    tracks.filter { track -> albumKey(track) == sectionKey },
                )
                else -> tracks
            }
            if (showRemoteLiked) {
                item(key = "liked-remote-header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Text(
                            text = "YouTube Music liked songs",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onLoadRemoteLikedSongs(true) },
                            enabled = !likedState.isLoading && !likedState.isLoadingMore,
                        ) { Text("Refresh") }
                    }
                }
                if (likedPending || (likedState.isLoading && likedState.items.isEmpty())) {
                    item(key = "liked-remote-loading") { LoadingTrackRows(count = 5) }
                }
                val likedError = likedState.errorMessage
                if (likedError != null && likedState.items.isEmpty()) {
                    item(key = "liked-remote-error") {
                        ErrorRow(
                            message = likedError,
                            onRetry = {
                                if (likedState.errorFromLoadMore) {
                                    onLoadMoreRemoteLikedSongs()
                                } else {
                                    onLoadRemoteLikedSongs(true)
                                }
                            },
                        )
                    }
                }
            }
            val suppressEmpty =
                showRemoteLiked &&
                    (
                        likedPending ||
                            (likedState.isLoading && likedState.items.isEmpty()) ||
                            (likedState.errorMessage != null && likedState.items.isEmpty())
                        )
            if (detailTracks.isEmpty() && !suppressEmpty) {
                item {
                    Text(
                        text = when {
                            section == SECTION_PLAYLIST_DETAIL ->
                                "No songs in this playlist yet."
                            section == SECTION_DOWNLOADS -> uiState.downloadErrorMessage
                                ?: "No downloads yet. Download a song from its menu to play it offline."
                            section == SECTION_LIKED ->
                                if (showRemoteLiked && likedState.hasLoaded) {
                                    "No liked songs yet in this account."
                                } else {
                                    "No liked songs yet. Tap the star on a song to add it here."
                                }
                            query.isBlank() -> "No audio files found."
                            else -> "No songs match your search."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(detailTracks, key = { track -> track.id }) { track ->
                Box(modifier = feedItemEnter()) {
                    LibraryTrackRow(
                        track = track,
                        queue = detailTracks,
                        onPlayTrack = onPlayTrack,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        playlists = playlists,
                        onAddToPlaylist = onAddToPlaylist,
                        downloadedIds = downloadedIds,
                        downloadingIds = downloadingIds,
                        onDownloadTrack = onDownloadTrack,
                        onRemoveDownload = onRemoveDownload,
                        onRemoveFromPlaylist = if (section == SECTION_PLAYLIST_DETAIL) {
                            { trackToRemove -> onRemoveFromPlaylist(trackToRemove, sectionKey) }
                        } else {
                            null
                        },
                    )
                }
            }
            if (showRemoteLiked) {
                val likedError = likedState.errorMessage
                if (likedError != null && likedState.items.isNotEmpty()) {
                    item(key = "liked-remote-more-error") {
                        ErrorRow(
                            message = likedError,
                            onRetry = {
                                if (likedState.errorFromLoadMore) {
                                    onLoadMoreRemoteLikedSongs()
                                } else {
                                    onLoadRemoteLikedSongs(true)
                                }
                            },
                        )
                    }
                }
                if (likedState.nextContinuation != null && likedState.items.isNotEmpty()) {
                    item(key = "liked-remote-more") {
                        RemoteLoadMoreRow(
                            isLoading = likedState.isLoadingMore,
                            onClick = onLoadMoreRemoteLikedSongs,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        if (uiState.isLoading) {
            item {
                LoadingTrackRows(count = 6)
            }
        }

        uiState.errorMessage?.let { message ->
            item {
                ErrorRow(message = message, onRetry = onRetry)
            }
        }

        when (section) {
            SECTION_GROUPS -> {
                item {
                    Column(
                        modifier = feedItemEnter()
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        LibraryGroupRow(
                            label = "Playlists",
                            onClick = { section = SECTION_PLAYLISTS },
                        ) { color -> ListGlyph(color) }
                        LibraryDivider()
                        LibraryGroupRow(
                            label = "Liked Songs",
                            count = likedTracks.size,
                            onClick = { section = SECTION_LIKED },
                        ) { color -> StarGlyph(color) }
                        LibraryDivider()
                        LibraryGroupRow(
                            label = "Downloads",
                            count = uiState.downloads.size,
                            onClick = { section = SECTION_DOWNLOADS },
                        ) { color -> DownloadGlyph(color) }
                        LibraryDivider()
                        LibraryGroupRow(
                            label = "Local Files",
                            count = tracks.size,
                            onClick = { section = SECTION_LOCAL_FILES },
                        ) { color -> NoteGlyph(color) }
                    }
                }
                if (accountState.session != null || accountState.needsReconnect) {
                    item(key = "remote-library-groups") {
                        Column(
                            modifier = feedItemEnter()
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            Text(
                                text = "YouTube Music",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                            )
                            if (accountState.session == null) {
                                LibraryGroupRow(
                                    label = "Reconnect Google account",
                                    onClick = { onOpenAccount?.invoke() },
                                ) { color -> PersonGlyph(color) }
                            } else {
                                LibraryGroupRow(
                                    label = "Subscribed artists",
                                    count = accountState.artists.items.size.takeIf {
                                        accountState.artists.hasLoaded
                                    },
                                    onClick = { section = SECTION_REMOTE_ARTISTS },
                                ) { color -> PersonGlyph(color) }
                            }
                        }
                    }
                }
                if (!hasRemoteAccount && !uiState.isLoading && uiState.errorMessage == null && tracks.isEmpty()) {
                    item {
                        Text(
                            text = if (query.isBlank()) {
                                "No audio files found on this device yet."
                            } else {
                                "No songs match your search."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                if (hasRemoteAccount) {
                    val remoteAlbums = accountState.albums
                    val albumsPending =
                        !remoteAlbums.hasLoaded && remoteAlbums.errorMessage == null
                    val remoteAlbumItems =
                        remoteAlbums.items.filter { item ->
                            item.kind == RemoteItemKind.ALBUM && item.id.isNotBlank()
                        }
                    item(key = "remote-albums-header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp, bottom = 4.dp),
                        ) {
                            Text(
                                text = "Albums",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onLoadRemoteAlbums(true) },
                                enabled = !remoteAlbums.isLoading && !remoteAlbums.isLoadingMore,
                            ) { Text("Refresh") }
                        }
                    }
                    if (albumsPending ||
                        (remoteAlbums.isLoading && remoteAlbumItems.isEmpty())
                    ) {
                        item(key = "remote-albums-loading") { LoadingTrackRows(count = 2) }
                    }
                    val albumsError = remoteAlbums.errorMessage
                    if (albumsError != null && remoteAlbumItems.isEmpty()) {
                        item(key = "remote-albums-error") {
                            ErrorRow(
                                message = albumsError,
                                onRetry = {
                                    if (remoteAlbums.errorFromLoadMore) {
                                        onLoadMoreRemoteAlbums()
                                    } else {
                                        onLoadRemoteAlbums(true)
                                    }
                                },
                            )
                        }
                    }
                    if (remoteAlbumItems.isEmpty() &&
                        remoteAlbums.hasLoaded &&
                        !remoteAlbums.isLoading &&
                        albumsError == null
                    ) {
                        item(key = "remote-albums-empty") {
                            Text(
                                text = "No subscribed albums yet.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                    items(
                        remoteAlbumItems.chunked(2),
                        key = { pair -> "remote-album-grid-${pair.first().id}" },
                    ) { pair ->
                        Row(
                            modifier = feedItemEnter()
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            pair.forEach { item ->
                                AlbumGridCard(
                                    name = item.title.ifBlank { "Untitled album" },
                                    artist = item.artists.joinToString(", ")
                                        .takeIf(String::isNotBlank)
                                        ?: item.subtitle?.takeIf(String::isNotBlank)
                                        ?: "Album",
                                    artworkUri = item.thumbnailUrl,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val title = item.title.ifBlank { "Album" }
                                        sectionTitle = title
                                        onOpenRemotePlaylist(
                                            item.browseId?.takeIf(String::isNotBlank) ?: item.id,
                                            title,
                                        )
                                        section = SECTION_REMOTE_ALBUM_DETAIL
                                    },
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (albumsError != null && remoteAlbumItems.isNotEmpty()) {
                        item(key = "remote-albums-more-error") {
                            ErrorRow(
                                message = albumsError,
                                onRetry = {
                                    if (remoteAlbums.errorFromLoadMore) {
                                        onLoadMoreRemoteAlbums()
                                    } else {
                                        onLoadRemoteAlbums(true)
                                    }
                                },
                            )
                        }
                    }
                    if (remoteAlbums.nextContinuation != null && remoteAlbumItems.isNotEmpty()) {
                        item(key = "remote-albums-more") {
                            RemoteLoadMoreRow(
                                isLoading = remoteAlbums.isLoadingMore,
                                onClick = onLoadMoreRemoteAlbums,
                            )
                        }
                    }
                }
            }
            SECTION_LOCAL_FILES -> {
                item(key = "local-files-groups") {
                    Column(
                        modifier = feedItemEnter()
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        LibraryGroupRow(
                            label = "Albums",
                            count = albums.size,
                            onClick = { section = SECTION_ALBUMS },
                        ) { color -> AlbumGlyph(color) }
                        LibraryDivider()
                        LibraryGroupRow(
                            label = "Artists",
                            count = artists.size,
                            onClick = { section = SECTION_ARTISTS },
                        ) { color -> PersonGlyph(color) }
                        LibraryDivider()
                        LibraryGroupRow(
                            label = "Songs",
                            count = tracks.size,
                            onClick = { section = SECTION_SONGS },
                        ) { color -> NoteGlyph(color) }
                    }
                }
                if (!uiState.isLoading && uiState.errorMessage == null && tracks.isEmpty()) {
                    item {
                        Text(
                            text = if (query.isBlank()) {
                                "No local files found on this device yet."
                            } else {
                                "No local files match your search."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
            }
            SECTION_ARTISTS -> {
                if (artists.isEmpty()) {
                    item {
                        Text(
                            text = "No artists found.",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(artists, key = { (name, _) -> name }) { (name, artistTracks) ->
                    Box(modifier = feedItemEnter()) {
                    GroupEntryRow(
                        title = name,
                        subtitle = "${artistTracks.size} songs",
                        artworkUri = artistTracks.firstOrNull()?.artworkUri,
                        onClick = {
                            sectionKey = name
                            section = SECTION_ARTIST_DETAIL
                        },
                    )
                    }
                }
            }
            SECTION_ALBUMS -> {
                if (albums.isEmpty()) {
                    item {
                        Text(
                            text = "No albums found.",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(albums, key = { group -> group.key }) { group ->
                    Box(modifier = feedItemEnter()) {
                    GroupEntryRow(
                        title = group.name,
                        subtitle = listOfNotNull(
                            group.tracks.firstOrNull()?.artist,
                            "${group.tracks.size} songs",
                        ).joinToString(" • "),
                        artworkUri = group.tracks.firstOrNull()?.artworkUri,
                        onClick = {
                            sectionKey = group.key
                            sectionTitle = group.name
                            section = SECTION_ALBUM_DETAIL
                        },
                    )
                    }
                }
            }
            SECTION_PLAYLISTS -> {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCreatePlaylist = true }
                            .padding(vertical = 12.dp)
                            .semantics { contentDescription = "New playlist" },
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "New Playlist",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                val remotePlaylists = accountState.playlists
                val remotePending =
                    hasRemoteAccount &&
                        !remotePlaylists.hasLoaded &&
                        remotePlaylists.errorMessage == null
                val remoteHasVisibleContent =
                    remotePlaylists.items.isNotEmpty() ||
                        remotePlaylists.isLoading ||
                        remotePlaylists.errorMessage != null
                if (playlists.isEmpty() && !remotePending && !remoteHasVisibleContent) {
                    item {
                        Text(
                            text = if (hasRemoteAccount) {
                                "No playlists yet. Create one or save playlists in YouTube Music."
                            } else {
                                "No playlists yet. Create one to get started."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(playlists, key = { playlist -> "local:${playlist.id}" }) { playlist ->
                    Box(modifier = feedItemEnter()) {
                        GroupEntryRow(
                            title = playlist.name,
                            subtitle = if (playlist.tracks.size == 1) {
                                "1 song"
                            } else {
                                "${playlist.tracks.size} songs"
                            },
                            artworkUri = playlist.tracks.firstOrNull()?.artworkUri,
                            onClick = {
                                sectionKey = playlist.id
                                sectionTitle = playlist.name
                                section = SECTION_PLAYLIST_DETAIL
                            },
                        )
                    }
                }
                if (hasRemoteAccount) {
                    if (remotePlaylists.items.isNotEmpty() || remotePlaylists.isLoading || remotePlaylists.errorMessage != null) {
                        item(key = "remote-playlists-header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 4.dp),
                            ) {
                                Text(
                                    text = "YouTube Music playlists",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onLoadRemotePlaylists(true) },
                                    enabled = !remotePlaylists.isLoading && !remotePlaylists.isLoadingMore,
                                ) { Text("Refresh") }
                            }
                        }
                    }
                    if (remotePlaylists.isLoading && remotePlaylists.items.isEmpty()) {
                        item(key = "remote-playlists-loading") { LoadingTrackRows(count = 4) }
                    }
                    val remoteError = remotePlaylists.errorMessage
                    if (remoteError != null && remotePlaylists.items.isEmpty()) {
                        item(key = "remote-playlists-error") {
                            ErrorRow(
                                message = remoteError,
                                onRetry = {
                                    if (remotePlaylists.errorFromLoadMore) {
                                        onLoadMoreRemotePlaylists()
                                    } else {
                                        onLoadRemotePlaylists(true)
                                    }
                                },
                            )
                        }
                    }
                    items(
                        remotePlaylists.items,
                        key = { item -> "remote:${item.kind}:${item.id}" },
                    ) { item ->
                        Box(modifier = feedItemEnter()) {
                            GroupEntryRow(
                                title = item.title.ifBlank { "Untitled playlist" },
                                subtitle = item.subtitle?.takeIf(String::isNotBlank) ?: "YouTube Music",
                                artworkUri = item.thumbnailUrl,
                                onClick = {
                                    sectionTitle = item.title
                                    onOpenRemotePlaylist(RemoteLibrary.playlistBrowseId(item), item.title)
                                    section = SECTION_REMOTE_PLAYLIST_DETAIL
                                },
                            )
                        }
                    }
                    if (remoteError != null && remotePlaylists.items.isNotEmpty()) {
                        item(key = "remote-playlists-more-error") {
                            ErrorRow(
                                message = remoteError,
                                onRetry = {
                                    if (remotePlaylists.errorFromLoadMore) {
                                        onLoadMoreRemotePlaylists()
                                    } else {
                                        onLoadRemotePlaylists(true)
                                    }
                                },
                            )
                        }
                    }
                    if (remotePlaylists.nextContinuation != null && remotePlaylists.items.isNotEmpty()) {
                        item(key = "remote-playlists-more") {
                            RemoteLoadMoreRow(
                                isLoading = remotePlaylists.isLoadingMore,
                                onClick = onLoadMoreRemotePlaylists,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreatePlaylist = false
                    },
                    enabled = newPlaylistName.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AlbumGridCard(
    name: String,
    artist: String,
    artworkUri: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        TrackArtwork(
            artworkUri,
            null,
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadiusDp = 10,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (artist.isNotBlank() && artist != "<unknown>") {
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp),
    ) {
        SearchGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Songs, artists, albums",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search library" },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Text(
                    text = "✕",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { contentDescription = "Clear library search" },
                )
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onOpenAccount: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        if (showBack) {
            IconButton(onClick = onBack) {
                Text(
                    text = "‹",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onOpenAccount != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenAccount)
                    .semantics { contentDescription = "Account" },
                contentAlignment = Alignment.Center,
            ) {
                GearGlyph(color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun LibraryGroupRow(
    label: String,
    count: Int? = null,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Box(
            modifier = Modifier.width(36.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            icon(MaterialTheme.colorScheme.onSurface)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        ChevronRightGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LibraryDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        modifier = Modifier.padding(start = 52.dp),
    )
}

@Composable
private fun GroupEntryRow(
    title: String,
    subtitle: String,
    artworkUri: String?,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        TrackArtwork(artworkUri, null, Modifier.size(52.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ChevronRightGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LibraryTrackRow(
    track: Track,
    queue: List<Track>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    playlists: List<app.sonora.music.playback.Playlist> = emptyList(),
    onAddToPlaylist: (Track, String) -> Unit = { _, _ -> },
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDownloadTrack: (Track) -> Unit = {},
    onRemoveDownload: (Track) -> Unit = {},
    onRemoveFromPlaylist: ((Track) -> Unit)? = null,
) {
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
        leadingContent = { TrackArtwork(track.artworkUri, null, Modifier.size(56.dp)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TrackOverflowMenu(
                    track = track,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    playlists = playlists,
                    onAddToPlaylist = onAddToPlaylist,
                    onRemoveFromPlaylist = onRemoveFromPlaylist,
                    downloadedIds = downloadedIds,
                    downloadingIds = downloadingIds,
                    onDownload = onDownloadTrack,
                    onRemoveDownload = onRemoveDownload,
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlayTrack(track, queue) },
    )
}

private fun LazyListScope.remoteListContent(
    state: RemoteListState,
    emptyText: String,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    itemContent: @Composable (RemoteLibraryItem) -> Unit,
) {
    item(key = "remote-refresh") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onRefresh,
                enabled = !state.isLoading && !state.isLoadingMore,
            ) { Text("Refresh") }
        }
    }
    if (state.isLoading && state.items.isEmpty()) {
        item(key = "remote-loading") { LoadingTrackRows(count = 5) }
    }
    val error = state.errorMessage
    if (error != null && state.items.isEmpty()) {
        item(key = "remote-error") {
            ErrorRow(
                message = error,
                onRetry = if (state.errorFromLoadMore) onLoadMore else onRefresh,
            )
        }
    }
    if (!state.isLoading && state.items.isEmpty() && error == null && state.hasLoaded) {
        item(key = "remote-empty") {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
    }
    items(state.items, key = { item -> "${item.kind}:${item.id}" }) { item ->
        Box(modifier = feedItemEnter()) { itemContent(item) }
    }
    if (error != null && state.items.isNotEmpty()) {
        item(key = "remote-more-error") {
            ErrorRow(
                message = error,
                onRetry = if (state.errorFromLoadMore) onLoadMore else onRefresh,
            )
        }
    }
    if (state.nextContinuation != null && state.items.isNotEmpty()) {
        item(key = "remote-more") {
            RemoteLoadMoreRow(isLoading = state.isLoadingMore, onClick = onLoadMore)
        }
    }
}

private fun LazyListScope.remotePlaylistDetailContent(
    detail: RemotePlaylistState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
) {
    if (detail.browseId == null) {
        item(key = "remote-detail-none") {
            Text(
                text = "Open a playlist or album to see its songs.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
        return
    }
    item(key = "remote-detail-refresh") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onRefresh,
                enabled = !detail.isLoading && !detail.isLoadingMore,
            ) { Text("Refresh") }
        }
    }
    val songs = detail.items.filter { it.kind == RemoteItemKind.SONG }.mapNotNull { it.toTrack() }
    val error = detail.errorMessage
    if (detail.isLoading && detail.items.isEmpty()) {
        item(key = "remote-detail-loading") { LoadingTrackRows(count = 6) }
    }
    if (error != null && detail.items.isEmpty()) {
        item(key = "remote-detail-error") {
            ErrorRow(
                message = error,
                onRetry = if (detail.errorFromLoadMore) onLoadMore else onRefresh,
            )
        }
    }
    if (!detail.isLoading && detail.pagesLoaded > 0 && detail.items.isEmpty() && error == null) {
        item(key = "remote-detail-empty") {
            Text(
                text = "No songs here.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
    }
    items(songs, key = { track -> track.id }) { track ->
        Box(modifier = feedItemEnter()) {
            RemoteTrackRow(track = track, onClick = { onPlayTrack(track, songs) })
        }
    }
    if (error != null && detail.items.isNotEmpty()) {
        item(key = "remote-detail-more-error") {
            ErrorRow(
                message = error,
                onRetry = if (detail.errorFromLoadMore) onLoadMore else onRefresh,
            )
        }
    }
    if (detail.nextContinuation != null && detail.items.isNotEmpty()) {
        item(key = "remote-detail-more") {
            RemoteLoadMoreRow(isLoading = detail.isLoadingMore, onClick = onLoadMore)
        }
    }
}

@Composable
private fun RemoteReadOnlyRow(
    title: String,
    subtitle: String,
    artworkUri: String?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        TrackArtwork(artworkUri, null, Modifier.size(52.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RemoteTrackRow(
    track: Track,
    onClick: () -> Unit,
) {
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
                text = listOfNotNull(track.artist, track.album).joinToString(" • "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = { TrackArtwork(track.artworkUri, null, Modifier.size(56.dp)) },
        trailingContent = {
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    )
}

@Composable
private fun RemoteLoadMoreRow(
    isLoading: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onClick, enabled = !isLoading) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (isLoading) "Loading…" else "Load more")
        }
    }
}
