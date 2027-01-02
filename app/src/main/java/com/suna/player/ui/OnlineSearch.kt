package com.suna.player.ui

import android.os.SystemClock
import androidx.compose.runtime.*
import com.suna.player.data.*
import com.suna.player.online.*
import kotlinx.coroutines.*

/** User-initiated requests only. A single owner prevents stale responses replacing newer results. */
internal class OnlineSearch(
    private val client: MusicServices, private val catalog: Catalog, private val scope: CoroutineScope,
    private val discover: DiscoverPage = client::discover,
) {
    private val enabled = { catalog.settings.values.value?.get(Pref.online) == true }
    private val cache = SearchCache(scope, enabled, SystemClock::elapsedRealtime, discover)

    var provider by mutableStateOf(Provider.YouTube)
        private set
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf(Scope.Songs)
        private set
    var request by mutableStateOf<Discovery?>(null)
        private set
    private var results by mutableStateOf(SearchResults(OnlinePage()))
    val page get() = results.page
    val position get() = results.position
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var job: Job? = null
    private var details: Job? = null
    private var retryMore = false
    private var previous: Snapshot? = null
    private data class Snapshot(val request: Discovery, val results: SearchResults)

    fun edit(text: String) {
        cancel()
        previous = null
        request = null
        results = SearchResults(OnlinePage())
        error = null
        query = text.lineSequence().firstOrNull().orEmpty().take(320)
    }

    fun select(value: Provider) {
        if (value == provider) return
        // Changing providers never sends the previous query to a different service.
        val previousText = query.takeUnless { it.contains("://") }.orEmpty()
        provider = value
        category = Scope.Songs
        edit(previousText)
    }

    fun clearSearch() {
        cache.clear()
        reset()
    }

    fun disable() {
        clearSearch()
        provider = Provider.YouTube
    }

    fun change(value: Scope) {
        if (value !in provider.categories) return
        if (category == value) return
        val submitted = request is Discovery.Search
        category = value
        if (submitted) open(Discovery.Search(query, value, provider))
        else edit(query)
    }

    fun reset() {
        edit("")
        category = Scope.Songs
    }

    fun cancel() {
        cache.stopRequests()
        detach()
    }

    private fun detach() {
        details?.cancel()
        details = null
        refreshing = false
        job?.cancel()
        job = null
        if (loading && page.songs.isEmpty() && page.lists.isEmpty()) request = null
        loading = false
    }

    fun back(): Boolean {
        val prior = previous
        if (request == null && prior == null && query.isBlank() && error == null) return false
        reset()
        if (prior != null) {
            provider = prior.request.provider
            request = prior.request
            results = prior.results
            (request as? Discovery.Search)?.let {
                category = it.scope
                query = it.text
            }
        }
        return true
    }

    fun submit() {
        val term = query.trim()
        if (term.isEmpty()) return
        val link = musicLink(term) ?: sharedPath(term)?.let { Discovery.Shared(it) }
        if (link != null) open(link)
        else if (term.contains("://") || term.length > 120) {
            edit(term)
            error = "Use a public YouTube or Audius link, or enter up to 120 characters."
        } else open(Discovery.Search(term, category, provider))
    }

    fun open(target: Discovery) {
        if (!enabled()) return
        val current = request
        if (current == target && loading) return
        if (current != null && current != target && !loading && error == null &&
            target !is Discovery.Search && target !is Discovery.Trending) {
            previous = Snapshot(current, results)
        } else if (target is Discovery.Search || target is Discovery.Trending) previous = null
        if (target is Discovery.Search && target.provider == provider && target.text == query) detach()
        else cancel()
        provider = target.provider
        category = (target as? Discovery.Search)?.scope ?: Scope.Songs
        request = target
        query = when (target) {
            is Discovery.Search -> target.text
            is Discovery.Shared -> if (provider == Provider.YouTube) musicUrl("youtube:" + target.path).orEmpty()
                else "https://audius.co" + target.path
            else -> ""
        }
        error = null
        if (target is Discovery.Search) {
            val hit = cache.cached(target)
            if (hit != null) {
                results = hit
                val pending = cache.pendingOffset(target) ?: return
                load(more = pending > 0, refresh = pending == 0)
                return
            }
        }
        results = (target as? Discovery.Search)?.let(cache::lastGood) ?: SearchResults(OnlinePage())
        load()
    }

    fun retry() = load(more = retryMore, refresh = !retryMore)

    fun load(more: Boolean = false, refresh: Boolean = false) {
        val target = request ?: return
        if (!enabled() || loading || (more && !page.more)) return
        val source = target.provider.label
        val prior = results.takeIf { more }
        loading = true
        retryMore = more
        error = null
        job = scope.launch {
            try {
                val found = if (target is Discovery.Search) cache.load(target, prior, refresh)
                else {
                    val offset = prior?.let { it.offset + RESULT_LIMIT } ?: 0
                    val next = withTimeoutOrNull(20_000) {
                        catalogRead(enabled) { discover(target, offset, prior?.page?.continuation) }
                    } ?: throw SearchTimeout()
                    prior?.append(next) ?: SearchResults(next)
                }
                ensureActive()
                if (!enabled() || request != target) return@launch
                catalog.rememberDetails(found.page.songs)
                results = found
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) error = when {
                    e is SearchTimeout -> "$source took too long to respond."
                    e is CatalogError && e.status in setOf(404, 403) -> "This selection is private or no longer available."
                    e is CatalogError && e.status == 429 -> "$source is busy. Try again in a little while."
                    e is CatalogError && e.status in 500..599 -> "$source is temporarily unavailable."
                    else -> "Couldn’t reach $source. Check your connection and try again."
                }
            } finally {
                if (isActive) loading = false
            }
        }
    }

    fun refresh(saved: List<Item>) {
        if (refreshing) return
        val uris = saved.filter(Item::needsDetails).map(Item::uri).distinct().take(MIX_LIMIT)
        if (uris.isEmpty()) return
        refreshing = true
        details = scope.launch {
            var count = 0
            try {
                for (batch in uris.groupBy { youtubeId(it) != null }.values.flatMap { it.chunked(RESULT_LIMIT) }) {
                    val tracks = client.details(batch)
                    ensureActive()
                    catalog.rememberDetails(tracks)
                    count += tracks.size
                }
                catalog.report(when {
                    count == 0 -> "No saved titles were available to refresh"
                    count < uris.size -> "Refreshed $count of " + uris.size + " saved titles"
                    count == 1 -> "Refreshed 1 saved title"
                    else -> "Refreshed $count saved titles"
                })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (isActive) catalog.report("Couldn’t refresh saved titles. Check your connection.")
            } finally {
                if (isActive) refreshing = false
            }
        }
    }
}
