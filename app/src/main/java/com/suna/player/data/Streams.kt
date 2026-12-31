package com.suna.player.data

/**
 * A provider track has a stable identity, separate from both Android content grants and
 * short-lived CDN links. Search results are transient until the listener uses a track.
 */
internal const val AUDIUS = "audius"
internal val idPattern = Regex("[A-Za-z0-9]{1,32}")
private val imagePattern = Regex("[A-Za-z0-9]{20,95}")

internal fun trackId(uri: String): String? = if (uri.startsWith("audius:"))
    uri.substringAfter(':').takeIf(idPattern::matches) else null

internal val Media.online: Boolean get() = source == AUDIUS && !video && trackId(uri) != null
internal val Item.online: Boolean get() = media.online

internal data class StreamResult(
    val item: Item,
    val cover: String?,
    val downloadable: Boolean = false,
    val uploader: String? = null,
    val permalink: String? = null,
)

internal val Item.needsDetails get() = online && duration == 0L

/** Room keeps the listener's bookmark. Provider labels, artwork and access flags live in memory. */
internal fun Item.streamBookmark(): Media {
    require(online)
    val id = checkNotNull(trackId(uri))
    return Media(uri, AUDIUS, id, "", false, title = "Audius track $id", artist = "Saved stream")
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

internal suspend fun Catalog.rememberStreams(items: List<Item>) {
    val streams = items.filter(Item::online).distinctBy(Item::uri)
    if (streams.isEmpty()) return
    check(settings.values.value?.get(Pref.online) == true)
    rememberDetails(streams.filterNot(Item::needsDetails).map { StreamResult(it, null) }, replace = false)
    dao.store(streams.map(Item::streamBookmark))
}
