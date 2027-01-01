package com.suna.player

import com.suna.player.data.*
import com.suna.player.playback.Checkpoint
import com.suna.player.playback.PendingPlayback
import com.suna.player.playback.PlaybackWriter
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class PlaybackWriterTest {
    private val items = listOf(Item(Media("content://suna/a", "lab", "a.flac", "Music", false)))

    private fun runWriterTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        withTimeout(5_000) {
            try {
                test()
            } finally {
                coroutineContext.cancelChildren()
            }
        }
    }

    @Test fun serviceRestartWaitsForTheFinalSeekWithoutBlockingANewerSave() = runWriterTest {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writes = mutableListOf<Checkpoint>()
        val writer = PlaybackWriter(this, persist = {
            entered.complete(Unit)
            release.await()
            writes.add(it)
        }, onFailure = { fail("Unexpected error") })
        writer.awaitPending()
        writer.save(items, Playback(), Resume("a", 0))
        entered.await()
        repeat(5_000) {
            writer.save(playback = Playback(position = it.toLong()), position = Resume("a", it.toLong()))
        }
        val restart = async(start = CoroutineStart.UNDISPATCHED) { writer.awaitPending() }
        assertFalse(restart.isCompleted)
        val widget = launch(start = CoroutineStart.UNDISPATCHED) { writer.awaitPending() }
        widget.cancelAndJoin()
        release.complete(Unit)
        restart.await()
        assertEquals(2, writes.size)
        assertSame(items, writes.first().queue)
        assertNull(writes.last().queue)
        assertEquals(4999L, writes.last().state?.position)
        assertEquals(Resume("a", 4999), writes.last().positions.single())
    }

    @Test fun finalCheckpointRetriesWithoutWaitingForAnotherPlayerEvent() = runWriterTest {
        var attempts = 0
        var saved: Checkpoint? = null
        val writer = PlaybackWriter(this, persist = {
            if (++attempts == 1) error("Busy")
            saved = it
        }, onFailure = { fail("Unexpected error") }, beforeRetry = {})
        writer.save(items, Playback(position = 8150), Resume("a", 8150), listOf(0))
        writer.awaitPending()
        assertEquals(2, attempts)
        assertEquals(8150L, saved?.state?.position)
        assertEquals(listOf(0), saved?.order)
    }

    @Test fun retryUsesANewerQueueClearAndKeepsOtherFilesPositions() = runWriterTest {
        var saved: Checkpoint? = null
        val failed = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writer = PlaybackWriter(this, persist = {
            if (!failed.isCompleted) error("Storage unavailable")
            saved = it
        }, onFailure = { fail("Unexpected error") }, beforeRetry = {
            failed.complete(Unit)
            release.await()
        })
        writer.save(items, Playback(position = 500), Resume("a", 500), listOf(0))
        failed.await()
        writer.save(emptyList(), Playback(), Resume("b", 9100))
        writer.save(position = Resume("a", 0))
        release.complete(Unit)
        writer.awaitPending()
        val snapshot = checkNotNull(saved)
        assertEquals(emptyList<Item>(), snapshot.queue)
        assertTrue(snapshot.order.isEmpty())
        assertEquals(Playback(), snapshot.state)
        assertEquals(setOf(Resume("a", 0), Resume("b", 9100)), snapshot.positions.toSet())
    }

    @Test fun persistentFailureStopsAfterOneRetryAndRetainsTheQueueForRecovery() = runWriterTest {
        var failed = 0
        var attempts = 0
        var saved: Checkpoint? = null
        val writer = PlaybackWriter(this, persist = {
            if (++attempts <= 2) error("Disk full")
            saved = it
        }, onFailure = { failed++ }, beforeRetry = {})
        writer.save(items, Playback(position = 75), Resume("a", 75))
        writer.awaitPending()
        assertEquals(2, attempts)
        assertEquals(1, failed)
        val held = writer.readPlayback { error("A failed queue replacement must not reuse disk ranks") }
        assertEquals(75L, held?.state?.position)
        assertEquals(items.single().uri, held?.rows?.single()?.uri)
        writer.save(playback = Playback(position = 85), position = Resume("a", 85))
        assertNull(writer.awaitPending())
        assertEquals(3, attempts)
        assertSame(items, saved?.queue)
        assertEquals(85L, saved?.state?.position)
        assertEquals(Resume("a", 85), saved?.positions?.single())
    }

    @Test fun failedSeekUsesCommittedRanksButFailedClearNeverResurrectsAnOldQueue() = runWriterTest {
        val writer = PlaybackWriter(this, persist = { error("Full") }, onFailure = {}, beforeRetry = {})
        val disk = SavedPlayback(Playback(), listOf(QueueRow(0, "a"), QueueRow(1, "a")))
        val seek = Playback(current = 1, position = 4400)
        writer.save(playback = seek, position = Resume("a", 4400))
        assertEquals(disk.copy(state = seek), writer.readPlayback { disk })
        writer.save(emptyList(), Playback(), null)
        assertEquals(SavedPlayback(Playback(), emptyList()), writer.readPlayback { disk })
    }

    @Test fun rapidPositionUpdatesKeepOneQueueAndTheLatestPositionOfEachSong() {
        val pending = PendingPlayback()
        pending.offer(items, Playback(), Resume("a", 150))
        repeat(5_000) { n ->
            pending.offer(null, Playback(position = n.toLong()), Resume("b", n.toLong()))
        }
        val snapshot = checkNotNull(pending.take())
        assertSame(items, snapshot.queue)
        assertEquals(4999L, snapshot.state?.position)
        assertEquals(listOf(Resume("a", 150), Resume("b", 4999)), snapshot.positions)
        assertNull(pending.take())
    }

    @Test fun aDelayedWriteCannotUndoAQueueClearOrANewerSeek() {
        val pending = PendingPlayback()
        pending.offer(items, Playback(), Resume("a", 2500))
        val failed = checkNotNull(pending.take())
        pending.offer(emptyList(), Playback(position = 0), Resume("a", 0))
        pending.restoreAfterFailure(failed)
        val snapshot = checkNotNull(pending.take())
        assertTrue(snapshot.queue!!.isEmpty())
        assertEquals(Resume("a", 0), snapshot.positions.single())
    }
}
