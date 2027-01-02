package com.suna.player.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.Suna
import com.suna.player.data.Item
import com.suna.player.data.StreamResult
import com.suna.player.data.online
import com.suna.player.data.youtubeId
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max

data class Art(val bitmap: Bitmap?, val tint: Color? = null)

object Artwork {
    private val io = Dispatchers.IO.limitedParallelism(2)
    private val locks = Array(16) { Mutex() }
    private val cache = object : LruCache<String, Art>((Runtime.getRuntime().maxMemory() / 8)
        .coerceAtMost(28L * 1024 * 1024).toInt()) {
        override fun sizeOf(key: String, value: Art) = value.bitmap?.allocationByteCount ?: 8192
    }

    fun trim(hidden: Boolean) {
        // Visible covers have their own reference. Shed the oldest cache entries on running
        // memory pressure, then drop the rest once the UI leaves the screen.
        if (hidden) cache.evictAll() else cache.trimToSize(cache.size() / 2)
    }

    private fun decode(context: Context, uri: Uri, video: Boolean, size: Int, image: Boolean): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29 && (size <= 384 || image || video)) {
            try {
                return context.contentResolver.loadThumbnail(uri, Size(size, size), null)
            } catch (_: Exception) { /* Not every document provider implements thumbnails. */ }
        }
        if (image) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options = BitmapFactory.Options().apply {
                inSampleSize = Integer.highestOneBit(max(bounds.outWidth, bounds.outHeight) / size).coerceAtLeast(1)
            }
            return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }
        val extractor = MediaMetadataRetriever()
        return try {
            extractor.setDataSource(context, uri)
            val data = extractor.embeddedPicture
            if (data != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                val options = BitmapFactory.Options().apply {
                    inSampleSize = Integer.highestOneBit(max(bounds.outWidth, bounds.outHeight) / size).coerceAtLeast(1)
                }
                BitmapFactory.decodeByteArray(data, 0, data.size, options)
            } else if (video && Build.VERSION.SDK_INT >= 27) {
                extractor.getScaledFrameAtTime(500_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, size, size)
            } else if (video) extractor.frameAtTime else null
        } finally {
            extractor.release()
        }
    }

    private fun color(bitmap: Bitmap): Color? {
        if (bitmap.config == Bitmap.Config.HARDWARE) return null
        val pixels = bitmap.scale(12, 12, true)
        var red = 0f
        var green = 0f
        var blue = 0f
        var total = 0f
        for (x in 0..11) for (y in 0..11) {
            val c = Color(pixels.getPixel(x, y))
            val weight = .04f + maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)
            red += c.red * weight
            green += c.green * weight
            blue += c.blue * weight
            total += weight
        }
        return Color((red / total).coerceIn(0f, 1f), (green / total).coerceIn(0f, 1f), (blue / total).coerceIn(0f, 1f))
    }

    private fun decodeOnline(bytes: ByteArray, large: Boolean): Art? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) return null
        val sample = BitmapFactory.Options().apply {
            val target = if (large) 640 else 192
            inSampleSize = Integer.highestOneBit(max(bounds.outWidth, bounds.outHeight) / target).coerceAtLeast(1)
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, sample) ?: return null
        return Art(bitmap, color(bitmap))
    }

    // Only visible online results supply an image key. Restored players and widgets can use
    // cached covers but cannot initiate a request. All sizes of one track share a single lock.
    private suspend fun cover(app: Suna, uri: String, large: Boolean, image: String?): Art? {
        if (!app.onlineEnabled) return null
        val key = if (large) "$uri|large" else uri
        cache.get(key)?.let { return it }
        val generation = app.onlineSession
        fun enabled() = app.onlineEnabled && generation == app.onlineSession
        return withContext(io) {
            locks[uri.hashCode() and 15].withLock {
                cache.get(key)?.let { return@withLock it }
                if (!enabled()) return@withLock null
                try {
                    val stored = if (youtubeId(uri) == null) null else app.covers.read(uri)
                    val existing = stored?.let { decodeOnline(it, large) }
                    val art = when {
                        existing != null -> existing
                        image != null -> {
                            var lifetime = 0L
                            val bytes = app.music.cover(image) { headers, age ->
                                lifetime = coverLifetime(headers, age)
                            } ?: return@withLock null
                            ensureActive()
                            val fresh = decodeOnline(bytes, large) ?: return@withLock null
                            if (lifetime > 0 && enabled()) app.covers.write(uri, bytes, lifetime, ::enabled)
                            fresh
                        }
                        else -> return@withLock cache.get(uri)
                    }
                    ensureActive()
                    if (!enabled()) return@withLock null
                    art.also { cache.put(key, it) }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    internal suspend fun onlineCover(app: Suna, result: StreamResult): Art? {
        if (!result.item.online) return null
        return cover(app, result.item.uri, large = false, image = result.cover)
    }


    suspend fun get(context: Context, item: Item?, custom: String?, size: Int): Art {
        val uri = custom ?: item?.uri ?: return Art(null)
        if (custom == null && item?.online == true) {
            val app = context.applicationContext as? Suna ?: return Art(null)
            return cover(app, uri, large = size > 384, image = null) ?: Art(null)
        }
        if (!uri.startsWith("content://")) return Art(null)
        val key = uri + "|" + (item?.media?.modified ?: 0) + "|" + size
        cache.get(key)?.let { return it }
        return withContext(io) {
            locks[key.hashCode() and 15].withLock {
                cache.get(key) ?: try {
                    val bitmap = decode(context, uri.toUri(), item?.video == true, size, custom != null)
                    Art(bitmap, bitmap?.let(::color)).also { cache.put(key, it) }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    Art(null).also { cache.put(key, it) }
                }
            }
        }
    }
}

@Composable
fun rememberArt(item: Item?, size: Int = 384, custom: String? = null): Art {
    val context = LocalContext.current.applicationContext
    return key(item?.uri, item?.media?.modified, custom, size) {
        val art by produceState(Art(null)) { value = Artwork.get(context, item, custom, size) }
        art
    }
}

@Composable
fun Cover(
    item: Item?, modifier: Modifier, radius: Dp = 12.dp, pixels: Int = 192,
    custom: String? = null, fallback: Int = R.drawable.album_sleeve, art: Art? = null,
) {
    val image = (art ?: rememberArt(item, pixels, custom)).bitmap
    Box(modifier.clip(RoundedCornerShape(radius))) {
        if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(fallback), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
