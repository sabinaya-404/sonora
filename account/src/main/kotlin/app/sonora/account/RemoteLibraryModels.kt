package app.sonora.account

enum class RemoteItemKind {
    PLAYLIST,
    ALBUM,
    ARTIST,
    SONG,
    OTHER,
}

/** One entry from an authenticated YouTube Music library or playlist page. */
data class RemoteLibraryItem(
    val kind: RemoteItemKind,
    /** Unprefixed playlist id, video id for songs, or browse id for albums and artists. */
    val id: String,
    /** Browse id as returned by YouTube Music, for opening a detail page. */
    val browseId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val artists: List<String> = emptyList(),
    val album: String? = null,
    val durationSeconds: Int? = null,
)

/** Parsed subset of an authenticated browse response. */
data class RemotePage(
    val title: String? = null,
    val thumbnailUrl: String? = null,
    val items: List<RemoteLibraryItem> = emptyList(),
    val continuation: String? = null,
)

/** One titled shelf from an authenticated Home response. */
data class RemoteHomeSection(
    val title: String,
    val items: List<RemoteLibraryItem> = emptyList(),
    /** Token to load more items into this shelf, if the shelf offers pagination. */
    val continuation: String? = null,
)

/** Cursor for the next Home page. [visitorData] is pinned from the response that issued the token. */
data class HomeContinuation(
    val token: String,
    val visitorData: String? = null,
)

/** One page of authenticated Home: shelves in server order plus the next-page cursor. */
data class RemoteHomePage(
    val sections: List<RemoteHomeSection> = emptyList(),
    val continuation: HomeContinuation? = null,
)

/** Library browse ids and playlist id rules shared by the account library UI and tests. */
object RemoteLibrary {
    const val HOME_BROWSE_ID = "FEmusic_home"
    const val LIKED_PLAYLISTS_BROWSE_ID = "FEmusic_liked_playlists"
    const val LIKED_SONGS_BROWSE_ID = "VLLM"
    const val SUBSCRIBED_ARTISTS_BROWSE_ID = "FEmusic_library_corpus_artists"
    const val SUBSCRIBED_ALBUMS_BROWSE_ID = "FEmusic_liked_albums"

    private val AUTO_PLAYLIST_IDS = setOf("LM", "VLLM", "RDPN", "VLRDPN", "SE", "VLSE")

    fun isAutoPlaylistId(id: String): Boolean =
        id in AUTO_PLAYLIST_IDS || id.removePrefix("VL") in AUTO_PLAYLIST_IDS

    /**
     * Keeps real account playlists for display and drops system auto-generated mixes
     * such as Liked Music and the on-the-fly Radio/Shuffle lists.
     */
    fun visiblePlaylists(items: List<RemoteLibraryItem>): List<RemoteLibraryItem> =
        items.filter { item ->
            item.kind == RemoteItemKind.PLAYLIST &&
                item.id.isNotBlank() &&
                !isAutoPlaylistId(item.id) &&
                !(item.browseId?.let(::isAutoPlaylistId) ?: false)
        }

    /** Browse id to open a playlist detail page. */
    fun playlistBrowseId(item: RemoteLibraryItem): String {
        val raw = item.browseId?.takeIf(String::isNotBlank) ?: item.id
        return if (raw.startsWith("VL")) raw else "VL$raw"
    }
}
