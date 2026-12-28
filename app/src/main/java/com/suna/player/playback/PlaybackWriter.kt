package com.suna.player.playback

import com.suna.player.data.Catalog
import com.suna.player.data.Item
import com.suna.player.data.Playback
import com.suna.player.data.Resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

internal data class Checkpoint(
    val queue: List<Item>?, val order: List<Int>, val state: Playback?, val positions: List<Resume>,
)

/** While Room is busy, keep one queue reference and the most recent position for each changed file. */
internal class PendingPlayback {
    private var queue: List<Item>? = null
    private var order = emptyList<Int>()
    private var state: Playback? = null
    private var positions = mutableMapOf<String, Resume>()

    @Synchronized fun offer(items: List<Item>?, playback: Playback?, position: Resume?, sequence: List<Int> = emptyList()) {
        if (items != null) {
            queue = items
            order = sequence
        }
        if (playback != null) state = playback
        if (position != null) positions[position.uri] = position
    }

    @Synchronized fun take(): Checkpoint? {
        if (queue == null && state == null && positions.isEmpty()) return null
        val batch = Checkpoint(queue, order, state, positions.values.toList())
        queue = null
        order = emptyList()
        state = null
        positions.clear()
        return batch
    }

    @Synchronized fun restoreAfterFailure(batch: Checkpoint) {
        if (queue == null) {
            queue = batch.queue
            order = batch.order
        }
        if (state == null) state = batch.state
        batch.positions.forEach { positions.putIfAbsent(it.uri, it) }
    }
}

/** Application scope drains the final checkpoint even when the service is already destroyed. */
internal class PlaybackWriter(scope: CoroutineScope, private val catalog: Catalog) {
    private val pending = PendingPlayback()
    private val signals = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch(Dispatchers.IO) {
            for (signal in signals) {
                val update = pending.take() ?: continue
                try {
                    val rows = update.queue?.let { savedQueue(it, update.order) }
                    catalog.dao.snapshot(rows, update.state, update.positions)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    pending.restoreAfterFailure(update)
                    catalog.report("Couldn't save the playback queue")
                }
            }
        }
    }

    fun save(items: List<Item>? = null, playback: Playback? = null, position: Resume?, order: List<Int> = emptyList()) {
        pending.offer(items, playback, position, order)
        signals.trySend(Unit)
    }

    fun close() { signals.close() }
}
