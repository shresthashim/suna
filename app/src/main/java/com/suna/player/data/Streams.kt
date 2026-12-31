package com.suna.player.data

/**
 * A provider track has a stable identity, separate from both Android content grants and
 * short-lived CDN links. Search results are transient until the listener uses a track.
 */
internal const val AUDIUS = "audius"
private val idPattern = Regex("[A-Za-z0-9]{1,32}")
private val imagePattern = Regex("[A-Za-z0-9]{20,95}")

internal fun trackId(uri: String): String? = if (uri.startsWith("audius:"))
    uri.substringAfter(':').takeIf(idPattern::matches) else null

internal val Media.online: Boolean get() = source == AUDIUS && !video && trackId(uri) != null
internal val Item.online: Boolean get() = media.online

internal data class StreamResult(val item: Item, val cover: String?)

internal fun streamResult(
    id: String, title: String, artist: String, genre: String, seconds: Long, cover: String?,
): StreamResult? {
    if (!idPattern.matches(id) || title.isBlank() || seconds !in 1..604_800L) return null
    fun String.label() = trim().take(200).replace('\n', ' ').replace('\r', ' ')
    val media = Media(
        uri = "audius:$id", source = AUDIUS, file = id, folder = "", video = false,
        title = title.label(), artist = artist.label().ifBlank { "Audius" },
        album = "Audius", genre = genre.label(), duration = seconds * 1000,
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

internal suspend fun LibraryDao.rememberStreams(items: List<Item>) {
    if (items.none(Item::online)) return
    store(items.filter(Item::online).distinctBy(Item::uri).map(Item::media))
}
