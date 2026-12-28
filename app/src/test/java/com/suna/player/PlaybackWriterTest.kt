package com.suna.player

import com.suna.player.data.*
import com.suna.player.playback.PendingPlayback
import org.junit.Assert.*
import org.junit.Test

class PlaybackWriterTest {
    private val items = listOf(Item(Media("content://suna/a", "lab", "a.flac", "Music", false)))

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
