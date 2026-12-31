package com.suna.player.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

internal fun replayCutoff(today: LocalDate) = today.minusDays(89)

internal fun calendarWeeks(month: YearMonth, first: DayOfWeek): List<List<LocalDate?>> {
    val offset = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    val size = (offset + month.lengthOfMonth() + 6) / 7 * 7
    return List(size) { index ->
        val number = index - offset + 1
        if (number in 1..month.lengthOfMonth()) month.atDay(number) else null
    }.chunked(7)
}

internal class ListeningCalendar(rows: List<Daily>, val today: LocalDate) {
    val days = rows.mapNotNull {
        val date = runCatching { LocalDate.parse(it.day) }.getOrNull() ?: return@mapNotNull null
        if (it.seconds > 0 && date <= today) date to it.seconds else null
    }.toMap().toSortedMap()
    val earliest = days.keys.firstOrNull() ?: today
    val peak = days.maxByOrNull { it.value }?.key
    val total = days.values.sum()
    val week = (6L downTo 0L).map { today.minusDays(it) }
    val streak: Int
    val best: Int
    private val months = days.entries.groupBy { YearMonth.from(it.key) }
        .mapValues { (_, entries) -> entries.sumOf { it.value } }

    init {
        var previous: LocalDate? = null
        var run = 0
        var longest = 0
        for (date in days.keys) {
            run = if (previous?.plusDays(1) == date) run + 1 else 1
            longest = maxOf(longest, run)
            previous = date
        }
        streak = if (previous == today || previous == today.minusDays(1)) run else 0
        best = longest
    }

    fun seconds(date: LocalDate) = days[date] ?: 0L
    fun monthTotal(month: YearMonth) = months[month] ?: 0L
    fun yearTotal(year: Int) = months.entries.sumOf { if (it.key.year == year) it.value else 0L }

    fun busiest(month: YearMonth): LocalDate? = days.entries.filter { YearMonth.from(it.key) == month }
        .maxByOrNull { it.value }?.key
}
