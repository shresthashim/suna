package com.suna.player.data

import com.suna.player.domain.smartShuffle
import java.time.LocalDate
import kotlin.random.Random

internal const val DAILY = "daily"
internal const val FAVORITES = "favorites"
internal const val FORGOTTEN = "forgotten"

internal fun dailyMix(items: List<Item>, day: LocalDate = LocalDate.now()) =
    smartShuffle(items, Random(day.toEpochDay())) { it.artist }.take(30)

internal data class QuickMix(val title: String, val tracks: List<Item>, val cover: String? = null)

// A deleted playlist or a missing drive must never start an unrelated selection.
internal fun Library.quickMix(source: String, playlist: Mix?, members: List<Entry>): QuickMix = when (source) {
    DAILY -> QuickMix("Daily mix", dailyMix(items))
    FAVORITES -> QuickMix("Favorites", items.filter { it.mark.favorite })
    FORGOTTEN -> QuickMix("Forgotten favorites", if (history) forgottenFavorites(items) else emptyList())
    else -> if (playlist == null || playlist.id != source) {
        QuickMix("Choose a mix", emptyList())
    } else {
        val tracks = members.mapNotNull { if (it.mix == source) byId[it.uri] else null }
        QuickMix(playlist.name, tracks, playlist.cover)
    }
}

internal suspend fun Catalog.quickMix(source: String, library: Library): QuickMix =
    when (source) {
        DAILY, FAVORITES, FORGOTTEN -> library.quickMix(source, null, emptyList())
        else -> library.quickMix(source, dao.mix(source), dao.members(source))
    }
