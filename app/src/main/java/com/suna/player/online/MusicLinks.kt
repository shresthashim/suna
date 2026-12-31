package com.suna.player.online

import com.suna.player.data.Provider
import com.suna.player.data.videoIdPattern
import com.suna.player.data.youtubeId
import java.net.URI

internal val channelId = Regex("UC[A-Za-z0-9_-]{22}")
internal val collectionId = Regex("(?:VL|MPRE)[A-Za-z0-9_-]{8,120}")
private val listId = Regex("[A-Za-z0-9_-]{8,120}")
private val hosts = setOf("www.youtube.com", "m.youtube.com", "youtube.com", "music.youtube.com", "youtu.be")

/** Extract only the identifier. Never forward a pasted URL, its tracking data, or its origin. */
internal fun musicLink(input: String): Discovery? {
    val url = runCatching { URI(input.trim()) }.getOrNull() ?: return null
    val host = url.rawAuthority?.lowercase() ?: return null
    if (url.scheme != "https" || host !in hosts) return null
    fun parameter(key: String) = url.rawQuery.orEmpty().split('&')
        .singleOrNull { it.substringBefore('=') == key }?.substringAfter('=', "")
    val path = url.rawPath.removeSuffix("/")
    if (host != "youtu.be" && path == "/playlist") {
        val list = parameter("list")?.takeIf(listId::matches) ?: return null
        return Discovery.Set("VL$list", Provider.YouTube)
    }
    if (host != "youtu.be" && path.startsWith("/channel/")) {
        val artist = path.removePrefix("/channel/").takeIf(channelId::matches) ?: return null
        return Discovery.Artist(artist, "Artist", Provider.YouTube)
    }
    val id = when {
        host == "youtu.be" -> path.removePrefix("/")
        path == "/watch" -> parameter("v")
        path.startsWith("/shorts/") -> path.removePrefix("/shorts/")
        else -> null
    }?.takeIf(videoIdPattern::matches) ?: return null
    return Discovery.Shared(id, Provider.YouTube)
}

internal fun musicUrl(uri: String): String? =
    youtubeId(uri)?.let { "https://music.youtube.com/watch?v=$it" }
