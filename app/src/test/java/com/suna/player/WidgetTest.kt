package com.suna.player

import com.suna.player.data.*
import com.suna.player.domain.parseLyrics
import com.suna.player.launcher.widgetLine
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WidgetTest {
    private fun track(i: Int) = Item(Media("content://test/$i", "store:external:audio",
        "$i.mp3", "Music", false, artist = "Artist " + i % 4))

    @Test fun dailyMixIsStableAndBounded() {
        val tracks = (0..112).map(::track)
        val day = LocalDate.of(2026, 12, 29)
        val first = dailyMix(tracks, day)
        assertEquals(30, first.distinct().size)
        assertEquals(first, dailyMix(tracks, day))
        assertNotEquals(first, dailyMix(tracks, day.plusDays(1)))
        assertTrue(dailyMix(emptyList(), day).isEmpty())
    }

    @Test fun favoritesDoNotFallBackToAnotherCollection() {
        val item = track(0)
        val liked = item.copy(mark = item.mark.copy(favorite = true))
        assertEquals(listOf(liked), Library(listOf(track(1), liked)).quickMix(FAVORITES, null, emptyList()).tracks)
        assertTrue(Library(listOf(item)).quickMix(FAVORITES, null, emptyList()).tracks.isEmpty())
    }

    @Test fun playlistHonorsOrderAndRejectsStaleEntries() {
        val playlist = Mix("a", "Walk", "content://cover")
        val items = (1..3).map(::track)
        val library = Library(items)
        val members = listOf(Entry("a", items[2].uri, 0), Entry("a", "missing", 1),
            Entry("a", items[0].uri, 2), Entry("b", items[1].uri, 3))
        val result = library.quickMix("a", playlist, members)
        assertEquals("Walk", result.title)
        assertEquals("content://cover", result.cover)
        assertEquals(listOf(items[2], items[0]), result.tracks)
        assertTrue(library.quickMix("a", null, members).tracks.isEmpty())
        assertTrue(library.quickMix("a", playlist.copy(id = "b"), members).tracks.isEmpty())
    }

    @Test fun lyricPreviewFollowsSeeksAndBoundsText() {
        val lines = parseLyrics("[offset:100]\n[00:02.00]One\n[00:05.00]Two")
        assertEquals("One", lines.widgetLine(0))
        assertEquals("Two", lines.widgetLine(5100))
        assertEquals("One", lines.widgetLine(5099))
        assertEquals("सुन", parseLyrics("सुन\nTwo").widgetLine(9999))
        assertNull(parseLyrics("").widgetLine(0))
        assertEquals(256, parseLyrics("a".repeat(512)).widgetLine(0)?.length)
    }
}
