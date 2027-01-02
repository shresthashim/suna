package com.suna.player

import com.suna.player.data.*
import com.suna.player.online.*
import com.suna.player.online.SongLanguage.*
import com.suna.player.ui.DiscoverFeed
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class LanguageMixTest {
    private val day = LocalDate.of(2026, 12, 31)
    private fun hit(number: Int, artist: String = "Artist $number", title: String = "Song $number", seconds: Long = 180) =
        youtubeResult(number.toString().padStart(11, '0'), title, artist, "", seconds, null)!!

    @Test fun onlyKnownLanguagesCanReachTheService() {
        assertEquals(listOf(Nepali, English), SongLanguage.choices(setOf("content://private")))
        assertEquals(listOf(Hindi, Korean, French), SongLanguage.choices(setOf("hi", "ko", "fr", "de")))
        assertEquals(20, SongLanguage.entries.map { it.code }.toSet().size)
        assertTrue(SongLanguage.entries.all { it.search.scope == Scope.Songs && it.search.provider == Provider.YouTube })
    }

    @Test fun roundRobinDoesNotRepeatVersionsOrIncludeLongMixesOrTheWrongCatalog() {
        val other = streamResult("1", "Song", "Artist", "", 210, null)!!
        val sources = linkedMapOf(
            Nepali to listOf(hit(1), hit(2), hit(3), hit(4, seconds = 3_600), other),
            English to listOf(hit(5), hit(6), hit(7)),
            Hindi to listOf(hit(8), hit(9), hit(10), hit(11, "Artist 9", "Song 9"), hit(9)),
        )
        val picks = languageMix(sources, emptyList(), history = false, day)
        assertEquals(9, picks.size)
        assertEquals(9, picks.map { it.result.item.title }.distinct().size)
        assertTrue(picks.all { it.result.item.provider == Provider.YouTube && it.result.item.duration == 180_000L })
        assertEquals(List(3) { listOf(Nepali, English, Hindi) }.flatten(), picks.map(Pick::language))
        assertEquals(picks, languageMix(sources, emptyList(), true, day))
    }

    @Test fun localRankingRespectsHistoryAndUsesOnlyTheSelectedService() {
        val favorite = hit(9, "Mira").item.let { it.copy(mark = it.mark.copy(favorite = true)) }
        val recent = hit(8, "Pearl").item.let { it.copy(mark = it.mark.copy(plays = 5)) }
        val tracks = listOf(hit(1), hit(2, "Mira"), hit(3, "Pearl"), hit(9, "Mira"))
        fun suggest(history: Boolean) = languageMix(mapOf(English to tracks), listOf(favorite, recent), history, day)
        val picks = suggest(false)
        assertEquals("Mira", picks.first().result.item.artist)
        assertEquals("Artist you like", picks.first().why)
        assertTrue(picks.last().result.item.mark.favorite)
        assertEquals("", picks.first { it.result.item.artist == "Pearl" }.why)
        assertEquals("Artist you like", suggest(true).first { it.result.item.artist == "Pearl" }.why)
    }

    private suspend fun DiscoverFeed.settled() = withTimeout(3000) { while (pending.isNotEmpty()) yield() }

    @Test fun oneFailedLanguageDoesNotClearOthersAndFilteringNeverRequestsData() = runBlocking {
        var allowed = false
        val calls = mutableListOf<Discovery>()
        val feed = DiscoverFeed(this, { allowed }, {}, { request, _, _ ->
            calls += request
            if (request == English.search && calls.count { it == request } == 1) throw IOException()
            OnlinePage(listOf(hit(calls.size)))
        }, { 1000L })
        feed.open(emptySet())
        assertTrue(calls.isEmpty())
        allowed = true
        feed.open(emptySet())
        feed.settled()
        assertEquals(setOf(English), feed.failed)
        assertEquals(setOf(Nepali), feed.pages.keys)
        feed.refresh(retry = true)
        feed.settled()
        feed.select(English)
        feed.select(null)
        feed.open(setOf("en", "ne", "https://private"))
        feed.settled()
        assertEquals(listOf(Nepali.search, English.search, English.search), calls)
        assertEquals(setOf(English, Nepali), feed.pages.keys)
        feed.clear()
        assertTrue(feed.pages.isEmpty())
        feed.open(setOf("ne"))
        feed.settled()
        assertEquals(4, calls.size)
    }

    @Test fun oldResultsCannotOverwriteChoicesOrSurviveOptOut() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val remembered = mutableListOf<StreamResult>()
        val feed = DiscoverFeed(this, { true }, { remembered.addAll(it) }, { request, _, _ ->
            if (request == Nepali.search) {
                started.complete(Unit)
                awaitCancellation()
            }
            OnlinePage(listOf(hit(1)))
        }, { 0L })
        feed.open(setOf("ne"))
        withTimeout(3000) { started.await() }
        feed.open(setOf("hi"))
        feed.settled()
        assertEquals(setOf(Hindi), feed.pages.keys)
        assertEquals(1, remembered.size)
        feed.open(setOf("ne"))
        feed.clear()
        assertTrue(feed.languages.isEmpty() && feed.pages.isEmpty() && feed.pending.isEmpty())
    }

    @Test fun moodPagesKeepTheirPrefixAndRecoverOneFailedContinuation() = runBlocking {
        val calls = mutableListOf<Pair<String, String?>>()
        var fail = true
        val feed = DiscoverFeed(this, { true }, {}, { target, offset, token ->
            val query = (target as Discovery.Search).text
            calls += query to token
            if (token != null && fail) {
                fail = false
                throw IOException()
            }
            OnlinePage((1..24).map { hit(it + offset) }, more = true,
                continuation = if (token == null) "next" else "last")
        }, { 7L })
        feed.open(setOf("ne"), Mood.Chill)
        feed.settled()
        assertEquals("Nepali chill songs", calls.single().first)
        val first = languageMix(feed.pages, emptyList(), false, day)
        assertEquals(24, first.size)
        feed.more()
        feed.more()
        feed.settled()
        assertEquals(setOf(Nepali), feed.failed)
        assertEquals(24, feed.pages[Nepali]?.size)
        feed.refresh(retry = true)
        feed.settled()
        val second = languageMix(feed.pages, emptyList(), false, day, 48, first)
        assertEquals(48, second.size)
        assertEquals(first, second.take(24))
        assertEquals(listOf(null, "next", "next"), calls.map { it.second })
        feed.more()
        feed.settled()
        assertFalse(feed.hasNext)
        feed.more()
        feed.settled()
        assertEquals(4, calls.size)
        feed.open(setOf("ne"), Mood.Workout)
        feed.settled()
        assertEquals("Nepali workout songs", calls.last().first)
        feed.open(setOf("ne"), Mood.Chill)
        feed.settled()
        assertEquals(5, calls.size)
        assertEquals(72, feed.pages.getValue(Nepali).size)
    }

    @Test fun dailyMixReusesDiscoverySearchesAndNeverSendsListeningSignals() = runBlocking {
        val calls = mutableListOf<Discovery>()
        val audio = streamResult("sample", "Example", "Mira", "", 125, null)!!
        var active = true
        val feed = DiscoverFeed(this, { active }, {}, { request, _, _ ->
            calls += request
            when (request) {
                Nepali.search -> OnlinePage(listOf(hit(1), hit(2), hit(3)))
                English.search -> OnlinePage(listOf(hit(4), hit(2), hit(5, seconds = 3000)))
                Discovery.Trending() -> OnlinePage(listOf(audio, hit(1)))
                else -> throw IOException()
            }
        }, { 102L })
        val choices = setOf("ne", "en")
        val first = feed.daily(Provider.YouTube, choices)
        assertEquals(listOf(1, 4, 2, 3).map { hit(it).item.uri }, first.songs.map { it.item.uri })
        assertFalse(first.incomplete)
        feed.open(choices)
        feed.settled()
        assertEquals(listOf(Nepali.search, English.search), calls)
        repeat(2) { assertEquals(listOf(audio), feed.daily(Provider.Audius, choices).songs) }
        assertEquals(Discovery.Trending(), calls.last())
        assertEquals(3, calls.size)
        val partial = feed.daily(Provider.YouTube, setOf("hi", "en"))
        assertTrue(partial.incomplete)
        assertEquals(2, partial.songs.size)
        val song = hit(1).item
        val saved = Item(streamBookmark(song.uri)!!, Mark(song.uri, favorite = true, title = "Private label"))
        val hidden = hit(4).item
        val inputs = dailyCandidates(listOf(saved, hidden.copy(mark = hidden.mark.copy(hidden = true)), audio.item),
            first.songs, Provider.YouTube)
        val daily = dailyPicks(inputs, Provider.YouTube, history = false, day)
        assertEquals("Private label", daily.getValue(DailyStation.Replay).single().title)
        assertTrue(daily.values.flatten().none { it.uri == hidden.uri || it.provider == Provider.Audius })
        active = false
        assertTrue(feed.daily(Provider.YouTube, choices).songs.isEmpty())
        assertEquals(listOf(Nepali.search, English.search, Discovery.Trending(), Hindi.search), calls)
    }

    @Test fun discoverCanPassTheSearchOffsetCeilingWithoutKeepingEveryPage() = runBlocking {
        val offsets = mutableListOf<Int>()
        val feed = DiscoverFeed(this, { true }, {}, { _, offset, _ ->
            offsets += offset
            OnlinePage((1..24).map { hit(offset + it) }, more = true, continuation = "next$offset")
        }, { 0L })
        feed.open(setOf("ne"))
        feed.settled()
        repeat(25) {
            feed.more()
            feed.settled()
            assertTrue(feed.pages.getValue(Nepali).size <= DISCOVER_WINDOW)
            assertTrue(feed.hasNext)
        }
        assertEquals((0..600 step 24).toList(), offsets)
        assertEquals("Song 624", feed.pages.getValue(Nepali).last().item.title)
        assertEquals(DISCOVER_WINDOW, feed.pages.getValue(Nepali).distinct().size)
    }

    @Test fun duplicatePageStopsAndSwitchingMoodsDropsStaleWork() = runBlocking {
        var calls = 0
        val feed = DiscoverFeed(this, { true }, {}, { request, _, _ ->
            calls++
            if (request == Mood.Sleep.search(Hindi)) awaitCancellation()
            OnlinePage(listOf(hit(4)), more = true, continuation = "token$calls")
        }, { 100L })
        feed.open(setOf("hi"), Mood.Sleep)
        withTimeout(3000) { while (calls == 0) yield() }
        feed.open(setOf("en"), Mood.Focus)
        feed.settled()
        feed.more()
        feed.settled()
        assertFalse(feed.hasNext)
        assertEquals(setOf(English), feed.pages.keys)
        assertEquals(1, feed.pages.getValue(English).size)
        assertEquals(3, calls)
        assertEquals(140, Mood.entries.flatMap { m -> SongLanguage.entries.map(m::search) }.distinct().size)
    }
}
