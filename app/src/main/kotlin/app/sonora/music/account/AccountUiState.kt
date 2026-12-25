package app.sonora.music.account

import app.sonora.account.AccountSession
import app.sonora.account.HomeContinuation
import app.sonora.account.RemoteHomePage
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
    val continuation: HomeContinuation? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasLoaded: Boolean = false,
    val pagesLoaded: Int = 0,
    val errorMessage: String? = null,
    val errorFromLoadMore: Boolean = false,
)

internal fun AccountHomeState.withFirstPage(page: RemoteHomePage): AccountHomeState =
    AccountHomeState(
        sections = page.sections,
        continuation = page.continuation?.takeIf { it.token.isNotBlank() },
        isLoading = false,
        hasLoaded = true,
        pagesLoaded = 1,
    )

internal fun AccountHomeState.appendPage(
    cursor: HomeContinuation,
    page: RemoteHomePage,
): AccountHomeState =
    if (continuation != cursor) {
        copy(isLoadingMore = false)
    } else {
        copy(
            sections = sections + page.sections,
            continuation =
                page.continuation?.takeIf { it.token.isNotBlank() && it.token != cursor.token },
            isLoadingMore = false,
            pagesLoaded = pagesLoaded + 1,
            errorMessage = null,
            errorFromLoadMore = false,
        )
    }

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

/** Maps a remote Home shelf to the player UI, preserving every item (songs and collections) in order. */
internal fun RemoteHomeSection.toHomeSection(): HomeSection? {
    if (items.isEmpty()) return null
    return HomeSection(
        title = title,
        tracks = items.mapNotNull { it.toTrack() },
        layout = HomeSectionLayout.CARDS,
        remoteItems = items,
    )
}
