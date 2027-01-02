package com.suna.player.online

import com.suna.player.data.StreamResult
import com.suna.player.data.youtubeResult
import org.json.JSONArray
import org.json.JSONObject

private val countPattern = Regex("""([\d,]+) (?:song|track|video)s?\b""")
private val clockPattern = Regex("""\d{1,3}(?::\d{2}){1,2}""")
internal fun musicSeconds(value: String): Long? {
    if (value.length > 9 || !clockPattern.matches(value)) return null
    val parts = value.split(':').map(String::toLong)
    if (parts.drop(1).any { it >= 60 }) return null
    return parts.fold(0L) { acc, part -> acc * 60 + part }.takeIf { it in 1..604_800 }
}

private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it) }
}

private fun JSONObject.str(key: String) = opt(key) as? String ?: ""
private fun JSONObject.text(key: String): String {
    val node = optJSONObject(key) ?: return ""
    return node.str("simpleText").ifEmpty {
        node.optJSONArray("runs").objects().joinToString("") { it.str("text") }
    }.trim().take(512)
}

// Only look for known presentation nodes. Never follow navigation URLs or action commands.
private fun JSONObject.nodes(key: String, max: Int = 1): List<JSONObject> {
    val found = ArrayList<JSONObject>()
    fun visit(value: Any?, depth: Int) {
        if (depth > 32 || found.size >= max) return
        when (value) {
            is JSONObject -> {
                value.optJSONObject(key)?.let { found.add(it); return }
                val keys = value.keys()
                while (keys.hasNext() && found.size < max) visit(value.opt(keys.next()), depth + 1)
            }
            is JSONArray -> for (i in 0 until value.length()) {
                if (found.size >= max) break
                visit(value.opt(i), depth + 1)
            }
        }
    }
    visit(this, 0)
    return found
}

private fun JSONObject.firstNode(key: String) = nodes(key).firstOrNull()
private fun JSONObject.byline() = firstNode("musicResponsiveHeaderRenderer")
private fun JSONObject.endpoint() = optJSONObject("navigationEndpoint")
    ?.optJSONObject("browseEndpoint")?.str("browseId").orEmpty()

private fun JSONObject.channel() = nodes("browseEndpoint", 12).firstNotNullOfOrNull { endpoint ->
    endpoint.str("browseId").takeIf(channelId::matches)
}

private fun JSONObject.columns(): List<String> =
    optJSONArray("flexColumns").objects().map {
        it.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.text("text").orEmpty()
    } + optJSONArray("fixedColumns").objects().map {
        it.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.text("text").orEmpty()
    }

private fun JSONObject.squareCover(): String? {
    val thumbnail = optJSONObject("thumbnail") ?: return null
    val source = thumbnail.firstNode("musicThumbnailRenderer")?.optJSONObject("thumbnail") ?: thumbnail
    return source.optJSONArray("thumbnails").objects().firstNotNullOfOrNull { image ->
        if (image.optInt("width") == image.optInt("height")) squareCoverKey(image.str("url")) else null
    }
}

private fun JSONObject.musicRow(defaultArtist: String, defaultAlbum: String, cover: String? = null): StreamResult? {
    if (str("musicItemRendererDisplayPolicy").endsWith("GREY_OUT") || has("unplayableText")) return null
    val id = optJSONObject("playlistItemData")?.str("videoId")?.ifEmpty { null }
        ?: optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")?.str("videoId") ?: return null
    val cols = columns()
    val words = cols.drop(1).flatMap { it.split('•') }.map(String::trim)
    val seconds = words.asReversed().firstNotNullOfOrNull(::musicSeconds) ?: return null
    val artist = words.firstOrNull().orEmpty().ifBlank { defaultArtist }
    val album = words.getOrNull(1)?.takeUnless {
        musicSeconds(it) != null || it.endsWith(" views") || it.endsWith(" plays")
    }.orEmpty().ifBlank { defaultAlbum }
    return youtubeResult(id, cols.firstOrNull().orEmpty(), artist, album, seconds, channel(), squareCover() ?: cover)
}

private fun JSONObject.collection(scope: Scope): OnlineMix? {
    val fields = columns()
    val title = fields.firstOrNull()?.takeIf(String::isNotBlank)?.take(200) ?: return null
    val id = endpoint()
    val artist = scope == Scope.Artists
    if (artist && !channelId.matches(id) || !artist && !collectionId.matches(id)) return null
    val info = fields.getOrNull(1).orEmpty()
    return OnlineMix(id, title, info.take(160), 0, album = scope == Scope.Albums, artist = artist)
}

