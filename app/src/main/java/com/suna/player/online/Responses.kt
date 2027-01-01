package com.suna.player.online

import com.suna.player.data.StreamResult
import com.suna.player.data.idPattern
import com.suna.player.data.streamResult
import org.json.JSONArray
import org.json.JSONObject

internal data class OnlineMix(
    val id: String,
    val name: String,
    val author: String,
    val size: Int,
    val album: Boolean = false,
    val artist: Boolean = false,
)

internal data class OnlinePage(
    val songs: List<StreamResult> = emptyList(),
    val lists: List<OnlineMix> = emptyList(),
    val selected: OnlineMix? = null,
    val more: Boolean = false,
    val continuation: String? = null,
) {
    fun append(page: OnlinePage) = copy(
        songs = (songs + page.songs).distinctBy { it.item.uri },
        lists = (lists + page.lists).distinctBy { it.id },
        more = page.more,
        continuation = page.continuation,
    )
}

private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
private fun String.clean() = trim().replace('\n', ' ').replace('\r', ' ').take(160)

private fun JSONObject.publicAccess(): Boolean = !optBoolean("is_stream_gated") &&
    !optBoolean("is_unlisted") && !optBoolean("is_delete") && !optBoolean("is_private") &&
    !optBoolean("is_hidden") && !optBoolean("is_scheduled_release") && isNull("stream_conditions") &&
    optJSONObject("access")?.optBoolean("stream") == true && (optJSONArray("access_authorities")?.length() ?: 0) == 0

private fun JSONObject.mix(): OnlineMix? {
    val id = text("id")
    val title = text("playlist_name").clean()
    val count = optInt("track_count", 0)
    if (!publicAccess() || !idPattern.matches(id) || title.isBlank() || count <= 0) return null
    return OnlineMix(id, title, optJSONObject("user")?.text("name").orEmpty().clean(), count, optBoolean("is_album"))
}

/** Discard provider-supplied stream and file URLs. A stream entitlement alone never grants a download. */
private fun JSONObject.track(): StreamResult? {
    if (!optBoolean("is_streamable") || !publicAccess()) return null
    val art = optJSONObject("artwork")?.text("480x480")?.substringAfter("/content/", "")?.substringBefore('/')
    val hit = streamResult(text("id"), text("title"), optJSONObject("user")?.text("name").orEmpty(),
        text("genre"), optLong("duration"), art) ?: return null
    return hit.copy(
        downloadable = optBoolean("is_downloadable") && !optBoolean("is_download_gated", true) &&
            isNull("download_conditions") && optJSONObject("access")?.optBoolean("download") == true,
        uploader = text("user_id").takeIf(idPattern::matches),
        permalink = publicPath(text("permalink")),
        // Some storage nodes label lossless files as generic binary data. Keep only a known suffix.
        originalExtension = originalExtension(text("orig_filename")),
    )
}

private fun JSONArray.tracks(limit: Int): List<StreamResult> = buildList {
    val seen = hashSetOf<String>()
    for (i in 0 until length()) {
        if (size == limit) break
        val hit = optJSONObject(i)?.track() ?: continue
        if (seen.add(hit.item.uri)) add(hit)
    }
}

internal fun parseResults(json: String): List<StreamResult> =
    JSONObject(json).getJSONArray("data").tracks(RESULT_LIMIT)

internal fun parsePage(request: Discovery, json: String): OnlinePage {
    val rows = JSONObject(json).getJSONArray("data")
    if (request.isCollection) {
        val first = rows.optJSONObject(0)
        val mix = first?.mix() ?: throw CatalogError(404)
        if (request is Discovery.Set && mix.id != request.id) throw CatalogError(404)
        return OnlinePage(first.optJSONArray("tracks")?.tracks(MIX_LIMIT).orEmpty(), selected = mix)
    }
    val more = rows.length() >= RESULT_LIMIT && (request is Discovery.Search || request is Discovery.Artist)
    if (request is Discovery.Search && request.scope == Scope.Playlists) {
        val lists = (0 until minOf(rows.length(), RESULT_LIMIT)).mapNotNull { rows.optJSONObject(it)?.mix() }
        return OnlinePage(lists = lists.distinctBy { it.id }, more = more)
    }
    val songs = rows.tracks(RESULT_LIMIT).filter {
        when (request) {
            is Discovery.Search -> request.scope != Scope.Downloads || it.downloadable
            is Discovery.Related -> it.item.uri != request.uri
            else -> true
        }
    }
    return OnlinePage(songs = songs, more = more)
}
