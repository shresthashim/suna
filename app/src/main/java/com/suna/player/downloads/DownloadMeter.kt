package com.suna.player.downloads

import com.suna.player.domain.fileSize

internal data class DownloadReading(
    val bytes: Long = 0,
    val bytesPerSecond: Long = 0,
    val secondsLeft: Long? = null,
) {
    val rateLabel get() = if (bytesPerSecond < 1_000) "$bytesPerSecond B/s" else fileSize(bytesPerSecond) + "/s"
    val timeLabel get() = secondsLeft?.let { seconds ->
        when {
            seconds < 60 -> "$seconds s left"
            seconds < 3600 -> "${seconds / 60} min ${seconds % 60} s left"
            else -> "${seconds / 3600} h ${seconds / 60 % 60} min left"
        }
    }
}

/** One meter per save. Both workers already report a single cumulative byte count. */
internal class DownloadMeter(private val total: Long) {
    private var at = -1L
    private var count = 0L
    private var speed = 0L

    fun read(bytes: Long, elapsedMs: Long): DownloadReading {
        // A zero starts the full-file fallback. Never count the abandoned parts twice.
        if (at < 0 || bytes <= 0 || bytes < count || elapsedMs < at) {
            at = if (bytes == 0L) -1L else elapsedMs
            count = bytes
            speed = 0
        }
        val span = elapsedMs - at
        if (bytes > count && span >= 500) {
            val recent = (bytes - count) * 1000 / span
            // Smooth bursts over a few seconds, but let long gaps replace the old estimate.
            val weight = span.coerceAtMost(3000L)
            speed = if (speed == 0L) recent else (speed * (3000 - weight) + recent * weight) / 3000
            at = elapsedMs
            count = bytes
        }
        val left = if (total > bytes && speed > 0) (total - bytes + speed - 1) / speed else null
        return DownloadReading(bytes, speed, left)
    }
}
