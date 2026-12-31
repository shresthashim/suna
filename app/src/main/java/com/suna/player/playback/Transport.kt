package com.suna.player.playback

import com.suna.player.data.Item
import com.suna.player.data.Options
import com.suna.player.data.Pref

/** Queue indices refer to the original order, even when the displayed order is shuffled. */
data class Transport(
    val queue: List<Item> = emptyList(),
    val index: Int = 0,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val waitingForFocus: Boolean = false,
    val shuffle: Boolean = false,
    val order: List<Int> = emptyList(),
    val repeat: Int = 0,
    val listen: Boolean = false,
    val error: String? = null,
    val sleepUntil: Long? = null,
    val endOfTrack: Boolean = false,
    val fadeSleep: Boolean = true,
    val loopA: Long? = null,
    val loopB: Long? = null,
    val systemSaver: Boolean = false,
    val route: OutputRoute = OutputRoute(),
    val trackRevision: Int = 0,
) {
    val current get() = queue.getOrNull(index)
    val displayedIndex get() = if (order.isEmpty()) index else order.indexOf(index)
    fun inPlayOrder() = if (order.isEmpty()) queue else order.map(queue::get)
    val showPause get() = playing || loading || waitingForFocus
    fun savingPower(options: Options) = systemSaver || options[Pref.powerSave]
}

/** Published separately so progress changes do not rebuild the queue or transport state. */
data class Clock(val position: Long = 0, val duration: Long = 0)
