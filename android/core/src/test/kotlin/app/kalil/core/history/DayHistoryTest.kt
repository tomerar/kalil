package app.kalil.core.history

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** T416 (US-L8, L9): the History day list and the month calendar's dots are decided in `:core`. */
class DayHistoryTest {
    private val today = LocalDate.of(2026, 11, 9)

    private fun totals(day: String, kcal: Int, meals: Int, entries: Int = meals, marked: Boolean = false) =
        DayTotals(LocalDate.parse(day), kcal, meals, entries, marked)

    @Test
    fun `T416 L9 a day is complete by the adaptive target's rule, logged when anything is there, else none`() {
        assertThat(DayHistory.mark(totals("2026-11-01", 1700, 3), 2000)).isEqualTo(DayMark.COMPLETE)
        assertThat(DayHistory.mark(totals("2026-11-01", 900, 2), 2000)).isEqualTo(DayMark.LOGGED)
        // A pending photo (not counted yet) still shows that he logged something.
        assertThat(DayHistory.mark(totals("2026-11-01", 0, 0, entries = 1), 2000)).isEqualTo(DayMark.LOGGED)
        assertThat(DayHistory.mark(totals("2026-11-01", 0, 0, entries = 0, marked = true), 2000))
            .isEqualTo(DayMark.COMPLETE)
        assertThat(DayHistory.mark(null, 2000)).isEqualTo(DayMark.NONE)
        assertThat(DayHistory.mark(totals("2026-11-01", 0, 0, entries = 0), 2000)).isEqualTo(DayMark.NONE)
    }

    @Test
    fun `T416 L9 the day list is newest first, has kcal vs that day's target, and never a future day`() {
        val rows = DayHistory.rows(
            listOf(
                totals("2026-11-01", 1700, 3),
                totals("2026-11-08", 900, 2),
                totals("2026-11-10", 500, 1), // a clock change can leave one in the future: not listed
                totals("2026-11-05", 0, 0, entries = 0), // nothing live: not listed
            ),
            today,
        ) { day -> if (day < LocalDate.of(2026, 11, 2)) 2000 else 1900 }
        assertThat(rows.map { it.day.toString() }).containsExactly("2026-11-08", "2026-11-01").inOrder()
        assertThat(rows[0]).isEqualTo(DayRow(LocalDate.of(2026, 11, 8), 900, 1900, DayMark.LOGGED))
        assertThat(rows[1]).isEqualTo(DayRow(LocalDate.of(2026, 11, 1), 1700, 2000, DayMark.COMPLETE))
    }

    @Test
    fun `T416 L9 the month grid starts on the locale's first weekday, blanks before the 1st, whole weeks`() {
        // November 2026 starts on a Sunday.
        val sunday = MonthGrid.weeks(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)
        assertThat(sunday.first().first()).isEqualTo(LocalDate.of(2026, 11, 1))
        assertThat(sunday.all { it.size == 7 }).isTrue()
        assertThat(sunday.flatten().filterNotNull()).hasSize(30)
        assertThat(sunday.last().filterNotNull().last()).isEqualTo(LocalDate.of(2026, 11, 30))
        val monday = MonthGrid.weeks(YearMonth.of(2026, 11), DayOfWeek.MONDAY)
        assertThat(monday.first().take(6).all { it == null }).isTrue() // Mon..Sat blank, Sunday the 1st
        assertThat(monday.first()[6]).isEqualTo(LocalDate.of(2026, 11, 1))
    }

    @Test
    fun `T416 L9 Hebrew weeks start on Sunday even without a country, English follows its region`() {
        assertThat(MonthGrid.firstDayOfWeek(Locale.forLanguageTag("iw"))).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(MonthGrid.firstDayOfWeek(Locale.forLanguageTag("he"))).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(MonthGrid.firstDayOfWeek(Locale.forLanguageTag("iw-IL"))).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(MonthGrid.firstDayOfWeek(Locale.US)).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(MonthGrid.firstDayOfWeek(Locale.UK)).isEqualTo(DayOfWeek.MONDAY)
    }

