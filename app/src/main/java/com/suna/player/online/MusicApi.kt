package com.suna.player.online

import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Two fixed API origins. Public catalog requests never contain a local recording or a saved query. */
internal class MusicApi(private val http: Http, private val enabled: () -> Boolean) {
    private val session = Mutex()
    private val generation = AtomicLong()
    @Volatile private var visitor: String? = null

    fun clear() {
        generation.incrementAndGet()
        visitor = null
    }

    suspend fun catalog(action: String, payload: JSONObject): JSONObject {
        require(action in setOf("search", "browse", "next", "music/get_queue"))
        return post("https://music.youtube.com", action, "WEB_REMIX", "1.20250219.01.00", payload)
    }

    /** The anonymous playback session stays in memory and ends with online mode. */
    suspend fun player(id: String): JSONObject {
        require(com.suna.player.data.videoIdPattern.matches(id))
        val before = generation.get()
        val token = session.withLock {
            visitor ?: post("https://www.youtube.com", "visitor_id", "VISIONOS", "1.02", JSONObject())
                .optJSONObject("responseContext")?.optString("visitorData")
                ?.takeIf { it.length in 1..2048 && it.all { c -> c.code in 33..126 } }
                ?.also { if (generation.get() == before && enabled()) visitor = it }
                ?: throw IOException("Missing playback session")
        }
        if (generation.get() != before || !enabled()) throw IOException("Online playback disabled")
        val result = post("https://www.youtube.com", "player", "VISIONOS", "1.02",
            JSONObject().put("videoId", id), token)
        if (generation.get() != before || !enabled()) throw IOException("Online playback disabled")
        return result
    }

    private suspend fun post(
        origin: String, action: String, name: String, version: String, payload: JSONObject, visitor: String? = null,
    ): JSONObject {
        val client = JSONObject().put("hl", "en").put("clientName", name).put("clientVersion", version)
        if (visitor != null) client.put("visitorData", visitor)
        val bytes = payload.put("context", JSONObject().put("client", client)).toString().toByteArray()
        val data = http.bytes("$origin/youtubei/v1/$action?prettyPrint=false", 3_500_000,
            listOf("application/json")) { connection ->
            connection.requestMethod = "POST"
            connection.setRequestProperty("Origin", origin)
            connection.setRequestProperty("Content-Type", "application/json")
            if (visitor != null) connection.setRequestProperty("X-Goog-Visitor-Id", visitor)
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
        }
        return JSONObject(data.toString(Charsets.UTF_8))
    }
}
