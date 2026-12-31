package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.formatTime
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import kotlin.math.sqrt

private enum class Period(val label: String) { Week("Week"), Month("Month"), Year("Year"), All("All time") }

@Composable
fun Statistics() {
    val model = ui
    val today = LocalDate.now()
    val calendar = remember(model.days, today) { ListeningCalendar(model.days, today) }
    var period by rememberSaveable { mutableStateOf(Period.Week) }
    var date by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selected = LocalDate.ofEpochDay(date)
    val month = YearMonth.from(selected)
    val top = remember(model.library) {
        collection(model.library.items + model.library.streams, "Most played").take(12)
    }
    val artists = remember(model.library.items) {
        model.library.items.asSequence().filter { it.mark.plays > 0 && it.artist != "Unknown artist" }
            .groupBy(Item::artist).mapValues { (_, tracks) -> tracks.sumOf { it.mark.plays } }
            .entries.sortedByDescending { it.value }.take(5)
    }
    val state = rememberLazyListState()
    LaunchedEffect(period) { state.scrollToItem(0) }
    fun showMonth(target: YearMonth) {
        date = (if (target == YearMonth.from(today)) today else calendar.busiest(target) ?: target.atDay(1)).toEpochDay()
        period = Period.Month
    }

    Column {
        Header("Listening stats", model::back) {
            Action(R.drawable.ic_settings, "History settings") { model.go(Page.Data) }
        }
        ScrollPills {
            Period.entries.forEach { tab ->
                Pill(tab.label, period == tab, compact = true) { period = tab }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(bottom = 32.dp)) {
            if (!model.options[Pref.history]) item {
                RowAction("History paused", R.drawable.ic_history, "Listening totals are not being recorded.") {
                    model.go(Page.Data)
                }
            }
            item {
                when (period) {
                    Period.Week -> WeeklyHistory(calendar)
                    Period.Month -> {
                        MonthCalendar(calendar, selected, ::showMonth) { date = it.toEpochDay() }
                        key(selected) { DayPlayback(calendar, selected, model) }
                    }
                    Period.Year -> YearChart(calendar, month.year, { year ->
                        date = LocalDate.of(year, 1, 1).toEpochDay()
                    }, ::showMonth)
                    Period.All -> Lifetime(calendar) { day ->
                        date = day.toEpochDay()
                        period = Period.Month
                    }
                }
            }
            if (period == Period.Week || period == Period.All) {
                if (artists.isNotEmpty()) {
                    item { Section("Top artists · all time") }
                    items(artists) { artist ->
                        RowAction(artist.key, R.drawable.ic_music, quantity(R.plurals.plays, artist.value)) {
                            model.go(Page.Collection, "Artists", artist.key)
                        }
                    }
                }
                item { Section("Most played · all time") }
                if (top.isEmpty()) item {
                    Small("Listen to a track to start your history.", Modifier.padding(horizontal = edge), 3)
                }
                itemsIndexed(top) { index, item ->
                    TrackRow(item, subtitle = item.credit + " · " + quantity(R.plurals.plays, item.mark.plays)) {
                        model.play(top, index)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyHistory(calendar: ListeningCalendar) {
    val values = calendar.week.map(calendar::seconds)
    val max = values.max().coerceAtLeast(1)
    Column(Modifier.padding(edge)) {
        Small("Last seven days")
        Text(formatTime(values.sum() * 1000), style = type.displaySmall)
        Spacer(Modifier.height(8.dp))
        Small("Today " + formatTime(values.last() * 1000) + "   ·   " + calendar.streak + "-day streak", max = 2)
        Spacer(Modifier.height(24.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = largeText || maxWidth < 340.dp || max >= 3600 && maxWidth < 500.dp
            if (stacked) Column {
                calendar.week.forEachIndexed { index, date -> DayBar(date, values[index], max, Modifier.fillMaxWidth(), false) }
            } else Row(Modifier.fillMaxWidth()) {
                calendar.week.forEachIndexed { index, date -> DayBar(date, values[index], max, Modifier.weight(1f), true) }
            }
        }
    }
}

@Composable
private fun RangeTitle(label: String, previous: (() -> Unit)?, next: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Action(R.drawable.ic_back, "Earlier", enabled = previous != null) { previous?.invoke() }
        Text(label, Modifier.weight(1f), style = type.titleLarge, textAlign = TextAlign.Center)
        Action(R.drawable.ic_right, "Later", enabled = next != null) { next?.invoke() }
    }
}

@Composable
private fun MonthCalendar(
    calendar: ListeningCalendar, selected: LocalDate, change: (YearMonth) -> Unit, select: (LocalDate) -> Unit,
) {
    val month = YearMonth.from(selected)
    val locale = LocalLocale.current.platformLocale
    val first = WeekFields.of(locale).firstDayOfWeek
    val weeks = calendarWeeks(month, first)
    val max = calendar.busiest(month)?.let(calendar::seconds)?.toFloat()?.coerceAtLeast(1f) ?: 1f
    val formatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu", locale)
    RangeTitle(month.format(DateTimeFormatter.ofPattern("MMMM uuuu", locale)),
        if (month <= YearMonth.from(calendar.earliest)) null else ({ change(month.minusMonths(1)) }),
        if (month >= YearMonth.from(calendar.today)) null else ({ change(month.plusMonths(1)) }))
    Text(listeningTime(calendar.monthTotal(month)), Modifier.fillMaxWidth().padding(horizontal = edge),
        style = type.titleMedium, color = colors.primary, textAlign = TextAlign.Center)
    BoxWithConstraints(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 512.dp).padding(horizontal = 12.dp, vertical = 14.dp)) {
        val width = maxOf(maxWidth, if (largeText) 420.dp else 336.dp)
        Column(Modifier.horizontalScroll(rememberScrollState()).width(width)) {
            Row {
                repeat(7) { index ->
                    Text(first.plus(index.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                        Modifier.weight(1f).padding(vertical = 6.dp), textAlign = TextAlign.Center,
                        color = colors.onSurfaceVariant, style = type.labelMedium)
                }
            }
            for (week in weeks) Row {
                week.forEach { day ->
                    if (day == null || day > calendar.today) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val seconds = calendar.seconds(day)
                        val active = selected == day
                        val tint = if (active) colors.primary else if (seconds == 0L) colors.surfaceContainer
                            else colors.primary.copy(alpha = .12f + .28f * sqrt(seconds / max))
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).aspectRatio(1f)
                            .clickable(role = Role.Button) { select(day) }
                            .semantics {
                                this.selected = active
                                contentDescription = day.format(formatter) + ", " + listeningTime(seconds)
                            }.padding(3.dp).background(tint, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center) {
                            Text(day.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, style = type.labelLarge,
                                color = if (active) colors.onPrimary else colors.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayPlayback(calendar: ListeningCalendar, day: LocalDate, model: Model) {
    val locale = LocalLocale.current.platformLocale
    val label = day.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    val seconds = calendar.seconds(day)
    Section(label)
    Text(if (seconds > 0) listeningTime(seconds) else "No listening recorded",
        Modifier.padding(horizontal = edge), style = type.bodyLarge, color = colors.onSurfaceVariant)
    val capture = model.options[Pref.history] && model.options[Pref.dailyReplay]
    if (!capture && model.options[Pref.history]) {
        RowAction("Enable day replay", R.drawable.ic_history, "Remember the songs you play from now on.") {
            model.request = Request("Remember songs by day?",
                "Keep each recording’s daily listening time on this device for up to 90 days. You can turn this off or clear history in Privacy & backup.",
                button = "Enable") { model.set(Pref.dailyReplay, true) }
        }
    }
    if (seconds == 0L || !model.options[Pref.history]) return
    if (day < replayCutoff(calendar.today)) {
        Small("The last 90 days can have song details.", Modifier.padding(edge), max = 2)
        return
    }
    val entries by remember(day) { model.dao.dayTracks(day.toString()) }.collectAsStateWithLifecycle(emptyList())
    val songs = entries.mapNotNull { entry -> model.library.byId[entry.uri]?.let { it to entry.seconds } }
    if (entries.isEmpty()) {
        if (capture) Small("No song details were saved for this date.", Modifier.padding(edge), max = 2)
        return
    }
    if (songs.size < entries.size) {
        Small("Some recordings are unavailable. Check storage access or online music.",
            Modifier.padding(horizontal = edge, vertical = 8.dp), max = 3)
    }
    if (songs.isEmpty()) return
    val available = songs.map { it.first }
    ScrollPills {
        Pill("Play this day", true, R.drawable.ic_play) { model.play(available) }
        Pill("Save playlist", false, R.drawable.ic_plus) { model.create(available, day.toString()) }
        if (available.any(Item::needsDetails)) {
            Pill("Refresh titles", false, R.drawable.ic_refresh) { model.online.refresh(available) }
        }
    }
    songs.take(8).forEachIndexed { index, (song, time) ->
        TrackRow(song, subtitle = song.credit + " · " + formatTime(time * 1000)) { model.play(available, index) }
    }
    if (available.size > 8) Small("Play this day includes all " + available.size + " available recordings.",
        Modifier.padding(horizontal = edge), max = 2)
}

@Composable
private fun YearChart(calendar: ListeningCalendar, year: Int, change: (Int) -> Unit, show: (YearMonth) -> Unit) {
    val locale = LocalLocale.current.platformLocale
    RangeTitle(year.toString(), if (year <= calendar.earliest.year) null else ({ change(year - 1) }),
        if (year >= calendar.today.year) null else ({ change(year + 1) }))
    Text(listeningTime(calendar.yearTotal(year)), Modifier.fillMaxWidth().padding(horizontal = edge),
        color = colors.primary, textAlign = TextAlign.Center, style = type.titleMedium)
    val months = (1..12).map { YearMonth.of(year, it) }.filter { it <= YearMonth.from(calendar.today) }
    val max = months.maxOf(calendar::monthTotal).coerceAtLeast(1)
    Column(Modifier.padding(vertical = 12.dp)) {
        months.forEach { month ->
            val total = calendar.monthTotal(month)
            val name = month.month.getDisplayName(TextStyle.FULL, locale)
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { show(month) }
                .padding(horizontal = edge, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Line(name, Modifier.weight(1f), style = type.bodyMedium, max = 2)
                    Text(formatTime(total * 1000), style = type.labelMedium)
                    Glyph(R.drawable.ic_right, size = 18.dp, tint = colors.onSurfaceVariant)
                }
                LinearProgressIndicator({ total.toFloat() / max }, Modifier.fillMaxWidth().height(8.dp),
                    drawStopIndicator = {}, trackColor = colors.surfaceContainerHigh)
            }
        }
    }
}

@Composable
private fun Lifetime(calendar: ListeningCalendar, select: (LocalDate) -> Unit) {
    val locale = LocalLocale.current.platformLocale
    Column(Modifier.padding(edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(listeningTime(calendar.total), style = type.headlineMedium)
        Text(calendar.days.size.toString() + if (calendar.days.size == 1) " listening day" else " listening days",
            color = colors.onSurfaceVariant, style = type.bodyMedium)
        Text("Best streak · " + calendar.best + if (calendar.best == 1) " day" else " days", style = type.titleMedium)
    }
    calendar.peak?.let { date ->
        RowAction("Most listening in a day", R.drawable.ic_stats,
            date.format(DateTimeFormatter.ofPattern("MMM d, uuuu", locale)) + " · " + listeningTime(calendar.seconds(date))) {
            select(date)
        }
    }
}

@Composable
private fun DayBar(date: LocalDate, seconds: Long, max: Long, modifier: Modifier, vertical: Boolean) {
    val locale = LocalLocale.current.platformLocale
    val name = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    val day = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    val fraction = seconds.toFloat() / max
    val text = formatTime(seconds * 1000)
    val accessible = modifier.clearAndSetSemantics {
        contentDescription = "$name, " + listeningTime(seconds)
    }
    if (vertical) {
        Column(accessible, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(136.dp).width(22.dp), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().height(4.dp + 132.dp * fraction)
                    .background(if (seconds == 0L) colors.outlineVariant else colors.primary,
                        RoundedCornerShape(6.dp)))
            }
            Spacer(Modifier.height(8.dp))
            Text(day, style = type.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            Text(text, style = type.labelSmall, maxLines = 1)
        }
    } else {
        Row(accessible.heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(day, Modifier.widthIn(min = 52.dp), style = type.bodySmall,
                color = colors.onSurfaceVariant, maxLines = 1)
            Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(5.dp))
                .background(colors.surfaceContainerHigh)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(colors.primary))
            }
            Text(text, style = type.labelMedium, maxLines = 1)
        }
    }
}
