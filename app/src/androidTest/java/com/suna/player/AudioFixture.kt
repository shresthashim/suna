package com.suna.player

import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.online.Http
import com.suna.player.online.YouTubeAudio
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal fun audioSample(path: String) =
    InstrumentationRegistry.getInstrumentation().context.assets.open(path).use { it.readBytes() }

/** Use the real format selector and HTTP reader with synthetic content. No socket is opened. */
internal class AudioFixture {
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
    var enabled = true
    var fallbackCalls = 0
    var opens = 0
    var players = 0

    private val transport = Http({ enabled }) { url ->
        opens++
        when (url.query) {
            "item=webm" -> Response(url, status, "audio/webm", opus)
            "item=mp4" -> Response(url, status, "audio/mp4", aac)
            "item=retry" -> Response(url, 200, "audio/webm", opus)
            else -> error("Unexpected source")
        }
    }

    val client = YouTubeAudio({ selected ->
        check(selected == id)
        players++
        JSONObject().put("playabilityStatus", JSONObject().put("status", "OK"))
            .put("videoDetails", details)
            .put("streamingData", JSONObject().put("adaptiveFormats", JSONArray()
                .put(format("mp4", "mp4a.40.2", aac.size, 72_000))
                .put(format("webm", "opus", opus.size, 128_000))))
    }, { selected ->
        check(selected == id)
        fallbackCalls++
        JSONObject().put("id", id).put("seconds", 2).put("title", "Amber light").put("artist", "Mira")
            .put("formats", JSONArray().put(JSONObject().put("kind", "opus").put("url", base + "retry")
                .put("bytes", opus.size).put("bitrate", 128_000))).toString()
    }, transport) { enabled }

    private class Response(url: URL, val status: Int, val mime: String, val bytes: ByteArray) :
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
