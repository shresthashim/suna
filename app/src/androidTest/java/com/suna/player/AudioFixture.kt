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
    var nextStatus: Int? = null
    var opens = 0
    var players = 0

    private val transport = Http({ enabled }) { url ->
        opens++
        val response = nextStatus ?: status
        nextStatus = null
        when (url.query) {
            "item=webm" -> Response(url, response, "audio/webm", opus)
            "item=mp4" -> Response(url, response, "audio/mp4", aac)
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
    }, transport) { enabled }

    class Response(url: URL, val status: Int, val mime: String, val bytes: ByteArray) :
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
