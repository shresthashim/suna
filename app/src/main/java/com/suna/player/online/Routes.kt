package com.suna.player.online

import com.suna.player.data.idPattern
import com.suna.player.data.trackId
import com.suna.player.data.youtubeId
import com.suna.player.data.Provider
import com.suna.player.data.Item
import com.suna.player.data.needsDetails
import com.suna.player.data.online
import com.suna.player.data.versionTitle
import java.net.URI
import java.net.URLEncoder

internal const val RESULT_LIMIT = 24
internal const val MIX_LIMIT = 120
internal const val BASE = "https://api.audius.co/v1/"
internal const val APP = "app_name=Suna"

internal enum class Scope(val label: String) {
    Songs("Songs"), Playlists("Playlists"), Downloads("Downloads"), Artists("Artists"),
    Albums("Albums"), Videos("Video audio")
}

/** Only public provider labels may be used for a listener-requested search on a second service. */
internal fun Item.downloadSearch(): Discovery.Search? {
    if (!online || needsDetails || media.title.isBlank()) return null
    val title = versionTitle(media.title)
    val term = (title + " " + media.artist).trim().take(120).trimEnd()
    return Discovery.Search(term, Scope.Downloads, Provider.Audius)
}

internal sealed interface Discovery {
    val provider: Provider

    data class Search(val text: String, val scope: Scope, override val provider: Provider = Provider.Audius) : Discovery
    data class Trending(val genre: String? = null, override val provider: Provider = Provider.Audius) : Discovery
    data class Set(val id: String, override val provider: Provider = Provider.Audius) : Discovery
    data class Shared(val path: String, override val provider: Provider = Provider.Audius) : Discovery
    data class Related(val uri: String, val name: String) : Discovery {
        override val provider get() = if (youtubeId(uri) != null) Provider.YouTube else Provider.Audius
    }
    data class Artist(val id: String, val name: String, override val provider: Provider = Provider.Audius) : Discovery
}

internal val Provider.categories get() = when (this) {
    Provider.YouTube -> listOf(Scope.Songs, Scope.Artists, Scope.Albums, Scope.Playlists, Scope.Videos)
    Provider.Audius -> listOf(Scope.Songs, Scope.Playlists, Scope.Downloads)
}

internal val genres = listOf("Hip-Hop/Rap", "Electronic", "Pop", "House", "Rock", "Classical", "R&B/Soul", "World")

private fun String.encoded() = URLEncoder.encode(this, "UTF-8")
private val song = Regex("/[a-zA-Z0-9_.-]{1,64}/[a-zA-Z0-9_-]{1,220}")
private val playlist = Regex("/[a-zA-Z0-9_.-]{1,64}/(?:playlist|album)/[a-zA-Z0-9_-]{1,220}")
private val resolved = Regex("/v1/tracks/([A-Za-z0-9]{1,32})")

internal fun publicPath(path: String) = path.takeIf {
    (song.matches(it) || playlist.matches(it)) && !it.contains("..") && !it.startsWith("/./")
}

/** Never share a playback URL, tracking parameters, or the user's local labels. */
internal fun shareSongUrl(path: String?): String? {
    if (path == null || !song.matches(path) || publicPath(path) == null) return null
    return "https://audius.co$path"
}

/** Interpret a public link locally. Fragments, tracking parameters and referrers never leave the device. */
internal fun sharedPath(value: String): String? {
    val url = runCatching { URI(value.trim()) }.getOrNull() ?: return null
    if (url.scheme != "https" || url.rawAuthority !in listOf("audius.co", "www.audius.co")) return null
    return publicPath(url.rawPath.removeSuffix("/"))
}

internal fun resolvedTrack(location: String?): String? {
    val url = runCatching { URI(location ?: return null) }.getOrNull() ?: return null
    if (url.scheme != "https" || url.rawAuthority != "api.audius.co") return null
    return resolved.matchEntire(url.rawPath)?.groupValues?.get(1)
}

internal fun detailsEndpoint(uris: List<String>): String {
    require(uris.size in 1..RESULT_LIMIT)
    return BASE + "tracks?" + uris.distinct().joinToString("&") { "id=" + requireNotNull(trackId(it)) } + "&" + APP
}

internal fun downloadEndpoint(uri: String) = BASE + "tracks/" + requireNotNull(trackId(uri)) + "/download?" + APP

internal fun searchEndpoint(query: String?) =
    (if (query == null) Discovery.Trending() else Discovery.Search(query, Scope.Songs)).endpoint()

internal fun Discovery.endpoint(offset: Int = 0): String {
    require(provider == Provider.Audius && offset in 0..480)
    val page = "&limit=$RESULT_LIMIT" + if (offset == 0) "" else "&offset=$offset"
    val route = when (this) {
        is Discovery.Search -> {
            require(scope in Provider.Audius.categories)
            val term = text.trim().take(120)
            require(term.isNotEmpty())
            val group = if (scope == Scope.Playlists) "playlists" else "tracks"
            val filter = if (scope == Scope.Downloads) "&is_downloadable=true" else ""
            "$group/search?query=" + term.encoded() + filter + page
        }
        is Discovery.Trending -> {
            require(genre == null || genre in genres)
            "tracks/trending?time=week" + (genre?.let { "&genre=" + it.encoded() } ?: "") + page
        }
        is Discovery.Related -> "tracks/" + requireNotNull(trackId(uri)) + "/related?limit=$RESULT_LIMIT"
        is Discovery.Artist -> {
            require(idPattern.matches(id))
            "users/$id/tracks?limit=$RESULT_LIMIT" + if (offset == 0) "" else "&offset=$offset"
        }
        is Discovery.Set -> {
            require(idPattern.matches(id))
            return BASE + "playlists/$id?" + APP
        }
        is Discovery.Shared -> {
            require(publicPath(path) != null)
            if (playlist.matches(path)) {
                val parts = path.split('/')
                return BASE + "playlists/by_permalink/" + parts[1] + "/" + parts[3] + "?" + APP
            }
            "resolve?url=" + ("https://audius.co" + path).encoded()
        }
    }
    return BASE + route + "&" + APP
}

internal val Discovery.isCollection get() =
    this is Discovery.Set || this is Discovery.Shared && playlist.matches(path)
