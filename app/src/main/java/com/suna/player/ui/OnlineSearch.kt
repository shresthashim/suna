package com.suna.player.ui

import androidx.compose.runtime.*
import com.suna.player.data.*
import com.suna.player.online.*
import kotlinx.coroutines.*

/** User-initiated requests only. A single owner prevents stale responses replacing newer results. */
internal class OnlineSearch(
    private val client: Audius, private val catalog: Catalog, private val scope: CoroutineScope,
) {
    var query by mutableStateOf("")
        private set
    var category by mutableStateOf(Scope.Songs)
        private set
    var request by mutableStateOf<Discovery?>(null)
        private set
    var page by mutableStateOf(OnlinePage())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private var job: Job? = null
    private var details: Job? = null
    private var offset = 0
    private var previous: Snapshot? = null
    private data class Snapshot(val request: Discovery, val page: OnlinePage, val offset: Int)

    fun edit(text: String) {
        cancel()
        previous = null
        request = null
        page = OnlinePage()
        error = null
        query = text.lineSequence().firstOrNull().orEmpty().take(320)
    }

    fun change(value: Scope) {
        if (category == value) return
        val submitted = request is Discovery.Search
        category = value
        edit(query)
        if (submitted) submit()
    }

    fun reset() {
        edit("")
        category = Scope.Songs
    }

    fun cancel() {
        details?.cancel()
        details = null
        refreshing = false
        job?.cancel()
        job = null
        if (loading && offset == 0) request = null
        loading = false
    }

    fun back(): Boolean {
        val prior = previous
        if (request == null && prior == null && query.isBlank() && error == null) return false
        reset()
        if (prior != null) {
            request = prior.request
            page = prior.page
            offset = prior.offset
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
        val link = sharedPath(term)
        if (link != null) open(Discovery.Shared(link))
        else if (term.contains("://") || term.length > 120) {
            edit(term)
            error = "Paste a public audius.co song, album or playlist link, or enter up to 120 characters."
        } else open(Discovery.Search(term, category))
    }

    fun open(target: Discovery) {
        val current = request
        if (current != null && current != target && !loading && error == null &&
            target !is Discovery.Search && target !is Discovery.Trending) {
            previous = Snapshot(current, page, offset)
        } else if (target is Discovery.Search || target is Discovery.Trending) previous = null
        cancel()
        request = target
        query = when (target) {
            is Discovery.Search -> target.text
            is Discovery.Shared -> "https://audius.co" + target.path
            else -> ""
        }
        page = OnlinePage()
        offset = 0
        load()
    }

    fun load(more: Boolean = false) {
        val target = request ?: return
        if (loading || (more && !page.more)) return
        val next = if (more) offset + RESULT_LIMIT else 0
        loading = true
        error = null
        job = scope.launch {
            try {
                val found = withTimeoutOrNull(20_000) { client.discover(target, next) }
                ensureActive()
                if (found == null) error = "Audius took too long to respond."
                else {
                    catalog.rememberDetails(found.songs)
                    page = (if (more) page.append(found) else found).copy(more = found.more && next < 480)
                    offset = next
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) error = when ((e as? CatalogError)?.status) {
                    404, 403 -> "This selection is private or no longer available."
                    429 -> "Audius is busy. Try again in a little while."
                    in 500..599 -> "Audius is temporarily unavailable."
                    else -> "Couldn’t reach Audius. Check your connection and try again."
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
                for (batch in uris.chunked(RESULT_LIMIT)) {
                    val tracks = client.details(batch)
                    ensureActive()
                    catalog.rememberDetails(tracks)
                    count += tracks.size
                }
                catalog.report("Refreshed $count of " + uris.size + " saved songs")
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
