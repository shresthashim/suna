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
internal fun MadeForYou(sourceKey: String, local: List<Item> = ui.library.items) {
    val model = ui
    val source = Provider.entries.firstOrNull { it.name == sourceKey }
    val history = model.options[Pref.history]
    val items = if (source == null) local else model.library.streams
    val day = LocalDate.now()
    val mixes by key(source, history, day) {
        produceState<Map<DailyStation, List<Item>>?>(null, items) {
            value = withContext(Dispatchers.Default) { dailyPicks(items, source, history, day) }
        }
    }
    var selection by rememberSaveable { mutableStateOf(DailyStation.Blend) }
    val station = selection.takeIf { it in mixes.orEmpty() } ?: DailyStation.Blend
    val songs = mixes?.get(station).orEmpty()
    Column(Modifier.fillMaxSize()) {
        Header("Made for You", model::back)
        if (mixes == null) LoadingSongs("Making your daily mix…")
        else if (songs.isEmpty() || source != null && !model.options[Pref.online]) {
            Empty("No songs yet", "Play or favorite some music to build a daily mix.",
                "Find music") { model.back() }
        } else key(station) {
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    if (mixes.orEmpty().size > 1) ScrollPills {
                        mixes.orEmpty().keys.forEach {
                            Pill(it.label, selection == it, compact = true) { selection = it }
                        }
                    }
                    Column(Modifier.padding(horizontal = edge, vertical = 12.dp)) {
                        Text("Today’s mix", style = type.headlineMedium)
                        Text((source?.label ?: "On this device") + " · " + songs.size + " songs",
                            color = colors.primary, style = type.titleSmall)
                        Text(if (mixes.orEmpty().size > 1) station.hint else "A daily selection from your music",
                            style = type.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    ScrollPills {
                        Pill("Play all", true, R.drawable.ic_play, compact = true) { model.play(songs) }
                        Pill("Shuffle", false, R.drawable.ic_shuffle, compact = true) { model.play(songs, shuffle = true) }
                        Pill("Save playlist", false, R.drawable.ic_plus, compact = true) {
                            model.create(songs, station.label + " · " + day)
                        }
                    }
                }
                itemsIndexed(songs, key = { _, song -> song.uri }) { i, song ->
                    TrackRow(song) { model.play(songs, i) }
                }
            }
        }
    }
}
