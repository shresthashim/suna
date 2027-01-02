package com.suna.player.online

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*

internal open class CatalogError(val status: Int) : IOException()

/** Only protocol clients construct URLs. Cancel the connection even while a read is blocked. */
internal class Http(private val enabled: () -> Boolean, private val open: (URL) -> HttpsURLConnection) {
    constructor(enabled: () -> Boolean) : this(enabled, { it.openConnection() as HttpsURLConnection })

    suspend fun <T> request(
        url: String,
        io: CoroutineDispatcher = Dispatchers.IO,
        block: (HttpsURLConnection, () -> Boolean) -> T,
    ): T = suspendCancellableCoroutine { continuation ->
        io.dispatch(EmptyCoroutineContext) {
            if (!continuation.isActive) return@dispatch
            var connection: HttpsURLConnection? = null
            try {
                if (!enabled()) throw IOException()
                val request = open(URL(url))
                connection = request
                request.connectTimeout = 8_000
                request.readTimeout = 10_000
                request.useCaches = false
                request.instanceFollowRedirects = false
                request.setRequestProperty("User-Agent", "Suna/" + com.suna.player.BuildConfig.VERSION_NAME + " (https://github.com/shresthashim/suna)")
                continuation.invokeOnCancellation {
                    Dispatchers.IO.dispatch(EmptyCoroutineContext) { request.disconnect() }
                }
                if (!continuation.isActive) return@dispatch
                if (!enabled()) throw IOException()
                val result = block(request) { continuation.isActive && enabled() }
                if (!enabled()) throw IOException()
                if (continuation.isActive) continuation.resume(result)
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resumeWithException(error)
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun read(
        url: String, limit: Int, type: String = "application/json", io: CoroutineDispatcher = Dispatchers.IO,
    ) = bytes(url, limit, listOf(type), io) { it.instanceFollowRedirects = type == "image/" }

    suspend fun bytes(
        url: String,
        limit: Int,
        types: List<String>,
        io: CoroutineDispatcher = Dispatchers.IO,
        response: (HttpsURLConnection) -> Unit = {},
        configure: (HttpsURLConnection) -> Unit = {},
    ) = request(url, io) { request, active ->
        configure(request)
        if (!active()) throw IOException()
        val status = request.responseCode
        if (status != 200) throw CatalogError(status)
        if (request.contentLengthLong > limit || types.none { request.contentType?.startsWith(it, true) == true })
            throw IOException()
        response(request)
        val buffer = ByteArray(8192)
        val bytes = ByteArrayOutputStream()
        request.inputStream.use { input ->
            while (active()) {
                val count = input.read(buffer)
                if (count == -1) break
                if (bytes.size() + count > limit) throw IOException()
                bytes.write(buffer, 0, count)
            }
        }
        if (!active()) throw IOException()
        bytes.toByteArray()
    }
}
