package com.suna.player

import com.suna.player.data.Provider
import com.suna.player.data.streamResult
import com.suna.player.online.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SearchCacheTest {
    private val songs = Discovery.Search("Rain", Scope.Songs, Provider.YouTube)
    private val albums = songs.copy(scope = Scope.Albums)
    private var allowed = true
    private var time = 500L
    private val calls = mutableListOf<Triple<Discovery, Int, String?>>()

    private fun CoroutineScope.cache(response: DiscoverPage) =
        SearchCache(this, { allowed }, { time }) { request, offset, token ->
            calls += Triple(request, offset, token)
            response(request, offset, token)
        }

    private fun page(id: String, next: String? = null) = OnlinePage(
        songs = listOf(checkNotNull(streamResult(id, "Song $id", "Test", "", 60, null))),
        more = next != null,
        continuation = next,
    )

    @Test fun expiredPagesOnlyAppearAsFallbackAndAreNeverKeptAfterOptOut() = runBlocking {
        val cache = cache { _, _, _ -> page("Song") }
        val initial = cache.load(songs)
        time += 5 * 60_000
        assertNull(cache.cached(songs))
        assertSame(initial, cache.lastGood(songs))
        allowed = false
        assertNull(cache.lastGood(songs))
        allowed = true
        time += 25 * 60_000
        assertNull(cache.lastGood(songs))
    }

    @Test fun oneTransientRetryKeepsTheSameRequestAndNeverRepeatsDenials() = runBlocking {
        var status = 503
        val cache = cache { _, _, _ ->
            if (calls.size != 2) throw CatalogError(status)
            page("OK")
        }
        assertEquals("audius:OK", cache.load(songs).page.songs.single().item.uri)
        assertEquals(2, calls.size)
        assertEquals(calls.first(), calls.last())
        for (code in listOf(401, 403, 404, 410, 429)) {
            status = code
            val before = calls.size
            assertTrue(runCatching { cache.load(albums) }.isFailure)
            assertEquals(before + 1, calls.size)
        }
        status = 502
        val before = calls.size
        assertTrue(runCatching { cache.load(albums) }.isFailure)
        assertEquals(before + 2, calls.size)
    }

    @Test fun optOutWhileWaitingForAServiceCancelsTheSecondAttempt() = runBlocking {
        val first = CompletableDeferred<Unit>()
        val cache = cache { _, _, _ ->
            first.complete(Unit)
            throw CatalogError(503)
        }
        val work = async { runCatching { cache.load(songs) } }
        first.await()
        allowed = false
        assertTrue(work.await().isFailure)
        assertEquals(1, calls.size)
    }

    @Test fun tabsRestoreTheExactLoadedPagesAndScrollWithoutContactingTheProvider() = runBlocking {
        val cache = cache { request, offset, _ -> when {
            request == albums -> OnlinePage(lists = listOf(OnlineMix("L", "Rain", "Test", 4)))
            offset == 0 -> page("A", "token")
            else -> page("B")
        } }
        val first = cache.load(songs)
        val second = cache.load(songs, first)
        second.position.index = 7
        second.position.offset = 11
        assertEquals("Rain", cache.load(albums).page.lists.single().name)
        val returned = cache.load(songs.copy())
        assertSame(second, returned)
        assertEquals(listOf("audius:A", "audius:B"), returned.page.songs.map { it.item.uri })
        assertEquals(7, returned.position.index)
        assertEquals(11, returned.position.offset)
        assertEquals(3, calls.size)
        assertEquals(Triple(songs, RESULT_LIMIT, "token"), calls[1])
    }

    @Test fun identicalSearchesJoinOneRequestAndACancelledObserverDoesNotDiscardIt() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val cache = cache { _, _, _ ->
            started.complete(Unit)
            release.await()
            page("song")
        }
        val first = async { cache.load(songs) }
        started.await()
        first.cancelAndJoin()
        val second = async(start = CoroutineStart.UNDISPATCHED) { cache.load(songs) }
        val third = async(start = CoroutineStart.UNDISPATCHED) { cache.load(songs) }
        release.complete(Unit)
        assertSame(second.await(), third.await())
        assertEquals(1, calls.size)
    }

    @Test fun providerQueryAndScopeAreIndependentAndAnEmptyPageIsAValidHit() = runBlocking {
        val cache = cache { _, _, _ -> OnlinePage() }
        val keys = listOf(songs, albums, songs.copy(text = "rain"), songs.copy(provider = Provider.Audius))
        for (key in keys) repeat(2) { assertEquals(OnlinePage(), cache.load(key).page) }
        assertEquals(keys, calls.map { it.first })
    }

    @Test fun expiryUsesTheFirstPageClockAndNeverSlidesOnHitsOrPagination() = runBlocking {
        val cache = cache { _, offset, _ -> if (offset == 0) page("A", "more") else page("B") }
        val initial = cache.load(songs)
        time += 299_999
        val all = cache.load(songs, initial)
        assertSame(all, cache.load(songs))
        time += 1
        assertNull(cache.cached(songs))
        assertEquals(1, cache.load(songs).page.songs.size)
        time = 0
        assertNull(cache.cached(songs))
        assertEquals(3, calls.size)
    }

    @Test fun failedRefreshRetainsTheGoodPageAndFailedNewQueriesAreRetried() = runBlocking {
        var fail = false
        val cache = cache { _, _, _ ->
            if (fail) throw IOException("Offline")
            page("song" + calls.size)
        }
        val original = cache.load(songs)
        fail = true
        assertTrue(runCatching { cache.load(songs, refresh = true) }.isFailure)
        assertSame(original, cache.load(songs))
        assertTrue(runCatching { cache.load(albums) }.isFailure)
        assertNull(cache.cached(albums))
        fail = false
        assertNotEquals(original.page, cache.load(songs, refresh = true).page)
        cache.load(albums)
        assertEquals(5, calls.size)
    }

    @Test fun aLateResponseCannotRepopulateAfterClearingOrOptingOut() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val cache = cache { request, _, _ ->
            if (request == albums) withContext(NonCancellable) {
                waiting.complete(Unit)
                release.await()
            }
            page("song")
        }
        cache.load(songs)
        val result = async { cache.load(albums) }
        waiting.await()
        allowed = false
        cache.clear()
        assertTrue(runCatching { cache.load(songs) }.exceptionOrNull() is CatalogError)
        allowed = true
        release.complete(Unit)
        result.join()
        assertTrue(result.isCancelled)
        assertNull(cache.cached(songs))
        assertNull(cache.cached(albums))
        assertEquals(2, calls.size)
    }

    @Test fun anOutstandingAppendCanReattachWithoutRequestingThePageTwice() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val cache = cache { _, offset, _ ->
            if (offset == 0) page("A", "cursor")
            else {
                started.complete(Unit)
                release.await()
                page("B")
            }
        }
        val initial = cache.load(songs)
        val leaving = async { cache.load(songs, initial) }
        started.await()
        leaving.cancelAndJoin()
        assertEquals(RESULT_LIMIT, cache.pendingOffset(songs))
        val returning = async(start = CoroutineStart.UNDISPATCHED) { cache.load(songs, cache.cached(songs)) }
        release.complete(Unit)
        assertEquals(2, returning.await().page.songs.size)
        assertEquals(2, calls.size)
        assertNull(cache.pendingOffset(songs))
    }

    @Test fun heavyQueriesAlsoRespectAnAggregateResultLimit() = runBlocking {
        val cache = cache { _, _, _ ->
            OnlinePage(lists = List(401) { OnlineMix("list$it", "Title", "Artist", 1) })
        }
        cache.load(songs)
        cache.load(albums)
        cache.load(songs.copy(text = "different"))
        assertNull(cache.cached(songs))
        assertNotNull(cache.cached(albums))
    }

    @Test fun leastRecentlyUsedEntriesLeaveBeforeRecentlyViewedResults() = runBlocking {
        val cache = cache { _, _, _ -> page("A") }
        val keys = List(13) { songs.copy(text = "query $it") }
        keys.take(12).forEach { cache.load(it) }
        cache.load(keys.first())
        cache.load(keys.last())
        assertNull(cache.cached(keys[1]))
        assertNotNull(cache.cached(keys.first()))
        assertNotNull(cache.cached(keys.last()))
    }

    @Test fun pageLimitsPreventDuplicateSongsAndRepeatedContinuationLoops() = runBlocking {
        val cache = cache { _, _, _ -> page("song", "repeat") }
        val first = cache.load(songs)
        val next = cache.load(songs, first)
        assertEquals(1, next.page.songs.size)
        assertFalse(next.page.more)
        val last = first.copy(offset = 480 - RESULT_LIMIT)
        assertFalse(last.append(page("other", "new")).page.more)
    }
}