private fun JSONObject.panelSong(): StreamResult? {
    if (has("unplayableText") || has("playabilityStatus") &&
        optJSONObject("playabilityStatus")?.str("status") != "OK") return null
    val artist = text("shortBylineText")
    val credits = text("longBylineText").split('•').map(String::trim)
    return youtubeResult(str("videoId"), text("title"), artist.ifBlank { credits.first() },
        credits.getOrNull(1).orEmpty(), musicSeconds(text("lengthText")) ?: return null, channel(), squareCover())
}

internal fun musicQueue(json: JSONObject): List<StreamResult> =
    json.nodes("playlistPanelVideoRenderer", MIX_LIMIT).mapNotNull { it.panelSong() }.distinctBy { it.item.uri }

internal fun musicSongsPage(json: JSONObject, scope: Scope): OnlinePage {
    val shelf = json.firstNode("musicShelfRenderer") ?: json.firstNode("musicShelfContinuation")
        ?: json.firstNode("appendContinuationItemsAction") ?: return OnlinePage()
    val contents = (shelf.optJSONArray("contents") ?: shelf.optJSONArray("continuationItems")).objects()
    val token = (shelf.optJSONArray("continuations").objects().firstOrNull()
        ?.optJSONObject("nextContinuationData")?.str("continuation")
        ?: contents.lastOrNull()?.optJSONObject("continuationItemRenderer")?.firstNode("continuationCommand")?.str("token"))
        ?.takeIf { it.length in 1..4096 }
    // Cursors advance by a whole shelf. Keep the extra rows when a service returns more
    // songs than the 24 initially displayed in Discover.
    val rows = contents.asSequence().mapNotNull { it.optJSONObject("musicResponsiveListItemRenderer") }
        .take(MIX_LIMIT).toList()
    val result = if (scope == Scope.Songs || scope == Scope.Videos) {
        OnlinePage(songs = rows.mapNotNull { it.musicRow("", "") }.distinctBy { it.item.uri })
    } else OnlinePage(lists = rows.mapNotNull { it.collection(scope) }.distinctBy { it.id })
    return result.copy(more = token != null, continuation = token)
}

internal fun musicListPage(json: JSONObject, id: String): OnlinePage {
    val shelf = json.firstNode("musicPlaylistShelfRenderer") ?: json.firstNode("musicShelfRenderer")
        ?: throw CatalogError(404)
    val title = json.byline() ?: throw CatalogError(404)
    val name = title.text("title").take(200).ifBlank { throw CatalogError(404) }
    val rows = shelf.optJSONArray("contents").objects()
        .mapNotNull { it.optJSONObject("musicResponsiveListItemRenderer") }
    val total = countPattern.find(title.text("secondSubtitle"))?.groupValues?.get(1)
        ?.replace(",", "")?.toIntOrNull() ?: rows.size
    val album = id.startsWith("MPRE")
    val author = title.text("straplineTextOne").take(160)
    val cover = if (album) title.squareCover() else null
    val songs = rows.take(MIX_LIMIT).mapNotNull { it.musicRow(author, if (album) name else "", cover) }
        .distinctBy { it.item.uri }
    return OnlinePage(songs, selected = OnlineMix(id, name, author, maxOf(total, rows.size), album))
}

internal fun topSongsId(json: JSONObject): String? =
    json.firstNode("musicShelfRenderer")?.optJSONObject("bottomEndpoint")
        ?.optJSONObject("browseEndpoint")?.str("browseId")?.takeIf(collectionId::matches)

internal fun artistTrackIds(json: JSONObject): List<String> =
    json.firstNode("musicShelfRenderer")?.optJSONArray("contents").objects()
        .mapNotNull { it.optJSONObject("musicResponsiveListItemRenderer")
            ?.optJSONObject("playlistItemData")?.str("videoId")?.takeIf(com.suna.player.data.videoIdPattern::matches) }
        .distinct().take(RESULT_LIMIT)

internal fun chartId(json: JSONObject, daily: Boolean): String? =
    json.nodes("musicTwoRowItemRenderer", 32).firstOrNull {
        val name = it.text("title")
        name.contains("Global", ignoreCase = true) && name.startsWith("Daily", ignoreCase = true) == daily &&
            collectionId.matches(it.endpoint())
    }?.endpoint()
