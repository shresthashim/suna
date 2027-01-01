package com.suna.player.data

/**
 * A provider track has a stable identity, separate from both Android content grants and
 * short-lived CDN links. Search results are transient until the listener uses a track.
 */
internal const val AUDIUS = "audius"
internal const val YOUTUBE = "youtube"

internal enum class Provider(val label: String) {
    YouTube("YouTube Music"), Audius("Audius")
}

internal val videoIdPattern = Regex("[a-zA-Z0-9_-]{11}")
internal fun youtubeId(uri: String): String? = if (uri.startsWith("youtube:"))
    uri.substringAfter(':').takeIf(videoIdPattern::matches) else null

internal val Item.provider get() = if (media.source == YOUTUBE) Provider.YouTube else Provider.Audius
internal fun isStreamUri(uri: String) = youtubeId(uri) != null || trackId(uri) != null

internal val idPattern = Regex("[A-Za-z0-9]{1,32}")
private val imagePattern = Regex("[A-Za-z0-9]{20,95}")

internal fun trackId(uri: String): String? = if (uri.startsWith("audius:"))
    uri.substringAfter(':').takeIf(idPattern::matches) else null

internal val Media.online: Boolean get() = !video && when (source) {
    AUDIUS -> trackId(uri) != null
    YOUTUBE -> youtubeId(uri) != null
    else -> false
}
internal val Item.online: Boolean get() = media.online

internal data class StreamResult(
    val item: Item,
    val cover: String?,
    val downloadable: Boolean = false,
    val uploader: String? = null,
    val permalink: String? = null,
    val originalExtension: String? = null,
)

internal fun StreamResult.canDownloadIn(section: Provider): Boolean =
    item.online && item.provider == section && (section == Provider.YouTube || downloadable)

internal val Item.needsDetails get() = online && duration == 0L

/** A queue held after a failed write can contain stream IDs that Room has never seen. */
internal fun List<Media>.includingQueueStreams(rows: List<QueueRow>): List<Media> {
    if (rows.none { isStreamUri(it.uri) }) return this
    val seen = mapTo(hashSetOf(), Media::uri)
    val missing = rows.mapNotNull {
        if (!isStreamUri(it.uri) || !seen.add(it.uri)) null else streamBookmark(it.uri)
    }
    return if (missing.isEmpty()) this else this + missing
}

/** Placeholder when no fresh label is available. Artwork and access flags only live in memory. */
internal fun streamBookmark(uri: String): Media? {
    youtubeId(uri)?.let { id ->
        return Media(uri, YOUTUBE, id, "", false, title = "YouTube track $id", artist = "Saved stream")
    }
    val id = trackId(uri) ?: return null
    return Media(uri, AUDIUS, id, "", false, title = "Audius track $id", artist = "Saved stream")
}

internal fun youtubeResult(
    id: String, title: String, artist: String, album: String, seconds: Long, channel: String?,
    cover: String? = null,
): StreamResult? {
    if (!videoIdPattern.matches(id) || title.isBlank() || seconds !in 1..604_800L) return null
    fun String.label() = trim().take(200).replace('\n', ' ').replace('\r', ' ')
    val media = Media(uri = "youtube:$id", source = YOUTUBE, file = id, folder = "", video = false,
        title = title.label(), artist = artist.label().ifBlank { "YouTube Music" },
        album = album.label().ifBlank { "YouTube Music" }, duration = seconds * 1000L)
    return StreamResult(Item(media), cover = cover ?: media.uri, uploader = channel)
}

internal fun streamResult(
    id: String, title: String, artist: String, genre: String, seconds: Long, cover: String?,
): StreamResult? {
    if (!idPattern.matches(id) || title.isBlank() || seconds !in 1..604_800L) return null
    fun String.label() = trim().take(200).replace('\n', ' ').replace('\r', ' ')
    // Many label accounts publish “Artist - Title”. Keep the original uploader for attribution.
    val label = title.label()
    val parts = label.split(" - ", " – ", " — ", limit = 2)
    val split = parts.size == 2 && parts.all { it.isNotBlank() }
    val credit = artist.label().ifBlank { "Audius" }
    val media = Media(
        uri = "audius:$id", source = AUDIUS, file = id, folder = "", video = false,
        title = if (split) parts.last().trim() else label,
        artist = if (split) parts.first().trim() else credit,
        album = if (split && parts.first() != credit) "Audius · $credit" else "Audius", genre = genre.label(), duration = seconds * 1000,
    )
    return StreamResult(Item(media), cover?.takeIf(imagePattern::matches))
}

internal fun streamEndpoint(uri: String, enabled: Boolean): String? {
    if (!enabled) return null
    val id = trackId(uri) ?: return null
    return "https://api.audius.co/v1/tracks/$id/stream?app_name=Suna"
}

internal fun coverEndpoint(id: String): String? = if (imagePattern.matches(id))
    "https://creatornode.audius.co/content/$id/480x480.jpg" else null

internal fun Catalog.rememberStreams(items: List<Item>) {
    val streams = items.filter(Item::online).distinctBy(Item::uri)
    if (streams.isEmpty()) return
    check(settings.values.value?.get(Pref.online) == true)
    rememberDetails(streams.filterNot(Item::needsDetails).map { StreamResult(it, null) }, replace = false)
}
