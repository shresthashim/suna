package com.suna.player.online

import android.content.Context
import com.suna.player.data.*
import com.suna.resolver.YouTubeResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** An explicit choice dispatches a request to one catalog. No search is mirrored to the other. */
internal class MusicServices(context: Context, private val enabled: () -> Boolean) {
    val audius = Audius(enabled)
    private val api = MusicApi(audius.http, enabled)
    private val fallback = YouTubeResolver(context, enabled)
    val youtube = YouTubeAudio(api::player, fallback::audio, audius.http, enabled)
    val playback = MusicPlayback(youtube, audius.http, enabled)
    private val art = Dispatchers.IO.limitedParallelism(3)

    suspend fun inspectAudio(uri: String): Original = withContext(Dispatchers.IO) {
        when {
            !enabled() -> throw CatalogError(403)
            youtubeId(uri) != null -> youtube.inspect(uri)
            trackId(uri) != null -> audius.inspectOriginal(uri)
            else -> throw DownloadUnavailable()
        }
    }

    val saveAudio: OriginalTransfer = { original, destination, progress ->
        val item = original.track.item
        if (!enabled() || !item.online) throw DownloadUnavailable()
        when (item.provider) {
            Provider.YouTube -> youtube.save(original, destination, progress)
            Provider.Audius -> audius.saveOriginal(original, destination, progress)
        }
    }

    fun clear() {
        fallback.clear()
        api.clear()
        playback.clear()
    }

    suspend fun cover(key: String): ByteArray? {
        val url = youtubeCoverUrl(key) ?: return audius.cover(key)
        return audius.http.bytes(url, 650_000, listOf("image/"), art)
    }

    suspend fun details(uris: List<String>): List<StreamResult> = withContext(Dispatchers.Default) {
        require(uris.size in 1..RESULT_LIMIT && uris.all(::isStreamUri))
        val videos = uris.mapNotNull(::youtubeId).distinct()
        val audio = uris.filter { trackId(it) != null }.distinct()
        val songs = buildList {
            if (videos.isNotEmpty()) addAll(queue(videos))
            if (audio.isNotEmpty()) addAll(audius.details(audio))
        }.associateBy { it.item.uri }
        uris.distinct().mapNotNull { songs[it] }
    }

    private suspend fun queue(ids: List<String>): List<StreamResult> {
        if (ids.isEmpty()) return emptyList()
        require(ids.size <= RESULT_LIMIT && ids.all(videoIdPattern::matches))
        val response = api.catalog("music/get_queue", JSONObject().put("videoIds", JSONArray(ids)))
        return musicQueue(response).filter { youtubeId(it.item.uri) in ids }
    }

    private suspend fun browse(id: String) = api.catalog("browse", JSONObject().put("browseId", id))

    private suspend fun collection(id: String): OnlinePage {
        require(collectionId.matches(id))
        return musicListPage(browse(id), id)
    }

    suspend fun discover(
        request: Discovery, offset: Int = 0, continuation: String? = null,
    ): OnlinePage = withContext(Dispatchers.Default) {
        if (!enabled()) throw CatalogError(403)
        if (request.provider == Provider.Audius) return@withContext audius.discover(request, offset)
        val page = when (request) {
            is Discovery.Search -> {
                val body = if (continuation != null) {
                    require(continuation.length in 1..4096)
                    JSONObject().put("continuation", continuation)
                } else {
                    val text = request.text.trim()
                    require(text.length in 1..120)
                    val filter = when (request.scope) {
                        Scope.Songs -> "EgWKAQIIAQ%3D%3D"
                        Scope.Videos -> "EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"
                        Scope.Artists -> "EgWKAQIgAQ%3D%3D"
                        Scope.Playlists -> "EgWKAQIoAQ%3D%3D"
                        Scope.Albums -> "EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D"
                        Scope.Downloads -> error("Downloads are only available from Audius")
                    }
                    JSONObject().put("query", text).put("params", filter)
                }
                if (continuation == null && request.scope in setOf(Scope.Songs, Scope.Videos)) {
                    withMusicFallback(
                        primary = { musicSongsPage(api.catalog("search", body), request.scope) },
                        fallback = {
                            if (enabled()) fallback.search(request.text.trim())?.let(::backupSongs) else null
                        },
                    )
                } else musicSongsPage(api.catalog("search", body), request.scope)
            }
            is Discovery.Artist -> {
                require(channelId.matches(request.id))
                val artist = browse(request.id)
                val list = topSongsId(artist)
                if (list != null) collection(list).copy(selected = null)
                else OnlinePage(queue(artistTrackIds(artist)))
            }
            is Discovery.Trending -> {
                val id = chartId(browse("FEmusic_charts"), daily = request.genre == "Today")
                    ?: throw CatalogError(404)
                collection(id)
            }
            is Discovery.Shared -> OnlinePage(queue(listOf(request.path)))
            is Discovery.Set -> collection(request.id)
            is Discovery.Related -> {
                val id = requireNotNull(youtubeId(request.uri))
                val radio = api.catalog("next", JSONObject().put("videoId", id).put("playlistId", "RDAMVM$id"))
                OnlinePage(musicQueue(radio).filter { it.item.uri != request.uri }.take(RESULT_LIMIT))
            }
        }
        ensureActive()
        if (!enabled()) throw CatalogError(403)
        page
    }
}
