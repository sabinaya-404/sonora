package app.sonora.music.account

import app.sonora.account.AccountSession
import app.sonora.account.RemoteHomeSection
import app.sonora.account.RemoteItemKind
import app.sonora.account.RemoteLibraryItem
import app.sonora.model.Track
import app.sonora.music.playback.HomeSection
import app.sonora.music.playback.HomeSectionLayout

data class RemoteListState(
    val items: List<RemoteLibraryItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasLoaded: Boolean = false,
    val nextContinuation: String? = null,
    val pagesLoaded: Int = 0,
    val errorMessage: String? = null,
    val errorFromLoadMore: Boolean = false,
)

data class RemotePlaylistState(
    val browseId: String? = null,
    val title: String = "",
    val thumbnailUrl: String? = null,
    val items: List<RemoteLibraryItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val nextContinuation: String? = null,
    val pagesLoaded: Int = 0,
    val errorMessage: String? = null,
    val errorFromLoadMore: Boolean = false,
)

data class AccountHomeState(
    val sections: List<RemoteHomeSection> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
)

data class AccountUiState(
    val session: AccountSession? = null,
    val isConnecting: Boolean = false,
    val connectErrorMessage: String? = null,
    val needsReconnect: Boolean = false,
    val connectSuccessCount: Int = 0,
    val home: AccountHomeState = AccountHomeState(),
    val playlists: RemoteListState = RemoteListState(),
    val likedSongs: RemoteListState = RemoteListState(),
    val artists: RemoteListState = RemoteListState(),
    val albums: RemoteListState = RemoteListState(),
    val playlistDetail: RemotePlaylistState = RemotePlaylistState(),
)

/** Maps a remote playlist song onto the player's existing `yt:` track pipeline. */
internal fun RemoteLibraryItem.toTrack(): Track? {
    if (kind != RemoteItemKind.SONG || id.isBlank()) return null
    return Track(
        id = "yt:$id",
        title = title.ifBlank { "Untitled" },
        artist = artists.joinToString(", ").ifBlank { "Unknown artist" },
        album = album?.takeIf(String::isNotBlank),
        artworkUri = thumbnailUrl,
        durationMs = (durationSeconds ?: 0).coerceAtLeast(0) * 1000L,
    )
}

/** Maps a remote Home shelf to the player UI's song shelves, dropping shelves with no songs. */
internal fun RemoteHomeSection.toHomeSection(): HomeSection? {
    val tracks = items.mapNotNull { it.toTrack() }
    if (tracks.isEmpty()) return null
    return HomeSection(
        title = title,
        tracks = tracks,
        layout = HomeSectionLayout.CARDS,
    )
}
