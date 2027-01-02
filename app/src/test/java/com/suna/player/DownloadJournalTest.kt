package com.suna.player

import com.suna.player.data.*
import com.suna.player.downloads.*
import com.suna.player.online.OriginalType
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class DownloadJournalTest {
    private val item = youtubeResult("onlineSong1", "पहाड", "Mira", "Album", 87, "unused")!!.item
    private val first = PendingSong(item, OriginalType.Opus, true)
    private val second = PendingSong(streamResult("sample", "Rain", "Mira", "", 100, null)!!.item, null, false)

    @Test fun interruptedSavesKeepOnlyTheIdentityLabelsAndChoice() {
        val bytes = encodePending(listOf(first, second, first))
        val recovered = decodePending(bytes)
        assertEquals(2, recovered.size)
        assertEquals(item.title, recovered.first().item.title)
        assertEquals(item.uri, recovered.first().item.uri)
        assertEquals(second.item.uri, recovered.last().item.uri)
        assertFalse(bytes.toString(Charsets.UTF_8).contains("Rain"))
        assertEquals(OriginalType.Opus, recovered.first().format)
        assertTrue(recovered.first().fast)
        assertNull(recovered.last().format)
        assertTrue(recovered.all { it.item.needsDetails })
        assertFalse(bytes.toString(Charsets.UTF_8).contains("Album"))
        assertThrows(IllegalArgumentException::class.java) {
            PendingSong(Item(item.media.copy(uri = "content://local/track")), null, false)
        }
    }

    @Test fun staleAndFutureLabelsExpireWhileTheSongAndFormatCanStillBeRestarted() {
        val bytes = encodePending(listOf(first))
        for (now in listOf(first.addedAt - 1, first.addedAt + TITLE_LIFETIME_MS)) {
            val recovered = decodePending(bytes, now).single()
            assertNotEquals(item.title, recovered.item.title)
            assertEquals(item.uri, recovered.item.uri)
            assertEquals(first.format, recovered.format)
            assertEquals(first.addedAt, recovered.addedAt)
        }
    }

    @Test fun discardOversizedTruncatedAndUnrecognizedEntries() {
        val data = encodePending(listOf(first))
        for (length in data.indices) assertTrue(decodePending(data.copyOf(length)).isEmpty())
        assertTrue(decodePending(data + 0.toByte()).isEmpty())
        for (count in listOf(-1, QUEUE_LIMIT + 1, Int.MAX_VALUE)) {
            ByteBuffer.wrap(data).putInt(4, count)
            assertTrue(decodePending(data).isEmpty())
        }
        assertThrows(IllegalArgumentException::class.java) { encodePending(List(QUEUE_LIMIT + 1) { first }) }
        assertTrue(decodePending(ByteArray(97 * 1024)).isEmpty())
    }
}
