package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RecommendationTest {
    private fun song(
        id: String, artist: String = "", genre: String = "", album: String = "", last: Long = 0,
        favorite: Boolean = false, plays: Int = 0, video: Boolean = false,
    ): Item {
        val file = Media("content://source/$id", "test", "$id.mp3", "Music", video, artist = artist, album = album, genre = genre)
        return Item(file, Mark(file.uri, favorite = favorite, plays = plays, lastPlayed = last, musicVideo = false))
    }

    private val day = LocalDate.of(2026, 12, 31)
    private val seed = song("1", "Lila", "Folk", "Cloud")
    private val stream = streamResult("123", "Away", "Lila", "Folk", 210, null)!!.item

    @Test fun recommendationsFavorNewSongsByFamiliarArtistsAndOnlyUseVisibleDeviceMusic() {
        val favorite = song("heart", "Lila", "Folk", favorite = true)
        val moreFolk = song("folk", "Roko", "Folk")
        val hidden = song("hidden").let { it.copy(mark = it.mark.copy(hidden = true)) }
        val items = listOf(song("stranger"), stream, favorite, moreFolk, seed, hidden, song("lecture", video = true))
        val picks = devicePicks(items, history = false, day)
        assertEquals(seed, picks.first())
        assertEquals(moreFolk, picks[1])
        assertEquals(4, picks.size)
        assertTrue(picks.none { it.online || it.video || it.mark.hidden })
        assertEquals(picks, devicePicks(items, history = false, day))
    }

    @Test fun historyOffIgnoresBothPlaysAndTimestampsAndColdStartsStillHaveSongs() {
        val known = song("known", "Lila", last = 10, plays = 5)
        val songs = listOf(known, seed, song("other", "Mira"))
        val neutral = songs.map { it.copy(mark = Mark(it.uri)) }
        assertEquals(seed, devicePicks(songs, true, day).first())
        assertEquals(devicePicks(neutral, false, day).map(Item::uri), devicePicks(songs, false, day).map(Item::uri))
        assertEquals(3, devicePicks(neutral, false, day).size)
        assertTrue(devicePicks(listOf(stream), true, day).isEmpty())
    }

    @Test fun recommendationsExcludeSeedDuplicatesAndStreamsAndExplainTheirReason() {
        val next = song("2", "Lila", "Folk", "Cloud")
        val other = song("3", "Jack", "Folk")
        val list = song("4", "Kiwi")
        val membership = listOf(Entry("mix", seed.uri, 0), Entry("mix", list.uri, 1))
        val items = listOf(seed, next, stream, other, list, next, song("5"), song("6", "Lila", video = true))
        val results = localRadio(seed, items, listOf(membership), day)
        assertEquals(setOf(next, other, list), results.map { it.item }.toSet())
        assertEquals(3, results.size)
        assertEquals("Same album", results.first().why)
        assertEquals("Shared playlist", results.single { it.item == list }.why)
        assertEquals(results, localRadio(seed, items, listOf(membership), day))
        assertTrue(localRadio(stream, items, listOf(membership)).isEmpty())
    }

    @Test fun artistsAlternateWhenPossibleAndSingleArtistLibrariesStillWork() {
        val first = (2..6).map { song(it.toString(), "Lila", "Folk") }
        assertEquals(5, localRadio(seed, first, emptyList(), day).size)
        val other = (7..10).map { song(it.toString(), "John", "Folk") }
        val radio = localRadio(seed, first + other, emptyList(), day, limit = 6)
        assertEquals(6, radio.size)
        assertTrue(radio.zipWithNext().none { (a, b) -> a.item.artist == b.item.artist })
        assertTrue(localRadio(song("blank"), listOf(song("other")), emptyList()).isEmpty())
    }

    @Test fun playlistSuggestionsRespectChoicesAndHistorySwitch() {
        val similar = song("2", "Lila")
        val played = song("3", last = 400)
        val loved = song("4", favorite = true)
        val items = listOf(seed, played, loved, similar, stream)
        assertEquals(setOf(similar, loved), playlistSuggestions(items, listOf(seed), false).map { it.item }.toSet())
        assertEquals(setOf(played, loved), playlistSuggestions(items, emptyList(), true).map { it.item }.toSet())
        assertTrue(playlistSuggestions(items, listOf(seed, similar), false, setOf(loved.uri)).isEmpty())
    }

    @Test fun forgottenFavoritesRequireKnownHistoryAndNinetyDays() {
        val elapsed = 90L * 86_400_000
        val now = elapsed + 1000
        val liked = song("older", last = 990, favorite = true, plays = 5)
        val cutoff = song("cutoff", last = 1000, favorite = true)
        val items = listOf(cutoff, song("recent", favorite = true, last = 1001),
            song("never", favorite = true), song("old", last = 1), liked)
        assertEquals(listOf(liked, cutoff), forgottenFavorites(items, now))
        assertTrue(Library(items = items, history = false).quickMix(FORGOTTEN, null, emptyList()).tracks.isEmpty())
    }

    @Test fun dailyStationsFollowFavoritesAndOptionalPlaysWithoutMixingSources() {
        val tracks = listOf(song("liked", "Mira", favorite = true), song("recent", "Anil", plays = 5),
            song("new", "Mira"), song("film", video = true), stream, seed)
        val mixes = dailyPicks(tracks, null, true, day)
        assertEquals(DailyStation.entries.toSet(), mixes.keys)
        assertEquals(setOf(tracks[0], tracks[1]), mixes.getValue(DailyStation.Replay).toSet())
        assertEquals(tracks[2], mixes.getValue(DailyStation.Deep).first())
        assertTrue(mixes.values.flatten().none { it.online || it.video })
        val noHistory = dailyPicks(tracks, null, false, day)
        assertEquals(listOf(tracks[0]), noHistory.getValue(DailyStation.Replay))
        assertTrue(dailyPicks(tracks, Provider.YouTube, true, day).isEmpty())
        assertEquals(listOf(stream), dailyPicks(tracks, Provider.Audius, false, day).values.single())
        val many = List(100) { song("song$it", "artist$it") }
        val today = dailyPicks(many, null, true, day)
        assertEquals(today, dailyPicks(many, null, true, day))
        assertNotEquals(today, dailyPicks(many, null, true, day.plusDays(1)))
    }
}
