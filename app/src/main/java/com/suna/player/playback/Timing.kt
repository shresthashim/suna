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
    clockObserved: Boolean = true,
): Long? {
    val deadline = sleepUntil?.let { (it - now).coerceAtLeast(1L) }
    if (!playing) return deadline
    // With no UI or timed widget subscriber we only need history and checkpoints.
    // Two seconds leaves headroom for the listening counter's five-second stall guard.
    val normal = when {
        visible && !saver -> 300L
        !visible && !clockObserved && loopB == null -> 2_000L
        else -> 1_000L
    }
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

/** Apply the quietest active fade. Never amplify if a callback arrives late. */
internal fun Transport.fadeVolume(
    now: Long,
    fadeStart: Long,
    fadeDuration: Long,
    remaining: Long,
): Float {
    var volume = 1f
    if (fadeDuration > 0) {
        volume = minOf((now - fadeStart).toFloat() / fadeDuration, remaining.toFloat() / fadeDuration)
    }
    if (fadeSleep) {
        sleepUntil?.let { volume = minOf(volume, (it - now) / 10_000f) }
        if (endOfTrack) volume = minOf(volume, remaining / 10_000f)
    }
    return volume.coerceIn(0f, 1f)
}
