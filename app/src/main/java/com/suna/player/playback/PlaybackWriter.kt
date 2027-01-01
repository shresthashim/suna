package com.suna.player.playback

import com.suna.player.data.Catalog
import com.suna.player.data.Item
import com.suna.player.data.Playback
import com.suna.player.data.Resume
import com.suna.player.data.SavedPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    @Synchronized fun peek(): Checkpoint? {
        if (queue == null && state == null && positions.isEmpty()) return null
        return Checkpoint(queue, order, state, positions.values.toList())
    }

    @Synchronized fun take(): Checkpoint? {
        val batch = peek() ?: return null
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

/** One writer per process. A replacement service must never race a previous service's last write. */
internal class PlaybackWriter(
    scope: CoroutineScope,
    private val persist: suspend (Checkpoint) -> Unit,
    private val onFailure: () -> Unit,
    private val beforeRetry: suspend () -> Unit = { delay(250) },
) {
    constructor(scope: CoroutineScope, catalog: Catalog) : this(
        scope,
        persist = { update ->
            val rows = update.queue?.let { savedQueue(it, update.order) }
            catalog.dao.snapshot(rows, update.state, update.positions)
        },
        onFailure = { catalog.report("Couldn't save the playback queue") },
    )

    private val pending = PendingPlayback()
    private val requested = MutableStateFlow(0L)
    private val finished = MutableStateFlow(0L)

    init {
        scope.launch(Dispatchers.IO) {
            requested.collect { revision ->
                if (revision == 0L) return@collect
                if (!writePending()) {
                    // Even the final pause gets a retry. A newer seek or clear takes precedence.
                    beforeRetry()
                    if (!writePending()) onFailure()
                }
                finished.value = revision
            }
        }
    }

    private suspend fun writePending(): Boolean {
        val update = pending.take() ?: return true
        return try {
            persist(update)
            true
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            pending.restoreAfterFailure(update)
            false
        }
    }

    fun save(items: List<Item>? = null, playback: Playback? = null, position: Resume?, order: List<Int> = emptyList()) {
        pending.offer(items, playback, position, order)
        requested.update { it + 1 }
    }

    /** Return unsaved changes only when the previous write exhausted its retry. */
    suspend fun awaitPending(): Checkpoint? {
        val target = requested.value
        finished.first { it >= target }
        return pending.peek()
    }

    suspend fun readPlayback(load: suspend () -> SavedPlayback?): SavedPlayback? {
        val held = awaitPending() ?: return load()
        // If storage stayed full, a queue replacement owns its own ranks and playhead.
        // A position-only update still refers to the last queue committed to Room.
        val items = held.queue
        if (items != null) return withContext(Dispatchers.Default) {
            SavedPlayback(held.state ?: Playback(), savedQueue(items, held.order))
        }
        val saved = load() ?: return null
        return saved.copy(state = held.state ?: saved.state)
    }
}
