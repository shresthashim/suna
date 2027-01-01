package com.suna.player

import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.online.AudioRanges
import com.suna.player.online.Http
import com.suna.player.online.YouTubeAudio
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal fun audioSample(path: String) =
    InstrumentationRegistry.getInstrumentation().context.assets.open(path).use { it.readBytes() }

/** Use the real format selector and HTTP reader with synthetic content. No socket is opened. */
internal class AudioFixture(parallel: Boolean = false) {
    val id = "onlineSong1"
    val uri = "youtube:$id"
    val opus = audioSample("transfer/opus.webm")
    val aac = audioSample("codecs/aac.m4a")
    private val base = "https://media.googlevideo.com/videoplayback?item="
    private val details = JSONObject().put("videoId", id).put("lengthSeconds", "2")
        .put("title", "Amber light").put("author", "Mira")

    private fun format(type: String, codec: String, bytes: Int, bitrate: Int) = JSONObject()
        .put("mimeType", "audio/$type; codecs=\"$codec\"").put("url", base + type)
        .put("contentLength", bytes).put("averageBitrate", bitrate)

    var status = 200
    @Volatile var enabled = true
    var nextStatus: Int? = null
    var rangeStatus = 206
    var changeVersionBetweenParts = false
    private val full = AtomicInteger()
    val fullRequests get() = full.get()
    val opens get() = fullRequests + parts.get()
    val parts = AtomicInteger()
    var players = 0

    private val transport = Http({ enabled }) { url ->
        val response = nextStatus ?: status
        nextStatus = null
        val (mime, data) = when (url.query) {
            "item=webm" -> "audio/webm" to opus
            "item=mp4" -> "audio/mp4" to aac
            else -> error("Unexpected source")
        }
        object : Response(url, response, mime, data) {
            private val range by lazy {
                val header = getRequestProperty("Range")
                if (header == null) {
                    full.incrementAndGet()
                    null
                } else {
                    parts.incrementAndGet()
                    val (a, b) = header.removePrefix("bytes=").split("-")
                    a.toInt()..b.toInt()
                }
            }
            override fun getResponseCode() = if (range == null) response else rangeStatus
            override fun getHeaderField(key: String?): String? = when (key) {
                "ETag" -> if (changeVersionBetweenParts && (range?.first ?: 0) > 0) "\"changed\"" else "\"fixture\""
                "Content-Range" -> range?.let { "bytes ${it.first}-${it.last}/${data.size}" }
                else -> null
            }
            override fun getContentLengthLong() = range?.count()?.toLong() ?: super.getContentLengthLong()
            override fun getInputStream() = range?.let { data.copyOfRange(it.first, it.last + 1).inputStream() }
                ?: super.getInputStream()
        }
    }

    // Use the same two-request path with the small packet fixtures that ship only in the test APK.
    private val ranges = if (parallel) AudioRanges(2) {
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    } else null

    val client = YouTubeAudio({ selected ->
        check(selected == id)
        players++
        JSONObject().put("playabilityStatus", JSONObject().put("status", "OK"))
            .put("videoDetails", details)
            .put("streamingData", JSONObject().put("adaptiveFormats", JSONArray()
                .put(format("mp4", "mp4a.40.2", aac.size, 72_000))
                .put(format("webm", "opus", opus.size, 128_000))))
    }, transport, ranges) { enabled }

    open class Response(url: URL, val status: Int, val mime: String, val bytes: ByteArray) :
        HttpsURLConnection(url) {
        override fun getResponseCode() = status
        override fun getContentType() = mime
        override fun getContentLengthLong() = bytes.size.toLong()
        override fun getInputStream() = bytes.inputStream()
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun connect() = error("Unexpected network connection")
        override fun getCipherSuite() = error("Unexpected TLS call")
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }
}
