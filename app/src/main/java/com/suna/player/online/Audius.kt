package com.suna.player.online

import com.suna.player.data.StreamResult
import com.suna.player.data.coverEndpoint
import kotlinx.coroutines.*

/** Opening this object, showing the search page and typing text never start a request. */
internal class Audius(enabled: () -> Boolean) {
    private val covers = Dispatchers.IO.limitedParallelism(3)
    internal val http = Http(enabled)

    suspend fun find(query: String?): List<StreamResult> =
        discover(if (query == null) Discovery.Trending() else Discovery.Search(query, Scope.Songs)).songs

    suspend fun discover(request: Discovery, offset: Int = 0): OnlinePage = withContext(Dispatchers.Default) {
        val url = request.endpoint(offset)
        if (request is Discovery.Shared && !request.isCollection) {
            // Never send the browser to an arbitrary redirect. Resolve just the provider ID.
            val id = http.request(url) { conn, _ ->
                if (conn.responseCode !in setOf(301, 302, 307, 308)) throw CatalogError(conn.responseCode)
                resolvedTrack(conn.getHeaderField("Location")) ?: throw CatalogError(404)
            }
            return@withContext OnlinePage(details(listOf("audius:$id")))
        }
        val bytes = http.read(url, if (request.isCollection) 3_500_000 else 1_500_000)
        ensureActive()
        parsePage(request, bytes.toString(Charsets.UTF_8))
    }

    suspend fun details(uris: List<String>): List<StreamResult> = withContext(Dispatchers.Default) {
        val bytes = http.read(detailsEndpoint(uris), 1_500_000)
        ensureActive()
        parseResults(bytes.toString(Charsets.UTF_8)).filter { it.item.uri in uris }
    }

    suspend fun cover(id: String): ByteArray? {
        val url = coverEndpoint(id) ?: return null
        return http.read(url, 650_000, "image/", covers)
    }
}
