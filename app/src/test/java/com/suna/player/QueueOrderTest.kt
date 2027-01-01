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

    @Test fun restoringAgainAfterAFileDisappearsKeepsTheSameOccurrenceAndPosition() {
        val repeated = items[0]
        val other = items[1]
        val rows = listOf(QueueRow(0, "absent", 2), QueueRow(1, repeated.uri, 3),
            QueueRow(2, other.uri, 1), QueueRow(3, repeated.uri, 0))
        val saved = Playback(current = 3, position = 4200, shuffle = true)
        val byId = listOf(repeated, other).associateBy(Item::uri)
        val queue = checkNotNull(SavedPlayback(saved, rows).resolveQueue(byId, remember = true))
        assertTrue(queue.needsNewRanks)
        assertEquals(listOf(repeated, other, repeated), queue.items)
        assertEquals(2, queue.current)
        assertEquals(4200L, queue.position)
        assertEquals(listOf(2, 1, 0), queue.order)
        val next = SavedPlayback(saved.copy(current = queue.current), savedQueue(queue.items, queue.order!!))
        assertEquals(queue.copy(needsNewRanks = false), next.resolveQueue(byId, remember = true))
    }

    @Test fun aMissingCurrentFileNeverLendsItsPositionToTheNextTrack() {
        val byId = items.associateBy(Item::uri)
        val rows = listOf(QueueRow(0, "absent"), QueueRow(1, items[0].uri))
        val saved = SavedPlayback(Playback(position = 4200), rows)
        assertNull(saved.resolveQueue(emptyMap(), remember = true))
        val queue = checkNotNull(saved.resolveQueue(byId, remember = true))
        assertEquals(0, queue.current)
        assertEquals(0L, queue.position)
        assertNull(queue.order)
        val existing = saved.copy(state = saved.state.copy(current = 1))
        assertEquals(0L, existing.resolveQueue(byId, remember = false)?.position)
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
