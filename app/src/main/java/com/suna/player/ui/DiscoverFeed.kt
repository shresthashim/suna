package com.suna.player.ui

import android.os.SystemClock
import androidx.compose.runtime.*
import com.suna.player.data.StreamResult
import com.suna.player.online.*
import kotlinx.coroutines.*

/** Each language has an independent cache entry and can finish or fail without blocking the others. */
internal class DiscoverFeed(
    private val scope: CoroutineScope,
    private val enabled: () -> Boolean,
    private val remember: (List<StreamResult>) -> Unit,
    discover: DiscoverPage,
    now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val cache = SearchCache(scope, enabled, now, discover)
    private var job: Job? = null
    var languages by mutableStateOf(emptyList<SongLanguage>())
        private set
    var pages by mutableStateOf(emptyMap<SongLanguage, List<StreamResult>>())
        private set
    var pending by mutableStateOf(emptySet<SongLanguage>())
        private set
    var failed by mutableStateOf(emptySet<SongLanguage>())
        private set
    var filter by mutableStateOf<SongLanguage?>(null)
        private set

    fun select(language: SongLanguage?) {
        if (language == null || language in languages) filter = language
    }

    fun open(saved: Set<String>) {
        if (!enabled()) return
        stop()
        filter = null
        languages = SongLanguage.choices(saved)
        pages = emptyMap()
        failed = emptySet()
        start(languages.toSet(), refresh = false)
    }

    fun refresh(retry: Boolean = false) {
        if (!enabled() || pending.isNotEmpty()) return
        start(if (retry) failed else languages.toSet(), refresh = true)
    }

    private fun start(targets: Set<SongLanguage>, refresh: Boolean) {
        pending = targets
        failed = failed - targets
        job = scope.launch {
            for (language in targets) launch request@{
                try {
                    val songs = cache.load(language.search, refresh = refresh).page.songs
                    ensureActive()
                    if (!enabled()) return@request
                    remember(songs)
                    pages = pages + (language to songs)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (isActive && enabled()) failed = failed + language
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
        failed = failed + (pending - pages.keys)
        pending = emptySet()
    }

    fun clear() {
        stop()
        cache.clear()
        languages = emptyList()
        pages = emptyMap()
        failed = emptySet()
        filter = null
    }
}
