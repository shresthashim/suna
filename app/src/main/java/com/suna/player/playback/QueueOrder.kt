package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import com.suna.player.data.Item
import com.suna.player.data.QueueRow
import com.suna.player.data.SavedPlayback
import com.suna.player.domain.resumeAt
import com.suna.player.domain.smartShuffle
import kotlin.random.Random

// Each position in a shuffled view points to an original playlist index. A URI may repeat.
internal fun newOrder(items: List<Item>, smart: Boolean, first: Int? = null): List<Int> {
    val indices = items.indices.toList()
    val order = if (smart) smartShuffle(indices) { items[it].artist } else indices.shuffled()
    if (first == null || first !in items.indices || first == order.first()) return order
    return listOf(first) + order.filterNot { it == first }
}

internal fun insertInOrder(order: List<Int>, current: Int, at: Int, count: Int, next: Boolean): List<Int> {
    val position = if (next) order.indexOf(current) + 1 else order.size
    return buildList(order.size + count) {
        order.forEachIndexed { i, index ->
            if (i == position) repeat(count) { add(at + it) }
            add(if (index >= at) index + count else index)
        }
        if (position == order.size) repeat(count) { add(at + it) }
    }
}

internal fun savedQueue(items: List<Item>, order: List<Int>): List<QueueRow> {
    val ranks = if (order.isEmpty()) null else IntArray(items.size).also { ranks ->
        order.forEachIndexed { rank, index -> ranks[index] = rank }
    }
    return items.mapIndexed { index, item -> QueueRow(index, item.uri, ranks?.get(index)) }
}

// Ranks can have gaps after a source is unmounted. Version 1 stored no shuffle ranks.
internal fun restoredOrder(rows: List<QueueRow>): List<Int>? {
    if (rows.any { it.shuffleRank == null }) return null
    return rows.indices.sortedBy { rows[it].shuffleRank }
}

internal data class RestoredQueue(
    val items: List<Item>,
    val current: Int,
    val position: Long,
    val order: List<Int>?,
    val needsNewRanks: Boolean,
)

/** Preserve the selected occurrence, even when its URI repeats or a preceding file is unavailable. */
internal fun SavedPlayback.resolveQueue(available: Map<String, Item>, remember: Boolean): RestoredQueue? {
    val kept = rows.filter { it.uri in available }
    if (kept.isEmpty()) return null
    val items = kept.map { available.getValue(it.uri) }
    val selected = kept.indexOfFirst { it.rank == state.current }
    val position = if (remember && selected >= 0) resumeAt(state.position, items[selected].duration) else 0L
    val order = if (state.shuffle) restoredOrder(kept) ?: newOrder(items, false, selected) else null
    val needsNewRanks = kept.size != rows.size || kept.indices.any { kept[it].rank != it } ||
        (state.shuffle && kept.any { it.shuffleRank == null })
    return RestoredQueue(items, selected.coerceAtLeast(0), position, order, needsNewRanks)
}

@OptIn(UnstableApi::class)
internal fun ExoPlayer.playOrder(): List<Int> {
    if (!shuffleModeEnabled) return emptyList()
    val order = shuffleOrder
    return buildList(order.length) {
        var index = order.firstIndex
        repeat(order.length) {
            add(index)
            index = order.getNextIndex(index)
        }
    }
}

@OptIn(UnstableApi::class)
internal fun ExoPlayer.useOrder(indices: List<Int>) {
    setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(indices.toIntArray(), Random.nextLong()))
}
