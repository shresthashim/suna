package com.suna.player

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.youtubeResult
import com.suna.player.online.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Small independent Ogg reader for the generated fixture and the saved file. */
private class OggRecording(data: ByteArray) {
    val packets = mutableListOf<ByteArray>()
    var finalPosition = 0L

    init {
        val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val packet = ByteArrayOutputStream()
        var flags = 0
        var page = 0
        while (buffer.hasRemaining()) {
            assertEquals(0x5367674f, buffer.int)
            assertEquals(0, buffer.get().toInt())
            flags = buffer.get().toInt()
            if (page == 0) assertEquals(2, flags)
            finalPosition = buffer.long
            buffer.int // Stream serial
            assertEquals(page++, buffer.int)
            buffer.int // Checksum
            val lengths = ByteArray(buffer.get().toInt() and 255).also { buffer.get(it) }
            for (lace in lengths) {
                val length = lace.toInt() and 255
                packet.write(data, buffer.position(), length)
                buffer.position(buffer.position() + length)
                if (length < 255) {
                    packets += packet.toByteArray()
                    packet.reset()
                }
            }
        }
        assertEquals(0, packet.size())
        assertEquals(4, flags and 4)
    }
}

internal fun verifyOpus(data: ByteArray) {
    val expected = OggRecording(audioSample("codecs/opus.opus"))
    val saved = OggRecording(data)
    assertEquals(expected.finalPosition, saved.finalPosition)
    assertEquals(expected.packets.size, saved.packets.size)
    assertTrue(saved.packets.size > 100)
    assertArrayEquals(expected.packets[0], saved.packets[0])
    val tags = saved.packets[1].decodeToString()
    assertTrue(tags.startsWith("OpusTags") && "TITLE=Amber light" in tags && "ARTIST=Mira" in tags)
    for (i in 2 until expected.packets.size) assertArrayEquals("Packet $i", expected.packets[i], saved.packets[i])
}

@RunWith(AndroidJUnit4::class)
class WebmAudioTest {
    private val fixture = AudioFixture()
    private val track = youtubeResult(fixture.id, "Amber light", "Mira", "", 2, null)!!.item

    @Test fun bothFormatsStartWithOneFullRequestEvenWhenTheRangeReaderIsAvailable() = runBlocking {
        for (type in listOf(OriginalType.Opus, OriginalType.M4a)) {
            val source = AudioFixture(parallel = true).apply { rangeStatus = 403 }
            val offer = source.client.inspect(source.uri)
            val file = offer.choose(offer.choices.single { it.type == type })
            assertFalse(file.parallel)
            val output = ByteArrayOutputStream()
            source.client.save(file, { copy -> copy(output) }) {}
            assertEquals(0, source.parts.get())
            assertEquals(1, source.fullRequests)
            assertEquals(2, source.players)
            if (type == OriginalType.Opus) verifyOpus(output.toByteArray())
            else assertArrayEquals(source.aac, output.toByteArray())
        }
    }

    @Test fun unsupportedRangesRestartOnceBeforeOpeningOneDestination() = runBlocking {
        for (code in listOf(200, 403, 416, 503)) {
            val source = AudioFixture(parallel = true).apply { rangeStatus = code }
            val client = source.client
            val file = client.inspect(source.uri).copy(parallel = true)
            val output = ByteArrayOutputStream()
            var writes = 0
            client.save(file, { copy -> writes++; copy(output) }) {}
            assertEquals(1, writes)
            assertEquals(3, source.players)
            assertTrue(source.parts.get() in 1..2)
            assertEquals(1, source.fullRequests)
            verifyOpus(output.toByteArray())
        }
    }

    @Test fun changedSourceAfterBothReadsResetsProgressAndSavesOnlyTheFreshCopy() = runBlocking {
        val source = AudioFixture(parallel = true).apply { changeVersionBetweenParts = true }
        val file = source.client.inspect(source.uri).copy(parallel = true)
        val progress = mutableListOf<Long>()
        val output = ByteArrayOutputStream()
        var writes = 0
        source.client.save(file, { copy ->
            assertEquals(1, source.fullRequests)
            writes++
            copy(output)
        }) { progress += it }
        assertEquals(2, source.parts.get())
        assertEquals(1, source.fullRequests)
        assertEquals(1, writes)
        assertEquals(1, progress.count { it == 0L })
        assertTrue(progress.first() in 1 until file.bytes)
        assertEquals(file.bytes, progress.last())
        verifyOpus(output.toByteArray())
    }

