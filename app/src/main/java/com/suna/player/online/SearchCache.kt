package com.suna.player.online

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import java.net.SocketTimeoutException
import java.net.ConnectException
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** A screen-local scroll anchor. It never enters the Android saved-state bundle. */
internal class ResultPosition(var index: Int = 0, var offset: Int = 0)

internal data class SearchResults(
    val page: OnlinePage,
    val offset: Int = 0,
    val position: ResultPosition = ResultPosition(),
) {
    fun append(next: OnlinePage, rolling: Boolean = false): SearchResults {
        val nextOffset = offset + RESULT_LIMIT
        val advanced = page.continuation == null || next.continuation != page.continuation
        val combined = page.append(next)
        val more = advanced && next.more && (rolling || nextOffset < 480)
        // Discover keeps the visible tail and the provider cursor. A long scroll must not
        // accumulate an unbounded library or stop at the ordinary Search offset limit.
        val songs = if (rolling && combined.songs.size > DISCOVER_WINDOW)
            combined.songs.takeLast(DISCOVER_WINDOW) else combined.songs
        return copy(page = combined.copy(songs = songs, more = more), offset = nextOffset)
    }
}

internal const val DISCOVER_WINDOW = 360

/** Only idempotent catalog reads. Never repeat a denial, missing result or rate limit. */
internal suspend fun <T> catalogRead(enabled: () -> Boolean, fetch: suspend () -> T): T {
    if (!enabled()) throw CatalogError(403)
    return try {
        fetch()
    } catch (error: IOException) {
        val brief = error is SocketTimeoutException || error is ConnectException ||
            error is CatalogError && error.status in setOf(408, 500, 502, 503, 504)
        if (!brief || !enabled()) throw error
        delay(600)
        if (!enabled()) throw CatalogError(403)
        fetch()
    }
}

internal typealias DiscoverPage = suspend (Discovery, Int, String?) -> OnlinePage
internal class SearchTimeout : IOException()

/**
 * Confined to the screen model's main dispatcher. Tab changes detach the old observer
 * without cancelling a request that the listener can immediately return to.
 */
internal class SearchCache(
    private val scope: CoroutineScope,
    private val enabled: () -> Boolean,
    private val now: () -> Long,
    private val discover: DiscoverPage,
) {
    private data class Entry(val results: SearchResults, val created: Long)
    private data class Flight(
        val offset: Int, val continuation: String?, val work: Deferred<Result<SearchResults>>,
    )
    private val entries = LinkedHashMap<Discovery.Search, Entry>(12, 0.75f, true)
    private val flights = mutableMapOf<Discovery.Search, Flight>()

    private fun prune() {
        val instant = now()
        entries.values.removeAll { instant - it.created !in 0 until RETAIN_MS }
    }

    fun cached(search: Discovery.Search): SearchResults? {
        if (!enabled()) return null
        prune()
        return entries[search]?.takeIf { now() - it.created < LIFETIME_MS }?.results
    }

    /** Visible during an in-session refresh or a transient outage. Never suppress a fresh request. */
    fun lastGood(search: Discovery.Search): SearchResults? {
        if (!enabled()) return null
        prune()
        return entries[search]?.results
    }

    /** A returning tab can show the previous page while a refresh or append is outstanding. */
    fun pendingOffset(search: Discovery.Search): Int? = flights[search]?.offset

    suspend fun load(
        search: Discovery.Search,
        previous: SearchResults? = null,
        refresh: Boolean = false,
        rolling: Boolean = false,
    ): SearchResults {
        if (!enabled()) throw CatalogError(403)
        val offset = previous?.let { it.offset + RESULT_LIMIT } ?: 0
        val token = previous?.page?.continuation
        val running = flights[search]
        if (running != null && running.offset == offset && running.continuation == token) {
            return running.work.await().getOrThrow()
        }
        if (previous == null && !refresh) cached(search)?.let { return it }
        if (running != null) cancel(search)
        // Cancel only obsolete calls. The newest category always gets a slot.
        while (flights.size >= MAX_FLIGHTS) cancel(flights.keys.first())
        val timestamp = entries[search]?.takeIf { it.results === previous }?.created
        val work = scope.async(start = CoroutineStart.LAZY) {
            try {
                val found = withTimeoutOrNull(20_000) {
                    catalogRead(enabled) { discover(search, offset, token) }
                } ?: throw SearchTimeout()
                ensureActive()
                if (!enabled()) throw CatalogError(403)
                val results = previous?.append(found, rolling) ?: SearchResults(found)
                prune()
                entries[search] = Entry(results, timestamp ?: now())
                while (entries.size > MAX_QUERIES || entries.values.sumOf { it.results.page.count } > MAX_RESULTS) {
                    entries.remove(entries.keys.first())
                }
                Result.success(results)
            } catch (failure: Exception) {
                ensureActive()
                Result.failure(failure)
            } finally {
                if (flights[search]?.work === coroutineContext[Job]) flights.remove(search)
            }
        }
        flights[search] = Flight(offset, token, work)
        return work.await().getOrThrow()
    }

    private fun cancel(key: Discovery.Search) {
        flights.remove(key)?.work?.cancel()
    }

    fun stopRequests() {
        flights.keys.toList().forEach(::cancel)
    }

    fun clear() {
        stopRequests()
        entries.clear()
    }

    private val OnlinePage.count get() = songs.size + lists.size

    private companion object {
        const val MAX_QUERIES = 12
        const val MAX_RESULTS = 1_200
        const val MAX_FLIGHTS = 4
        const val LIFETIME_MS = 5 * 60 * 1000L
        const val RETAIN_MS = 30 * 60 * 1000L
    }
}
