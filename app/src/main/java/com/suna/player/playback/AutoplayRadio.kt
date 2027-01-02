package com.suna.player.playback

import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.online.Discovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val AUTOPLAY_HISTORY = 24

internal fun Transport.autoplayAllowed(enabled: Boolean, online: Boolean): Boolean {
    val seed = current ?: return false
    return enabled && seed.isMusic && (!seed.online || online) && repeat == 0 &&
        !endOfTrack && loopA == null && error == null
}

/** The end of the displayed order can be in the middle of a shuffled playlist. */
internal fun Transport.recentSongs(): List<String> {
    val start = (queue.size - AUTOPLAY_HISTORY).coerceAtLeast(0)
    return (start until queue.size).map { queue[order.getOrNull(it) ?: it].uri }
}

internal fun nextSong(seed: Item, candidates: List<Item>, recent: List<String>): Item? {
    if (!seed.isMusic) return null
    val eligible = candidates.filter { song ->
        song.uri != seed.uri && song.isMusic && if (seed.online) {
            song.online && song.provider == seed.provider && song.duration in 30_000..900_000L
        } else !song.online && song.uri.startsWith("content://")
    }
    if (eligible.isEmpty()) return null
    val played = recent.toHashSet()
    val fresh = eligible.filterNot { it.uri in played }
    // Short libraries can continue without immediately playing the same song twice.
    if (fresh.isEmpty()) return eligible.minBy { recent.lastIndexOf(it.uri) }
    if (!seed.online) {
        localRadio(seed, fresh, emptyList(), limit = 1).firstOrNull()?.let { return it.item }
    }
    return fresh.firstOrNull { it.artist != seed.artist } ?: fresh.first()
}

/** Device music and provider radio never cross over. A provider sees only its playing public ID. */
internal suspend fun Suna.autoplaySong(seed: Item, recent: List<String>): Item? = withContext(Dispatchers.Default) {
    if (!seed.online) {
        val library = catalog.snapshot()
        ensureActive()
        val picked = nextSong(seed, library.items, recent) ?: return@withContext null
        return@withContext picked.takeIf { catalog.currentGrants().allows(it.media) }
    }
    if (!onlineEnabled || settings.values.value?.get(Pref.autoplay) != true) return@withContext null
    val hits = music.discover(Discovery.Related(seed.uri, "")).songs
    ensureActive()
    if (!onlineEnabled || settings.values.value?.get(Pref.autoplay) != true) return@withContext null
    val picked = nextSong(seed, hits.map(StreamResult::item), recent) ?: return@withContext null
    catalog.rememberDetails(listOf(hits.first { it.item.uri == picked.uri }))
    picked
}