    @Test fun aDeniedFullRequestAfterRangeFailureCannotLoopOrPublish() = runBlocking {
        val source = AudioFixture(parallel = true).apply { rangeStatus = 403; status = 403 }
        val file = source.client.inspect(source.uri).copy(parallel = true)
        val failure = runCatching {
            source.client.save(file, { error("Unexpected destination") }) {}
        }.exceptionOrNull()
        assertEquals(403, (failure as? CatalogError)?.status)
        assertEquals(3, source.players)
        assertEquals(1, source.fullRequests)
    }

    @Test fun noRetryOnAuthRateLimitsOptOutOrADestinationErrorDuringParallelSave() = runBlocking {
        for (code in listOf(401, 429, 206)) {
            val source = AudioFixture(parallel = true).apply { rangeStatus = code }
            val file = source.client.inspect(source.uri).copy(parallel = true)
            var writes = 0
            val failure = runCatching {
                source.client.save(file, { copy ->
                    writes++
                    copy(ByteArrayOutputStream())
                    throw IOException("Storage failure")
                }) {}
            }.exceptionOrNull()
            assertTrue(failure is IOException)
            assertEquals(if (code == 206) 1 else 0, writes)
            assertEquals(2, source.players)
            assertEquals(0, source.fullRequests)
        }
        val source = AudioFixture(parallel = true)
        val file = source.client.inspect(source.uri).copy(parallel = true)
        val failure = runCatching {
            source.client.save(file, { error("Unexpected destination") }) { source.enabled = false }
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(2, source.players)
    }

    @Test fun chooseOpusAndRetryOnlyBeforeTheFirstWrite() = runBlocking {
        val client = fixture.client
        val file = client.inspect(fixture.uri)
        assertEquals(OriginalType.Opus, file.type)
        assertEquals(listOf(OriginalType.Opus, OriginalType.M4a), file.choices.map { it.type })
        assertEquals(0, fixture.opens)
        fixture.nextStatus = 503
        var writes = 0
        var bytes = 0L
        val saved = ByteArrayOutputStream()
        client.save(file, { copy -> writes++; copy(saved) }) { bytes = it }
        assertEquals(3, fixture.players)
        assertEquals(1, writes)
        assertEquals(2, fixture.opens)
        assertEquals(fixture.opus.size.toLong(), bytes)
        verifyOpus(saved.toByteArray())
    }

    @Test fun writeFailureAndExplicitRejectionNeverOpenASecondFile() = runBlocking {
        val client = fixture.client
        val file = client.inspect(fixture.uri)
        var writes = 0
        for (code in listOf(200, 403, 404)) {
            fixture.status = code
            val failure = runCatching {
                client.save(file, { copy ->
                    writes++
                    copy(ByteArrayOutputStream())
                    throw IOException()
                }) {}
            }.exceptionOrNull()
            assertTrue(failure is IOException)
        }
        fixture.enabled = false
        assertTrue(runCatching { client.save(file, { writes++ }) {} }.isFailure)
        assertEquals(1, writes)
        assertEquals(3, fixture.opens)
    }

    @Test fun persistentServiceErrorStopsAfterOneFreshRequest() = runBlocking {
        val file = fixture.client.inspect(fixture.uri)
        fixture.status = 503
        val failure = runCatching {
            fixture.client.save(file, { error("Unexpected write") }) {}
        }.exceptionOrNull()
        assertEquals(503, (failure as? CatalogError)?.status)
        assertEquals(2, fixture.opens)
    }

    @Test fun rejectOtherContainersExtraTracksTruncationAndCancellation() {
        fun read(data: ByteArray, expected: Long = data.size.toLong(), active: () -> Boolean = { true }) {
            saveOpus(AudioInput(data.inputStream(), expected, active) {}, ByteArrayOutputStream(), track)
        }
        val opus = fixture.opus
        assertThrows(DownloadUnavailable::class.java) { read(fixture.aac) }
        assertThrows(DownloadUnavailable::class.java) { read(audioSample("codecs/webm.webm")) }
        assertThrows(IOException::class.java) { read(opus.copyOf(opus.size / 2), opus.size.toLong()) }
        assertThrows(OriginalTooLarge::class.java) { read(opus, MAX_ORIGINAL + 1) }
        var checks = 0
        assertThrows(IOException::class.java) { read(opus) { ++checks < 12 } }
    }
}
