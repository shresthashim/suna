package com.suna.player.data

import com.suna.player.domain.smartShuffle
import java.time.LocalDate
import kotlin.random.Random

internal enum class DailyStation(val label: String, val hint: String) {
    Blend("Your blend", "A few familiar songs between new finds"),
    Replay("On repeat", "Favorites and songs you come back to"),
    Deep("Deep cuts", "Unplayed songs and less familiar recordings"),
}

/** A fresh recording may fill a missing label. Local marks, including hidden state, always win. */
internal fun dailyCandidates(
    saved: List<Item>, fresh: List<StreamResult>, source: Provider,
): List<Item> {
    val known = saved.filter { it.online && it.provider == source }.associateBy { it.uri }
    val incoming = fresh.filter { it.item.online && it.item.provider == source }.map { hit ->
        val mark = known[hit.item.uri]?.mark
        if (mark == null) hit.item else hit.item.copy(mark = mark)
    }
    return (incoming + known.values).distinctBy { it.uri }
}

/** Run only when the listener opens a mix. Never combine providers or send a local seed. */
internal fun dailyPicks(
    items: List<Item>, source: Provider?, history: Boolean, day: LocalDate,
): Map<DailyStation, List<Item>> {
    val tracks = items.filter {
        it.isMusic && !it.needsDetails && if (source == null) !it.online else it.online && it.provider == source
    }.distinctBy { it.uri }
    if (tracks.isEmpty()) return emptyMap()
    val (known, fresh) = tracks.partition {
        it.mark.favorite || history && (it.mark.plays > 0 || it.mark.lastPlayed > 0)
    }
    val seed = day.toEpochDay()
    val preferences = SongPreferences(known, history, day)
    val replay = known.shuffled(Random(seed)).sortedByDescending {
        (if (history) it.mark.plays.coerceIn(0, 8) else 0) + if (it.mark.favorite) 4 else 0
    }.take(48)
    val favorites = smartShuffle(replay, Random(seed)) { it.artist }
    val deep = preferences.rank(fresh, 40).map { it.item }
    val blend = buildList {
        for (index in 0 until maxOf(favorites.size, deep.size)) {
            favorites.getOrNull(index)?.let { add(it) }
            deep.getOrNull(index * 2)?.let { add(it) }
            deep.getOrNull(index * 2 + 1)?.let { add(it) }
            if (size >= 30) break
        }
    }
    return buildMap {
        put(DailyStation.Blend, smartShuffle(blend.take(30), Random(seed * 31)) { it.artist })
        if (favorites.isNotEmpty() && deep.isNotEmpty()) {
            put(DailyStation.Replay, favorites.take(24))
            put(DailyStation.Deep, deep.take(24))
        }
    }
}
