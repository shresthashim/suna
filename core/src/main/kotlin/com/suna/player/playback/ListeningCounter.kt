package com.suna.player.playback

/**
 * Elapsed listening time for one queue occurrence. Holds no track IDs or wall-clock dates.
 * Callers supply the monotonic clock so a seek or speed change never changes time listened.
 */
class ListeningCounter {
    data class Update(val seconds: Long, val addPlay: Boolean)

    private var lastTick = 0L
    private var pendingMs = 0L
    private var counted = false

    /** Start a new occurrence, or discard history when the listener changes privacy settings. */
    fun reset(playingSinceMs: Long = 0L) {
        pendingMs = 0
        counted = false
        lastTick = playingSinceMs
    }

    fun resume(nowMs: Long) {
        lastTick = nowMs
    }

    fun advance(nowMs: Long, enabled: Boolean) {
        if (!enabled) {
            reset()
            return
        }
        // A delayed callback must not credit the whole gap after a stall.
        if (lastTick > 0) pendingMs += (nowMs - lastTick).coerceIn(0, 5_000)
        lastTick = nowMs
    }

    fun pause(nowMs: Long, enabled: Boolean) {
        advance(nowMs, enabled)
        lastTick = 0
    }

    /** Keep subsecond time across writes and pauses. Count one play per occurrence. */
    fun take(force: Boolean): Update? {
        val seconds = pendingMs / 1_000
        if (seconds == 0L || (!force && seconds < 15)) return null
        pendingMs %= 1_000
        val update = Update(seconds, addPlay = !counted)
        counted = true
        return update
    }
}
