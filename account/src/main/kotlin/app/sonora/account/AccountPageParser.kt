package app.sonora.account

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Adapted from InnerTubeX (https://github.com/MetrolistGroup/innertubex), v0.14.0,
 * commonMain/kotlin/com/metrolist/innertubex/pages/PageParser.kt (GPL-3.0).
 * Modified for Sonora: trimmed to read-only library and playlist parsing that emits
 * [RemoteLibraryItem] instead of InnerTubeX page models, so one raw response can be
 * checked for sign-out markers before parsing.
 */
object AccountPageParser {
    private val SHELVES =
        setOf(
            "musicCarouselShelfRenderer",
            "musicImmersiveCarouselShelfRenderer",
            "musicShelfRenderer",
            "musicPlaylistShelfRenderer",
            "gridRenderer",
            "musicShelfContinuation",
            "musicPlaylistShelfContinuation",
            "gridContinuation",
        )

    private val LIST_SHELVES =
        setOf(
            "musicPlaylistShelfRenderer",
            "musicShelfRenderer",
            "musicPlaylistShelfContinuation",
            "musicShelfContinuation",
        )

    private val HEADERS =
        setOf(
            "musicImmersiveHeaderRenderer",
            "musicVisualHeaderRenderer",
            "musicDetailHeaderRenderer",
            "musicResponsiveHeaderRenderer",
            "musicHeaderRenderer",
        )

    private val SKIPPED_KEYS =
        setOf("responseContext", "frameworkUpdates", "microformat", "menu", "trackingParams")

    private const val SEPARATOR_TEXT = "\u2022"
    private val YEAR = Regex("\\d{4}")
    private val CLOCK = Regex("\\d{1,3}(?::\\d{2}){1,2}")
    private val PLAYLIST_PREFIXES = listOf("VL", "PL", "RD", "OLAK5uy_")

    /**
     * Parses an authenticated Home response (first page or a continuation page) into
     * titled shelves in response order, plus the cursor for the next page.
     * Non-shelf sections such as the tastebuilder prompt are skipped.
     */
    fun parseHomePage(root: JsonObject): RemoteHomePage {
        val sections = mutableListOf<RemoteHomeSection>()
        val containers = root.findObjects(setOf("sectionListRenderer", "sectionListContinuation"))
        for ((_, container) in containers) {
            val contents = container["contents"].arr() ?: continue
            for (element in contents) {
                val raw = element.obj() ?: continue
                val renderer =
                    raw.entries.firstNotNullOfOrNull { (key, value) ->
                        value.obj()?.takeIf { key in SHELVES }
                    } ?: continue
                val title = homeSectionTitle(renderer) ?: continue
                val items = shelfContents(renderer)?.mapNotNull { item(it.obj()) }.orEmpty()
                if (items.isNotEmpty()) {
                    sections += RemoteHomeSection(
                        title = title,
                        items = items,
                        continuation = continuationIn(renderer),
                    )
                }
            }
        }
        val token =
            containers.firstNotNullOfOrNull { (_, container) -> continuationIn(container) }
                ?: appendedContinuation(root)
        val visitorData =
            root.o("responseContext")?.s("visitorData")?.takeIf(String::isNotBlank)
        return RemoteHomePage(
            sections = sections,
            continuation = token?.let { HomeContinuation(token = it, visitorData = visitorData) },
        )
    }

    private fun homeSectionTitle(renderer: JsonObject): String? {
        val headerRenderer =
            renderer["header"].obj()?.entries?.firstNotNullOfOrNull { (_, value) -> value.obj() }
        return (headerRenderer?.get("title") ?: renderer["title"]).text()?.takeIf(String::isNotBlank)
    }

    /**
     * Parses a library page such as liked playlists, subscribed artists, or liked albums.
     * When [skipFirstItem] is set, the first raw item of the page's main shelf is dropped,
     * which removes the "New playlist" card on the first liked-playlists page.
     */
    fun parseLibraryPage(
        root: JsonObject,
        skipFirstItem: Boolean = false,
    ): RemotePage {
        val shelves = shelves(root)
        val items = mutableListOf<RemoteLibraryItem>()
        var skipPending = skipFirstItem
        if (shelves.isNotEmpty()) {
            for ((_, renderer) in shelves) {
                val contents = shelfContents(renderer) ?: continue
                val start =
                    if (skipPending && contents.isNotEmpty()) {
                        skipPending = false
                        1
                    } else {
                        0
                    }
                contents.drop(start).mapNotNullTo(items) { element -> item(element.obj()) }
            }
        } else {
            val contents = appendedItems(root)
            if (contents != null) {
                val start = if (skipPending && contents.isNotEmpty()) 1 else 0
                contents.drop(start).mapNotNullTo(items) { element -> item(element.obj()) }
                return RemotePage(
                    title = header(root)?.get("title").text(),
                    thumbnailUrl = thumbnailOf(header(root)),
                    items = items,
                    continuation = continuationAtEnd(contents) ?: appendedContinuation(root),
                )
            }
        }
        return RemotePage(
            title = header(root)?.get("title").text(),
            thumbnailUrl = thumbnailOf(header(root)),
            items = items,
            continuation = pageContinuation(root, shelves),
        )
    }

    /** Parses a playlist detail page or one of its continuation responses. */
    fun parsePlaylistPage(root: JsonObject): RemotePage {
        val shelves = shelves(root).filter { (key, _) -> key in LIST_SHELVES }
        val items = mutableListOf<RemoteLibraryItem>()
        for ((_, renderer) in shelves) {
            shelfContents(renderer)?.mapNotNullTo(items) { element -> item(element.obj()) }
        }
        var continuation = pageContinuation(root, shelves)
        if (shelves.isEmpty()) {
            appendedItems(root)?.let { contents ->
                contents.mapNotNullTo(items) { element -> item(element.obj()) }
                continuation = continuationAtEnd(contents) ?: appendedContinuation(root)
            }
        }
        val pageHeader = header(root)
        return RemotePage(
            title = pageHeader?.get("title").text(),
            thumbnailUrl = thumbnailOf(pageHeader),
            items = items,
            continuation = continuation,
        )
    }

    private fun shelves(root: JsonElement): List<Pair<String, JsonObject>> = root.findObjects(SHELVES, SKIPPED_KEYS)

    private fun shelfContents(renderer: JsonObject): JsonArray? = (renderer["contents"] ?: renderer["items"]).arr()

    private fun appendedItems(root: JsonObject): JsonArray? =
        listOf("onResponseReceivedActions", "onResponseReceivedEndpoints")
            .asSequence()
            .flatMap { key -> root[key].arr().orEmpty().asSequence() }
            .mapNotNull { element ->
                val action = element.obj() ?: return@mapNotNull null
                val command =
                    action.o("appendContinuationItemsAction")
                        ?: action.o("reloadContinuationItemsCommand")
                        ?: return@mapNotNull null
                command["continuationItems"].arr()
            }.firstOrNull()

    private fun appendedContinuation(root: JsonObject): String? {
        val actions = root["onResponseReceivedActions"].arr().orEmpty() + root["onResponseReceivedEndpoints"].arr().orEmpty()
        return actions.firstNotNullOfOrNull { element ->
            val command = element.obj()?.let { it.o("appendContinuationItemsAction") ?: it.o("reloadContinuationItemsCommand") }
            continuationAtEnd(command?.get("continuationItems").arr())
        }
    }

    private fun pageContinuation(
        root: JsonObject,
        shelves: List<Pair<String, JsonObject>>,
    ): String? {
        for ((_, renderer) in shelves) {
            continuationIn(renderer)?.let { return it }
        }
        return appendedContinuation(root) ?: trailingToken(root)
    }

    private fun continuationIn(container: JsonObject?): String? {
        container ?: return null
        container["continuations"].arr()?.forEach { entry ->
            val data = entry.o("nextContinuationData") ?: entry.o("nextRadioContinuationData")
            val token = data.s("continuation")?.takeIf(String::isNotBlank)
            if (token != null) return token
        }
        return continuationAtEnd((container["contents"] ?: container["items"]).arr())
    }

    private fun continuationAtEnd(items: JsonArray?): String? =
        items
            ?.lastOrNull()
            ?.obj()
            ?.o("continuationItemRenderer")
            ?.findString("token")
            ?.takeIf(String::isNotBlank)

    private fun trailingToken(root: JsonObject): String? {
        val actions = root["onResponseReceivedActions"].arr().orEmpty() + root["onResponseReceivedEndpoints"].arr().orEmpty()
        return actions.firstNotNullOfOrNull { element ->
            val command = element.obj()?.let { it.o("appendContinuationItemsAction") ?: it.o("reloadContinuationItemsCommand") }
            continuationAtEnd(command?.get("continuationItems").arr())
        }
    }

    private fun item(raw: JsonObject?): RemoteLibraryItem? {
        raw ?: return null
        val renderer = raw.o("musicResponsiveListItemRenderer") ?: raw.o("musicTwoRowItemRenderer") ?: return null
        return listItem(renderer)
    }

    private fun listItem(renderer: JsonObject): RemoteLibraryItem? {
        val columns =
            renderer["flexColumns"]
                .arr()
                ?.map { it.obj()?.o("musicResponsiveListItemFlexColumnRenderer")?.get("text") }
                .orEmpty()
        val titleElement = columns.firstOrNull() ?: renderer["title"]
        val title = titleElement.text() ?: return null
        val titleEndpoint = titleElement.runs().firstOrNull()?.o("navigationEndpoint")
        val endpoint = renderer.o("navigationEndpoint") ?: renderer.o("onTap") ?: titleEndpoint
        val playEndpoint = (renderer["overlay"] ?: renderer["thumbnailOverlay"]).findObject("playNavigationEndpoint")
        val metadataRuns =
            if (columns.size > 1) {
                columns.drop(1).flatMapIndexed { index, column ->
                    (if (index > 0) listOf(SEPARATOR) else emptyList()) + column.runs()
                }
            } else {
                renderer["longBylineText"].runs()
                    .ifEmpty { renderer["shortBylineText"].runs() }
                    .ifEmpty { renderer["subtitle"].runs() }
            }
        val thumbnail = thumbnailOf(renderer)
        val browseId = endpoint.browseId()
        val pageType = endpoint.pageType()
        val videoId =
            renderer.s("videoId")
                ?: renderer.o("playlistItemData").s("videoId")
                ?: endpoint.watch().s("videoId")
                ?: titleEndpoint.watch().s("videoId")
                ?: playEndpoint.watch().s("videoId")
        val meta = metadata(metadataRuns, artistFallback = columns.isNotEmpty())
        val subtitle = metadataRuns.joinToString("") { it.s("text").orEmpty() }.trim().takeIf(String::isNotBlank)
        val duration =
            renderer["lengthText"].text()?.let(::parseClock)
                ?: meta.duration
                ?: fixedColumnDuration(renderer)

        if (videoId != null && !browseId.isAlbum(pageType)) {
            return RemoteLibraryItem(
                kind = RemoteItemKind.SONG,
                id = videoId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnail,
                artists = meta.artists,
                album = meta.album?.name,
                durationSeconds = duration,
            )
        }

        browseId ?: return null
        return when {
            browseId.isArtist(pageType) -> {
                RemoteLibraryItem(
                    kind = RemoteItemKind.ARTIST,
                    id = browseId,
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumbnail,
                )
            }

            browseId.isAlbum(pageType) -> {
                RemoteLibraryItem(
                    kind = RemoteItemKind.ALBUM,
                    id = browseId,
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumbnail,
                    artists = meta.artists,
                )
            }

            browseId.isPlaylist(pageType) -> {
                RemoteLibraryItem(
                    kind = RemoteItemKind.PLAYLIST,
                    id = browseId.removePrefix("VL"),
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumbnail,
                )
            }

            else -> {
                RemoteLibraryItem(
                    kind = RemoteItemKind.OTHER,
                    id = browseId,
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumbnail,
                )
            }
        }
    }

    private class Metadata(
        val artists: List<String>,
        val album: AlbumRef?,
        val duration: Int?,
    )

    private data class AlbumRef(
        val name: String,
        val id: String,
    )

    // "Artist \u2022 Album \u2022 2020 \u2022 3:45". Plain text is never matched against words, since it's localized.
    private fun metadata(
        runs: List<JsonObject>,
        artistFallback: Boolean = false,
    ): Metadata {
        val artists = mutableListOf<String>()
        var album: AlbumRef? = null
        var duration: Int? = null
        val unlinked = mutableListOf<String>()
        for (part in splitBySeparator(runs)) {
            var linked = false
            for (run in part) {
                val endpoint = run.o("navigationEndpoint") ?: continue
                val id = endpoint.browseId() ?: continue
                val name = run.s("text")?.trim()?.takeIf(String::isNotEmpty) ?: continue
                val pageType = endpoint.pageType()
                when {
                    id.isAlbum(pageType) -> {
                        album = AlbumRef(name, id)
                        linked = true
                    }

                    id.isArtist(pageType) -> {
                        artists += name
                        linked = true
                    }
                }
            }
            if (linked) continue
            val text = part.joinToString("") { it.s("text").orEmpty() }.trim()
            when {
                text.isEmpty() -> Unit
                parseClock(text) != null -> duration = duration ?: parseClock(text)
                YEAR.matches(text) -> Unit
                else -> unlinked += text
            }
        }
        if (artistFallback && artists.isEmpty()) unlinked.firstOrNull()?.let { artists += it }
        return Metadata(artists, album, duration)
    }

    private fun splitBySeparator(runs: List<JsonObject>): List<List<JsonObject>> {
        val parts = mutableListOf(mutableListOf<JsonObject>())
        for (run in runs) {
            if (run.s("text")?.trim() == SEPARATOR_TEXT) parts += mutableListOf<JsonObject>() else parts.last() += run
        }
        return parts
    }

    private fun fixedColumnDuration(renderer: JsonObject): Int? =
        renderer["fixedColumns"]
            .arr()
            ?.firstOrNull()
            .o("musicResponsiveListItemFixedColumnRenderer")
            ?.get("text")
            .text()
            ?.let(::parseClock)

    private fun String?.isAlbum(pageType: String?): Boolean =
        pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
            pageType == "MUSIC_PAGE_TYPE_AUDIOBOOK" ||
            (pageType == null && this != null && (startsWith("MPREb") || startsWith("FEmusic_release_detail")))

    private fun String.isArtist(pageType: String?): Boolean =
        pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
            pageType == "MUSIC_PAGE_TYPE_LIBRARY_ARTIST" ||
            pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
            (pageType == null && startsWith("UC"))

    private fun String.isPlaylist(pageType: String?): Boolean =
        pageType == "MUSIC_PAGE_TYPE_PLAYLIST" ||
            (pageType == null && PLAYLIST_PREFIXES.any { startsWith(it) })

    internal fun parseClock(text: String): Int? {
        val trimmed = text.trim()
        if (!CLOCK.matches(trimmed)) return null
        return trimmed.split(':').fold(0) { total, part -> total * 60 + part.toInt() }
    }

    private fun header(root: JsonObject): JsonObject? = root.findObject(HEADERS)

    private fun thumbnailOf(renderer: JsonObject?): String? =
        (renderer?.get("thumbnail") ?: renderer?.get("thumbnailRenderer") ?: renderer?.get("foregroundThumbnail"))
            .findElement("thumbnails")
            .arr()
            ?.lastOrNull()
            ?.obj()
            ?.s("url")
            ?.takeIf(String::isNotBlank)

    private val SEPARATOR = JsonObject(mapOf("text" to JsonPrimitive(" $SEPARATOR_TEXT ")))

    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject

    private fun JsonElement?.arr(): JsonArray? = this as? JsonArray

    private fun JsonElement?.o(key: String): JsonObject? = obj()?.get(key).obj()

    private fun JsonElement?.s(key: String): String? = (obj()?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonElement?.runs(): List<JsonObject> =
        obj()
            ?.get("runs")
            .arr()
            ?.mapNotNull { it.obj() }
            .orEmpty()

    private fun JsonElement?.text(): String? {
        val element = obj() ?: return null
        element.s("simpleText")?.let { return it.takeIf(String::isNotBlank) }
        return element["runs"].arr()?.joinToString("") { it.s("text").orEmpty() }?.takeIf(String::isNotBlank)
    }

    private fun JsonObject?.watch(): JsonObject? = o("watchEndpoint")

    private fun JsonObject?.browseId(): String? = o("browseEndpoint").s("browseId")

    private fun JsonObject?.pageType(): String? = o("browseEndpoint").findString("pageType")

    private fun JsonElement?.findElement(key: String): JsonElement? = findElement { it[key] }

    private fun JsonElement?.findObject(key: String): JsonObject? = findElement { it.o(key) }.obj()

    private fun JsonElement?.findObject(keys: Set<String>): JsonObject? =
        findElement { obj -> obj.entries.firstNotNullOfOrNull { (key, value) -> value.obj()?.takeIf { key in keys } } }.obj()

    private fun JsonElement?.findElement(match: (JsonObject) -> JsonElement?): JsonElement? =
        when (this) {
            is JsonObject -> match(this) ?: values.firstNotNullOfOrNull { it.findElement(match) }
            is JsonArray -> firstNotNullOfOrNull { it.findElement(match) }
            else -> null
        }

    private fun JsonElement?.findObjects(
        keys: Set<String>,
        skipped: Set<String> = emptySet(),
    ): List<Pair<String, JsonObject>> =
        buildList {
            fun walk(element: JsonElement?) {
                when (element) {
                    is JsonObject -> {
                        for ((key, value) in element) {
                            if (key in skipped) continue
                            if (key in keys && value is JsonObject) add(key to value) else walk(value)
                        }
                    }

                    is JsonArray -> element.forEach(::walk)
                    else -> Unit
                }
            }
            walk(this@findObjects)
        }

    private fun JsonElement?.findString(
        key: String,
        accept: (String) -> Boolean = { true },
    ): String? =
        (
            findElement {
                (it[key] as? JsonPrimitive)?.takeIf { value -> value.isString && accept(value.content) }
            } as? JsonPrimitive
        )?.content
}