    @Test
    fun `T416 CR-07 a day opens from the calendar up to a week ahead, and the months stop at the oldest`() {
        val oldest = LocalDate.of(2026, 9, 20)
        assertThat(MonthGrid.canOpen(today, today, oldest)).isTrue()
        assertThat(MonthGrid.canOpen(today.minusDays(21), today, oldest)).isTrue()
        assertThat(MonthGrid.canOpen(today.plusDays(1), today, oldest)).isTrue() // CR-07: planned meals
        assertThat(MonthGrid.canOpen(today.plusDays(7), today, oldest)).isTrue()
        assertThat(MonthGrid.canOpen(today.plusDays(8), today, oldest)).isFalse()
        assertThat(MonthGrid.canOpen(oldest.minusDays(1), today, oldest)).isFalse()
        assertThat(MonthGrid.hasPrevious(YearMonth.of(2026, 10), oldest)).isTrue()
        assertThat(MonthGrid.hasPrevious(YearMonth.of(2026, 9), oldest)).isFalse()
        assertThat(MonthGrid.hasNext(YearMonth.of(2026, 10), today)).isTrue()
        assertThat(MonthGrid.hasNext(YearMonth.of(2026, 11), today)).isFalse()
        // CR-07: late in a month, the week ahead reaches into the next one.
        assertThat(MonthGrid.hasNext(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 28))).isTrue()
        assertThat(MonthGrid.hasNext(YearMonth.of(2026, 12), LocalDate.of(2026, 11, 28))).isFalse()
    }

    @Test
    fun `F45_M2 008 dots - COMPLETE filled, PARTIAL hollow, FASTED its own mark, skip-only and pending logged`() {
        val partial = totals("2026-11-01", 1700, 3).copy(state = app.kalil.core.day.DayStateKind.PARTIAL)
        assertThat(DayHistory.mark(partial, 2000)).isEqualTo(DayMark.LOGGED)
        val fasted = totals("2026-11-01", 0, 0, entries = 0, marked = true)
            .copy(state = app.kalil.core.day.DayStateKind.FASTED)
        assertThat(DayHistory.mark(fasted, 2000)).isEqualTo(DayMark.FASTED)
        val closed = totals("2026-11-01", 300, 1, marked = true).copy(state = app.kalil.core.day.DayStateKind.COMPLETE)
        assertThat(DayHistory.mark(closed, 2000)).isEqualTo(DayMark.COMPLETE)
        val skipOnly = totals(
            "2026-11-01",
            0,
            0,
            entries = 0,
        ).copy(skipped = setOf(app.kalil.core.model.MealSlot.DINNER))
        assertThat(DayHistory.mark(skipOnly, 2000)).isEqualTo(DayMark.LOGGED)
        // A pending photo keeps a heavy day from being complete.
        val pending = totals("2026-11-01", 1900, 3, entries = 4).copy(pendingPhotos = 1)
        assertThat(DayHistory.mark(pending, 2000)).isEqualTo(DayMark.LOGGED)
    }

    @Test
    fun `F44_M1 FR-E60 History's LOGGED is LoggedDay - a planned entry ahead is not logged until its time`() {
        val ahead = totals("2026-11-07", 0, 0, entries = 1).copy(firstAt = 2_000L)
        assertThat(DayHistory.mark(ahead, 2000, now = 1_000L)).isEqualTo(DayMark.NONE)
        assertThat(DayHistory.mark(ahead, 2000, now = 2_000L)).isEqualTo(DayMark.LOGGED)
        // No time known (an older caller): an entry still counts.
        assertThat(DayHistory.mark(totals("2026-11-07", 0, 0, entries = 1), 2000, now = 1_000L))
            .isEqualTo(DayMark.LOGGED)
        val rows = DayHistory.rows(listOf(ahead), LocalDate.parse("2026-11-07"), now = 1_000L) { 2000 }
        assertThat(rows).isEmpty()
    }
}
