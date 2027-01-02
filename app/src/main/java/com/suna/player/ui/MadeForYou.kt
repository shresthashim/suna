package com.suna.player.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MadeForYou(
    sourceKey: String, local: List<Item> = ui.library.items, feed: DiscoverFeed = ui.discover,
) {
    val model = ui
    val source = Provider.entries.firstOrNull { it.name == sourceKey }
    val history = model.options[Pref.history]
    val items = if (source == null) local else model.library.streams
    val day = LocalDate.now()
    val enabled = model.options[Pref.online]
    val languages = model.options[Pref.languages]
    var retry by remember { mutableIntStateOf(0) }
    val pool by key(source, day, languages, enabled, retry) {
        produceState<DailyPool?>(null) {
            value = if (source == null || !enabled) DailyPool() else feed.daily(source, languages)
        }
    }
    val results = remember(pool) { pool?.songs.orEmpty().associateBy { it.item.uri } }
    val mixes by key(source, history, day) {
        produceState<Map<DailyStation, List<Item>>?>(null, items, pool) {
            val fresh = pool?.songs.orEmpty()
            value = withContext(Dispatchers.Default) {
                val choices = if (source == null) items else dailyCandidates(items, fresh, source)
                dailyPicks(choices, source, history, day)
            }
        }
    }
    var selection by rememberSaveable { mutableStateOf(DailyStation.Blend) }
    val station = selection.takeIf { it in mixes.orEmpty() } ?: DailyStation.Blend
    val songs = mixes?.get(station).orEmpty()
    Column(Modifier.fillMaxSize()) {
        Header("Made for You", model::back)
        if (pool?.incomplete == true) RowAction("Try again", R.drawable.ic_refresh,
            "Some recommendations couldn’t load.") { retry++ }
        if (mixes == null || pool == null && songs.isEmpty()) LoadingSongs("Making your daily mix…")
        else if (songs.isEmpty() || source != null && !model.options[Pref.online]) {
            Empty("No songs yet", "Play or favorite some music to build a daily mix.",
                "Find music") { model.back() }
        } else key(station) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    if (mixes.orEmpty().size > 1) ScrollPills {
                        mixes.orEmpty().keys.forEach {
                            Pill(it.label, station == it, compact = true) { selection = it }
                        }
                    }
                    Column(Modifier.padding(horizontal = edge, vertical = 12.dp)) {
                        Text("Today’s mix", style = type.headlineMedium)
                        Text((source?.label ?: "On this device") + " · " + quantity(R.plurals.songs, songs.size),
                            color = colors.primary, style = type.titleSmall)
                        Text(when {
                            mixes.orEmpty().size > 1 -> station.hint
                            source != null -> "A fresh selection for today"
                            else -> "A daily selection from your music"
                        },
                            style = type.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    ScrollPills {
                        Pill("Play all", true, R.drawable.ic_play, compact = true) { model.play(songs) }
                        Pill("Shuffle", false, R.drawable.ic_shuffle, compact = true) { model.play(songs, shuffle = true) }
                        Pill("Save playlist", false, R.drawable.ic_plus, compact = true) {
                            model.create(songs, station.label + " · " + day)
                        }
                        if (source != null) BatchDownload(remember(songs, results) {
                            songs.mapNotNull { song ->
                                results[song.uri] ?: model.catalog.detailsFor(song.uri)
                                    ?: if (source == Provider.YouTube) StreamResult(song, null) else null
                            }
                        }, source)
                    }
                }
                itemsIndexed(songs, key = { _, song -> song.uri }) { i, song ->
                    val result = results[song.uri]
                    if (result != null && source != null) OnlineSong(result, song, source, model.download) {
                        model.play(songs, i)
                    } else TrackRow(song) { model.play(songs, i) }
                }
            }
        }
    }
}
