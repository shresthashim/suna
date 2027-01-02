package com.suna.player.ui

import android.os.SystemClock
import androidx.compose.runtime.*
import com.suna.player.data.StreamResult
import com.suna.player.data.Provider
import com.suna.player.data.provider
import com.suna.player.data.online
import com.suna.player.online.*
import kotlinx.coroutines.*

internal data class DailyPool(val songs: List<StreamResult> = emptyList(), val incomplete: Boolean = false)

/** Each mood/language pair owns its continuation. No requests originate in Home or tab rendering. */
internal class DiscoverFeed(
    private val scope: CoroutineScope,
    private val enabled: () -> Boolean,
    private val remember: (List<StreamResult>) -> Unit,
    private val discover: DiscoverPage,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private var trending: Pair<Long, List<StreamResult>>? = null
    private val cache = SearchCache(scope, enabled, now, discover)
    private var job: Job? = null
    private var results by mutableStateOf(emptyMap<SongLanguage, SearchResults>())
    private val exhausted = mutableStateMapOf<SongLanguage, Boolean>()
    private var retryAppend = emptySet<SongLanguage>()
    var languages by mutableStateOf(emptyList<SongLanguage>())
        private set
    val expanded get() = results.values.any { it.offset > 0 }
    val pages get() = results.mapValues { it.value.page.songs }
    var pending by mutableStateOf(emptySet<SongLanguage>())
        private set
    var failed by mutableStateOf(emptySet<SongLanguage>())
        private set
    var filter by mutableStateOf<SongLanguage?>(null)
        private set
    var mood by mutableStateOf<Mood?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set

    /** Only an explicit online Made for You visit asks for fresh candidates. The service receives
     * the same public queries as Discover (or the Audius chart), never ranking inputs. */
    suspend fun daily(source: Provider, saved: Set<String>): DailyPool = coroutineScope {
        if (!enabled()) return@coroutineScope DailyPool()
        val queries = if (source == Provider.YouTube) SongLanguage.choices(saved).map { it.search }
            else listOf(Discovery.Trending())
        val pages = queries.map { query ->
            async {
                try {
                    if (query is Discovery.Search) cache.load(query, rolling = true).page.songs
                    else {
                        val recent = trending?.takeIf { now() - it.first in 0 until 300_000L }
                        recent?.second ?: withTimeoutOrNull(20_000) {
                            catalogRead(enabled) { discover(query, 0, null) }.songs.also {
                                if (enabled()) trending = now() to it
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll()
        ensureActive()
        if (!enabled()) return@coroutineScope DailyPool()
        // Interleave languages before ranking. A longer response must not dominate the mix.
        val groups = pages.filterNotNull()
        val songs = buildList {
            repeat(groups.maxOfOrNull { it.size } ?: 0) { index ->
                groups.forEach { page -> page.getOrNull(index)?.let(::add) }
            }
        }.filter { it.item.online && it.item.provider == source && it.item.duration in 30_000..900_000L }
            .distinctBy { it.item.uri }.take(90)
        if (songs.isNotEmpty()) remember(songs)
        DailyPool(songs, pages.any { it == null })
    }

    fun select(language: SongLanguage?) {
        if (language == null || language in languages) filter = language
    }

    fun open(saved: Set<String>, style: Mood? = null) {
        if (!enabled()) return
        stop()
        revision++
        mood = style
        filter = null
        languages = SongLanguage.choices(saved)
        results = emptyMap()
        failed = emptySet()
        retryAppend = emptySet()
        exhausted.clear()
        start(languages.toSet(), refresh = false)
    }

    fun refresh(retry: Boolean = false) {
        if (!enabled() || pending.isNotEmpty()) return
        if (!retry) {
            revision++
            retryAppend = emptySet()
            exhausted.clear()
        }
        start(if (retry) failed else languages.toSet(), refresh = true, append = retryAppend)
    }

    private fun next() = languages.filterTo(linkedSetOf()) {
        (filter == null || it == filter) && it !in failed && exhausted[it] != true &&
            results[it]?.page?.more == true
    }

    val hasNext get() = next().isNotEmpty()

    fun more() {
        if (!enabled() || pending.isNotEmpty()) return
        val targets = next()
        if (targets.isNotEmpty()) start(targets, refresh = false, append = targets)
    }

    private fun start(targets: Set<SongLanguage>, refresh: Boolean, append: Set<SongLanguage> = emptySet()) {
        pending = targets
        failed = failed - targets
        job = scope.launch {
            for (language in targets) launch request@{
                val previous = results[language]?.takeIf { language in append }
                try {
                    val query = mood?.search(language) ?: language.search
                    if (previous == null && language !in results) {
                        cache.lastGood(query)?.let { results = results + (language to it) }
                    }
                    val found = cache.load(query, previous, refresh, rolling = true)
                    ensureActive()
                    if (!enabled()) return@request
                    val earlier = previous?.page?.songs.orEmpty().mapTo(hashSetOf()) { it.item.uri }
                    val added = found.page.songs.filter { it.item.uri !in earlier }
                    // Do not spin through endless empty/duplicate pages from a broken catalog.
                    if (previous != null && added.isEmpty()) exhausted[language] = true
                    if (added.isNotEmpty()) remember(added)
                    results = results + (language to found)
                    retryAppend = retryAppend - language
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (isActive && enabled()) {
                        failed = failed + language
                        if (previous != null) retryAppend = retryAppend + language
                    }
                } finally {
                    if (isActive) pending = pending - language
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        cache.stopRequests()
        failed = failed + (pending - results.keys)
        pending = emptySet()
    }

    fun clear() {
        stop()
        cache.clear()
        trending = null
        languages = emptyList()
        results = emptyMap()
        failed = emptySet()
        retryAppend = emptySet()
        exhausted.clear()
        filter = null
        mood = null
    }
}
