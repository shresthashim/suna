package com.suna.player

import com.suna.player.data.*
import com.suna.player.playback.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class QueueOrderTest {
    private val items = List(8) { n ->
        Item(Media("content://repeated/" + (n % 2), "lab", "Part " + n, "Music", false, artist = "Artist " + n % 4))
    }

    @Test fun newShufflesKeepTheCurrentItemAtTheFrontByIndex() {
        for (smart in listOf(true, false)) for (first in items.indices) {
            val order = newOrder(items, smart, first)
            assertEquals(first, order.first())
            assertEquals(items.indices.toList(), order.sorted())
        }
    }

    @Test fun insertingAfterTheCurrentOccurrenceOrAtTheEndPreservesTheRestOfTheOrder() {
        val random = Random(102)
        for (n in 1..80) {
            val order = (0 until n).shuffled(random)
            for (current in order) for (next in listOf(true, false)) {
                val at = if (next) current + 1 else n
                val expansion = insertInOrder(order, current, at, 3, next)
                val expected = order.map { if (it >= at) it + 3 else it }.toMutableList()
                expected.addAll(if (next) order.indexOf(current) + 1 else n, listOf(at, at + 1, at + 2))
                assertEquals(expected, expansion)
                assertEquals((0 until n + 3).toList(), expansion.sorted())
            }
        }
    }

    @Test fun shuffledQueueSurvivesDuplicateUrisMissingFilesAndCoalescedWrites() {
        val order = listOf(7, 3, 1, 4, 0, 6, 2, 5)
        val pending = PendingPlayback()
        pending.offer(items, Playback(shuffle = true), null, order)
        pending.offer(null, Playback(current = 7, shuffle = true), Resume(items[7].uri, 1500))
        val batch = checkNotNull(pending.take())
        val rows = savedQueue(batch.queue!!, batch.order)
        assertEquals(order, restoredOrder(rows))
        val available = rows.filter { it.rank !in setOf(1, 4) }
        assertEquals(listOf(7, 3, 0, 6, 2, 5), restoredOrder(available)!!.map { available[it].rank })
        val state = Transport(items, index = 3, shuffle = true, order = order)
        assertEquals(1, state.displayedIndex)
        assertEquals(state.current, state.inPlayOrder()[state.displayedIndex])
        pending.offer(items, Playback(), null)
        pending.restoreAfterFailure(batch)
        assertTrue(pending.take()!!.order.isEmpty())
        assertNull(restoredOrder(savedQueue(items, emptyList())))
    }
}
