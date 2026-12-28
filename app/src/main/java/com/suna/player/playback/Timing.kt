package com.suna.player.playback

/** Null means wait for a player event without scheduling a timer. */
internal fun Transport.tickInterval(
    now: Long,
    visible: Boolean,
    saver: Boolean,
    position: Long,
    duration: Long,
    speed: Float,
    fade: Long,
    fadeStart: Long,
): Long? {
    val deadline = sleepUntil?.let { (it - now).coerceAtLeast(1L) }
    if (!playing) return deadline
    val normal = if (visible && !saver) 300L else 1_000L
    var next = minOf(normal, deadline ?: Long.MAX_VALUE)
    fun approach(time: Long, window: Long) {
        // Speed up only inside the active part of a fade or close to point B.
        next = minOf(next, if (time <= window) 50L else time - window)
    }
    if (fade > 0 && now - fadeStart < fade) return minOf(next, 50L)
    if (fadeSleep) deadline?.let { approach(it, 10_000) }
    if (duration > 0) {
        val tail = maxOf(fade, if (endOfTrack && fadeSleep) 10_000L else 0L)
        if (tail > 0) approach(((duration - position - tail) / speed).toLong(), 0L)
    }
    loopB?.let { approach(((it - position) / speed).toLong(), 1_000L) }
    return next.coerceAtLeast(1)
}
