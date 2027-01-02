package com.suna.player.design

import com.suna.player.data.youtubeId
import java.io.*
import java.security.MessageDigest

/** Cache only explicitly fresh thumbnails. This is a private, optional acceleration for visible artwork. */
internal fun coverLifetime(control: String?, age: String?): Long {
    val rules = control?.lowercase()?.split(',')?.map { it.trim() } ?: return 0
    if (rules.any { it.substringBefore('=').trim() in setOf("no-store", "no-cache", "private") }) return 0
    val raw = rules.singleOrNull { it.substringBefore('=').trim() == "max-age" } ?: return 0
    val limit = raw.substringAfter('=').trim().trim('"').toLongOrNull()?.takeIf { it > 0 } ?: return 0
    val used = if (age == null) 0 else age.toLongOrNull()?.takeIf { it >= 0 } ?: return 0
    return (limit - used).coerceIn(0, 7 * 86400) * 1000
}

/** IO threads only. The key is a digest of an opaque recording ID, never an image URL. */
internal class CoverDisk(
    private val root: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val limit: Long = 16L * 1024 * 1024,
    private val capacity: Int = 256,
) {
    private var swept = false

    private fun path(uri: String): File? {
        val id = youtubeId(uri) ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).toHexString()
        return File(root, digest)
    }

    @Synchronized
    fun read(uri: String): ByteArray? {
        val file = path(uri) ?: return null
        return try {
            if (!swept) trim()
            if (!file.isFile) return null
            val remaining = file.length() - 16
            require(remaining in 1..MAX_IMAGE)
            DataInputStream(file.inputStream().buffered()).use { stream ->
                val created = stream.readLong()
                val valid = stream.readLong()
                require(valid in 1..MAX_LIFETIME && now() - created in 0 until valid)
                ByteArray(remaining.toInt()).also { stream.readFully(it) }
            }
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    @Synchronized
    fun write(uri: String, image: ByteArray, lifetime: Long, enabled: () -> Boolean = { true }) {
        val file = path(uri) ?: return
        if (lifetime <= 0 || image.size !in 1..MAX_IMAGE || !enabled()) return
        val temp = File(root, ".part")
        try {
            if (!root.isDirectory && !root.mkdirs()) return
            DataOutputStream(temp.outputStream().buffered()).use {
                it.writeLong(now())
                it.writeLong(lifetime.coerceAtMost(MAX_LIFETIME))
                it.write(image)
            }
            if (enabled() && temp.renameTo(file)) trim()
        } catch (_: IOException) {
            // Cache pressure must not affect the visible image.
        } finally {
            temp.delete()
        }
    }

    private fun trim() {
        val instant = now()
        var total = 0L
        var kept = 0
        val files = root.listFiles().orEmpty().map { it to it.lastModified() }.sortedByDescending { it.second }
        for ((file, modified) in files) {
            val length = file.length()
            if (file.name.length != 64 || instant - modified >= MAX_LIFETIME ||
                length !in 17..(MAX_IMAGE + 16) || total + length > limit || kept >= capacity) {
                file.delete()
            } else {
                total += length
                kept++
            }
        }
        swept = true
    }

    @Synchronized
    fun clear() {
        root.listFiles()?.forEach { it.delete() }
        root.delete()
        swept = false
    }

    private companion object {
        const val MAX_IMAGE = 650_000L
        const val MAX_LIFETIME = 7 * 86_400_000L
    }
}
