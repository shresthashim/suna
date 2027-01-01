package com.suna.player

import com.suna.player.online.*
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AudioRangesTest {
    @get:Rule val scratch = TemporaryFolder()

    private val bytes = ByteArray(300_001) { (it * 17 + it / 1000).toByte() }
    private val size = bytes.size.toLong()
    private val source = AudioFile("https://media.googlevideo.com/videoplayback?id=fixture",
        DownloadFormat(OriginalType.M4a, size, 128000))
    private val ranges = AudioRanges { scratch.root }

    private inner class Response(url: URL) : HttpsURLConnection(url) {
        private val bounds by lazy {
            check(getRequestProperty("Accept-Encoding") == "identity")
            check(!instanceFollowRedirects)
            val (a, b) = getRequestProperty("Range").removePrefix("bytes=").split("-").map(String::toInt)
            a..b
        }
        val start get() = bounds.first
        val end get() = bounds.last
        var status = 206
        var mime = "audio/mp4"
        var encoding: String? = null
        var tag: String? = "\"one\""
        var modified = 0L
        var issued = 0L
        var length: Long? = null
        var range: String? = null
        var change: (ByteArray) -> ByteArray = { it }
        var read: (ByteArray) -> InputStream = { it.inputStream() }
        var onClose: () -> Unit = {}

        override fun getResponseCode() = status
        override fun getHeaderField(name: String?) = when (name) {
            "Content-Range" -> range ?: "bytes $start-$end/$size"
            "ETag" -> tag
            else -> null
        }
        override fun getLastModified() = modified
        override fun getDate() = issued
        override fun getContentType() = mime
        override fun getContentEncoding() = encoding
        override fun getContentLengthLong() = length ?: (end - start + 1).toLong()
        override fun getInputStream() = read(change(bytes.copyOfRange(start, end + 1)))
        override fun connect() = error("No network")
        override fun disconnect() = onClose()
        override fun usingProxy() = false
        override fun getCipherSuite() = error("No TLS")
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    private fun http(configure: Response.() -> Unit = {}) = Http({ true }) { Response(it).apply(configure) }

    @Test fun bothRequestsOverlapAndTheSecondHalfCanFinishFirst() = runBlocking {
        val opened = CountDownLatch(2)
        val secondDone = CountDownLatch(1)
        val calls = AtomicInteger()
        val http = http {
            calls.incrementAndGet()
            read = { data ->
                opened.countDown()
                check(opened.await(5, TimeUnit.SECONDS))
                if (start == 0) {
                    check(end == 149_999)
                    check(secondDone.await(5, TimeUnit.SECONDS))
                } else {
                    check(start == 150_000 && end == 300_000)
                    onClose = { secondDone.countDown() }
                }
                data.inputStream()
            }
        }
        val progress = mutableListOf<Long>()
        var writes = 0
        assertTrue(ranges.transfer(http, source, { progress += it }) {
            writes++
            assertArrayEquals(bytes, it.readBytes())
        })
        assertEquals(2, calls.get())
        assertEquals(1, writes)
        assertEquals(size, progress.last())
        assertTrue(progress.size >= 2 && progress.zipWithNext().all { (a, b) -> a in 1 until b })
        assertTrue(scratch.root.list()!!.isEmpty())
    }

    @Test fun acceptsOlderMatchingDatesAndExactBodiesWithoutLengthHeaders() = runBlocking {
        val http = http { tag = null; modified = 1000; issued = 120_000; length = -1 }
        assertTrue(ranges.transfer(http, source, {}) { assertArrayEquals(bytes, it.readBytes()) })
    }

    @Test fun skipsTinyUnknownOversizeAndUnusableStorageBeforeOpeningASocket() = runBlocking {
        val offline = http { error("Unexpected request") }
        for (n in listOf(-1L, 0L, 255L * 1024, MAX_ORIGINAL + 1)) {
            val file = AudioFile(source.address, source.format.copy(bytes = n))
            assertFalse(ranges.transfer(offline, file, {}) { fail() })
        }
        val invalid = scratch.newFile()
        assertFalse(AudioRanges { invalid }.transfer(offline, source, {}) { fail() })
    }

    @Test fun neverJoinsMissingShiftedCorruptOrUnverifiableRanges() {
        val invalid = listOf<Response.() -> Unit>(
            { status = 200 }, { status = 416 }, { status = 400 }, { status = 403 },
            { range = "" }, { range = "bytes 0-149999/300000" },
            { range = "bytes 1-150000/300001" }, { range = "bytes 0-149999/*" },
            { length = 100 }, { mime = "audio/webm" }, { encoding = "gzip" },
            { change = { it.copyOf(it.size - 1) } }, { length = -1; change = { it + 0.toByte() } },
            { tag = null }, { tag = "W/\"one\"" }, { tag = "\"broken\"\"" },
            { tag = null; issued = 1000; modified = 999 },
        )
        for ((index, configure) in invalid.withIndex()) {
            assertThrows("case $index", RangeUnavailable::class.java) {
                runBlocking { ranges.transfer(http(configure), source, {}) { fail() } }
            }
            assertTrue(scratch.root.list()!!.isEmpty())
        }
    }

    @Test fun twoIndividuallyValidResponsesMustIdentifyTheSameVersion() {
        for (byDate in listOf(true, false)) {
            val count = AtomicInteger()
            val http = http {
                if (byDate) {
                    tag = null
                    modified = count.incrementAndGet() * 1000L
                    issued = 120_000
                } else tag = "\"${count.incrementAndGet()}\""
            }
            assertThrows(RangeUnavailable::class.java) {
                runBlocking { ranges.transfer(http, source, {}) { fail() } }
            }
        }
    }

    @Test fun serverRefusalsAndBackoffSignalsRemainVisibleToTheCaller() {
        for (code in listOf(401, 404, 429, 503)) {
            val failure = assertThrows(CatalogError::class.java) {
                runBlocking { ranges.transfer(http { status = code }, source, {}) { fail() } }
            }
            assertEquals(code, failure.status)
        }
    }

    @Test fun cancellationDisconnectsBothBlockedReadsAndRemovesTheScratchFile() = runBlocking {
        val reading = CountDownLatch(2)
        val closed = CountDownLatch(2)
        val http = http {
            val release = CountDownLatch(1)
            onClose = { if (release.count > 0) { release.countDown(); closed.countDown() } }
            read = { data ->
                object : ByteArrayInputStream(data) {
                    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                        reading.countDown()
                        check(release.await(5, TimeUnit.SECONDS))
                        return -1
                    }
                }
            }
        }
        val job = launch(Dispatchers.Default) { ranges.transfer(http, source, { fail() }) { fail() } }
        assertTrue(reading.await(5, TimeUnit.SECONDS))
        job.cancelAndJoin()
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertTrue(scratch.root.list()!!.isEmpty())
    }

    @Test fun aDestinationFailureNeverBecomesAPartialRequestRetry() {
        val failed = IOException("full")
        val thrown = assertThrows(IOException::class.java) {
            runBlocking { ranges.transfer(http(), source, {}) { throw failed } }
        }
        // Coroutine stack recovery may copy an exception while retaining its type and message.
        assertEquals(IOException::class.java, thrown.javaClass)
        assertEquals(failed.message, thrown.message)
        assertTrue(scratch.root.list()!!.isEmpty())
    }
}
