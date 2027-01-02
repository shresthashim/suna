package com.suna.player

import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.online.AudioRanges
import com.suna.player.online.Http
import com.suna.player.online.MIN_RANGE_BYTES
import com.suna.player.online.YouTubeAudio
import java.net.URL
import java.nio.ByteBuffer
import java.security.cert.Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal fun audioSample(path: String) =
    InstrumentationRegistry.getInstrumentation().context.assets.open(path).use { it.readBytes() }

/** Use the real format selector and HTTP reader with synthetic content. No socket is opened. */
internal class AudioFixture(
    parallel: Boolean = false,
    private val withPlaylist: Boolean = false,
    largeM4a: Boolean = false,
) {
    val id = "onlineSong1"
    val uri = "youtube:$id"
    val opus by lazy { audioSample("transfer/opus.webm") }
    // A legal, empty MP4 free-space box puts the small fixture above the real parallel threshold.
    val aac by lazy {
        val bytes = audioSample("codecs/aac.m4a")
        if (!largeM4a) bytes else ByteBuffer.allocate(bytes.size + MIN_RANGE_BYTES.toInt()).apply {
            put(bytes)
            putInt(remaining())
            put("free".toByteArray())
        }.array()
    }
    val adts by lazy { audioSample("codecs/adts.aac") }
    private val base = "https://media.googlevideo.com/videoplayback?item="
    private val playlist = "https://manifest.googlevideo.com/api/manifest/hls_playlist"
    private val segment = "https://media.googlevideo.com/videoplayback/id/audio"
    var mediaList = "#EXTM3U\n#EXT-X-TARGETDURATION:3\n#EXTINF:2.438,\n$segment/0\n#EXT-X-ENDLIST"
    var segmentStatus = 200
    var segmentData: ByteArray? = null
    val manifests = AtomicInteger()
    val segments = AtomicInteger()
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
        if (withPlaylist && url.toString().startsWith("$playlist/")) {
            manifests.incrementAndGet()
            val text = when (url.toString()) {
                "$playlist/master" -> "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,DEFAULT=YES,URI=\"$playlist/audio\""
                "$playlist/audio" -> mediaList
                else -> error("Unknown playlist")
            }
            return@Http Response(url, 200, "application/vnd.apple.mpegurl", text.toByteArray())
        }
        if (withPlaylist && url.toString() == "$segment/0") {
            segments.incrementAndGet()
            return@Http Response(url, segmentStatus, "audio/aac", segmentData ?: adts)
        }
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
            .put("streamingData", JSONObject().apply {
                put("adaptiveFormats", JSONArray()
                    .put(format("mp4", "mp4a.40.2", aac.size, 72_000))
                    .put(format("webm", "opus", opus.size, 128_000)))
                if (withPlaylist) put("hlsManifestUrl", "$playlist/master")
            })
    }, transport, ranges) { enabled }

    val playback by lazy { com.suna.player.online.MusicPlayback(client, transport) { enabled } }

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
