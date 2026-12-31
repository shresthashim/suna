package com.suna.player

import com.suna.player.data.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CalendarTest {
    private val today = LocalDate.of(2024, 3, 1)

    @Test fun pastAndCurrentStreaksUseRealConsecutiveDays() {
        val calendar = ListeningCalendar(listOf(
            Daily("2024-02-13", 44), Daily("2024-02-15", 350), Daily("2024-02-14", 140),
            Daily("2024-02-28", 50), Daily("2024-02-29", 105),
            Daily("2024-03-01", 0), Daily("2024-03-02", 9), Daily("invalid", 9),
        ), today)
        assertEquals(2, calendar.streak)
        assertEquals(3, calendar.best)
        assertEquals(689L, calendar.total)
        assertEquals(689L, calendar.monthTotal(YearMonth.of(2024, 2)))
        assertEquals(155L, calendar.week.sumOf(calendar::seconds))
        assertEquals(LocalDate.of(2024, 2, 15), calendar.peak)
        assertEquals(0L, calendar.yearTotal(2025))
    }

    @Test fun everyWeekStartsOnLocaleBoundaryAndHasCorrectMonthDates() {
        for (year in listOf(2023, 2024)) for (month in 1..12) for (start in DayOfWeek.values()) {
            val date = YearMonth.of(year, month)
            val weeks = calendarWeeks(date, start)
            assertTrue(weeks.all { it.size == 7 })
            assertEquals((1..date.lengthOfMonth()).map(date::atDay), weeks.flatten().filterNotNull())
            weeks.drop(1).forEach { assertEquals(start, it.first()?.dayOfWeek) }
        }
    }

    @Test fun dailySongHistoryIsOffByDefaultAndLastsNinetyCalendarDays() {
        assertFalse(Options()[Pref.dailyReplay])
        assertEquals(today, replayCutoff(today).plusDays(89))
        val empty = ListeningCalendar(emptyList(), today)
        assertEquals(0, empty.streak)
        assertEquals(0, empty.best)
        assertNull(empty.peak)
        assertEquals(0L, empty.total)
    }
}
