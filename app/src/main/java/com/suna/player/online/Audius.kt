package com.suna.player.online

import com.suna.player.data.StreamResult
import com.suna.player.data.coverEndpoint
import com.suna.player.data.streamResult
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import org.json.JSONObject

internal const val RESULT_LIMIT = 24

internal class CatalogError(val status: Int) : IOException()

internal fun searchEndpoint(query: String?): String {
    val route = if (query == null) "trending?time=week" else {
        val phrase = query.trim().take(120)
        require(phrase.isNotEmpty())
        "search?query=" + URLEncoder.encode(phrase, "UTF-8")
    }
    return "https://api.audius.co/v1/tracks/$route&limit=$RESULT_LIMIT&app_name=Suna"
}

private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)

/** Read only public full tracks. Discard links, tokens, user IDs and preview-only records. */
internal fun parseResults(json: String): List<StreamResult> {
    val rows = JSONObject(json).getJSONArray("data")
    val seen = hashSetOf<String>()
    return buildList {
        for (i in 0 until rows.length()) {
            if (size == RESULT_LIMIT) break
            val row = rows.optJSONObject(i) ?: continue
            if (!row.optBoolean("is_streamable") || row.optBoolean("is_stream_gated") ||
                row.optBoolean("is_unlisted") || row.optBoolean("is_delete") ||
                row.optBoolean("is_hidden") || row.optBoolean("is_scheduled_release") ||
                !row.isNull("stream_conditions") || row.optJSONObject("access")?.optBoolean("stream") != true ||
                (row.optJSONArray("access_authorities")?.length() ?: 0) > 0) continue
            // Keep a cover identifier only. Never follow an arbitrary URL supplied in a response.
            val art = row.optJSONObject("artwork")?.text("480x480")
                ?.substringAfter("/content/", "")?.substringBefore('/')
            val hit = streamResult(row.text("id"), row.text("title"), row.optJSONObject("user")?.text("name").orEmpty(),
                row.text("genre"), row.optLong("duration"), art) ?: continue
            if (seen.add(hit.item.uri)) add(hit)
        }
    }
}

/** Opening this object, showing the search page and typing text never start a request. */
internal class Audius(private val enabled: () -> Boolean) {
    private val covers = Dispatchers.IO.limitedParallelism(3)

    suspend fun find(query: String?): List<StreamResult> = withContext(Dispatchers.IO) {
        val bytes = read(searchEndpoint(query), "application/json", 1_500_000, Dispatchers.IO)
        ensureActive()
        parseResults(bytes.toString(Charsets.UTF_8))
    }

    suspend fun cover(id: String): ByteArray? {
        val url = coverEndpoint(id) ?: return null
        return read(url, "image/", 650_000, covers)
    }

    private suspend fun read(url: String, type: String, limit: Int, io: CoroutineDispatcher): ByteArray =
        suspendCancellableCoroutine { continuation ->
            io.dispatch(EmptyCoroutineContext) {
                if (!continuation.isActive) return@dispatch
                var connection: HttpsURLConnection? = null
                try {
                    if (!enabled()) throw IOException()
                    val request = URL(url).openConnection() as HttpsURLConnection
                    connection = request
                    request.connectTimeout = 8_000
                    request.readTimeout = 10_000
                    request.useCaches = false
                    request.instanceFollowRedirects = type == "image/"
                    request.setRequestProperty("User-Agent", "Suna/Android")
                    continuation.invokeOnCancellation {
                        Dispatchers.IO.dispatch(EmptyCoroutineContext) { request.disconnect() }
                    }
                    if (!continuation.isActive) return@dispatch
                    if (!enabled()) throw IOException()
                    val status = request.responseCode
                    if (status != 200) throw CatalogError(status)
                    if (request.contentLengthLong > limit || request.contentType?.startsWith(type, true) != true)
                        throw IOException()
                    val buffer = ByteArray(8192)
                    val bytes = ByteArrayOutputStream()
                    request.inputStream.use { input ->
                        while (continuation.isActive && enabled()) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            if (bytes.size() + count > limit) throw IOException()
                            bytes.write(buffer, 0, count)
                        }
                    }
                    if (!enabled()) throw IOException()
                    if (continuation.isActive) continuation.resume(bytes.toByteArray())
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } finally {
                    connection?.disconnect()
                }
            }
        }
}
