package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.suna.player.data.Item
import com.suna.player.data.Options
import com.suna.player.data.Pref
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class AutoplayStatus { Idle, Looking, Ready, Empty, Unavailable, Dismissed }

/**
 * Owned by the service on the player looper. Stage a single suggestion while the final song
 * plays. Media3 handles the transition and audio focus. This class never calls play or seek.
 * A unique Item tag identifies each generated occurrence, even in a queue of duplicate URIs.
 */
@OptIn(UnstableApi::class)
internal class AutoplayQueue(
    private val scope: CoroutineScope,
    private val player: ExoPlayer,
    private val transport: () -> Transport,
    private val settings: () -> Options,
    private val editing: () -> Boolean,
    private val resolve: suspend (Item, List<String>) -> Item?,
) {
    private val progress = MutableStateFlow(AutoplayStatus.Idle)
    val status = progress.asStateFlow()
    private val played = ArrayDeque<Item>()
    private var seed: Item? = null
    private var suggestion: Item? = null
    private var request: Job? = null
    private var scheduled = false
    private val MediaItem?.song get() = this?.localConfiguration?.tag as? Item

    // Coalesce the timeline, transition and shuffle events from one player operation. Defer
    // all playlist edits until the listener callback and the owner's atomic edit have returned.
    fun changed() {
        if (scheduled || seed == null && !settings()[Pref.autoplay]) return
        scheduled = true
        scope.launch {
            yield()
            scheduled = false
            reconcile()
        }
    }

    private fun allowed(): Boolean {
        val options = settings()
        return !editing() && transport().autoplayAllowed(options[Pref.autoplay], options[Pref.online])
    }

    private fun canAppend(owner: Item): Boolean =
        allowed() && player.isPlaying && player.currentMediaItem.song === owner &&
            !player.hasNextMediaItem() && player.mediaItemCount == transport().queue.size

    private fun reconcile() {
        val current = player.currentMediaItem.song
        if (current == null) played.clear()
        if (seed !== current || !allowed()) withdraw()
        if (current == null || !allowed()) return
        if (suggestion != null) {
            if (!hasStagedTail()) {
                // Respect a deliberate removal for the rest of this song.
                suggestion = null
                progress.value = AutoplayStatus.Dismissed
            } else if (player.nextMediaItemIndex != player.mediaItemCount - 1) withdraw()
            return
        }
        if (!canAppend(current)) {
            if (request?.isActive == true || player.hasNextMediaItem()) reset()
            return
        }
        if (seed === current) return
        trimHistory()
        val recent = transport().recentSongs()
        seed = current
        progress.value = AutoplayStatus.Looking
        request = scope.launch {
            try {
                val next = withTimeout(20_000) { resolve(current, recent) }
                ensureActive()
                if (!canAppend(current)) {
                    reset()
                    return@launch
                }
                if (next == null) {
                    progress.value = AutoplayStatus.Empty
                    return@launch
                }
                val unique = next.copy()
                val order = player.playOrder()
                val tail = player.mediaItemCount
                suggestion = unique
                player.addMediaItem(unique.playable())
                if (order.isNotEmpty()) player.useOrder(order + tail)
                progress.value = AutoplayStatus.Ready
            } catch (_: TimeoutCancellationException) {
                if (isActive) progress.value = AutoplayStatus.Unavailable
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (isActive) progress.value = AutoplayStatus.Unavailable
            }
        }
    }

    /** An unplayed suggestion is never part of the cold-start checkpoint. */
    fun hasStagedTail(): Boolean {
        val item = suggestion ?: return false
        val last = player.mediaItemCount - 1
        return last >= 0 && last != player.currentMediaItemIndex && player.getMediaItemAt(last).song === item
    }

    fun consumed(item: MediaItem?): Boolean {
        val offered = suggestion ?: return false
        if (item.song !== offered) return false
        played.addLast(offered)
        reset()
        return true
    }

    private fun trimHistory() {
        while (played.size > AUTOPLAY_HISTORY) {
            val old = played.removeFirst()
            val index = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).song === old }
            if (index != null && index != player.currentMediaItemIndex) player.removeMediaItem(index)
        }
    }

    private fun reset() {
        request?.cancel()
        request = null
        seed = null
        suggestion = null
        progress.value = AutoplayStatus.Idle
    }

    fun withdraw(replacing: Boolean = false) {
        val remove = hasStagedTail()
        reset()
        if (replacing) played.clear()
        if (remove) player.removeMediaItem(player.mediaItemCount - 1)
    }

    /** Once moved by the listener, a suggestion is an ordinary queue entry. */
    fun moving(item: Item, toTail: Boolean) {
        if (item === suggestion || toTail) reset()
        played.removeAll { it === item }
    }
}
