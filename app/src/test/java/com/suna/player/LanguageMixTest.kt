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
}
