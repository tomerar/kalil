package app.kalil.core.history

import app.kalil.core.target.DayTarget
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * One logical day's totals (T416): [kcal] and [meals] count only manual or confirmed entries (the adaptive target's
 * inputs), [entries] counts every live entry (a pending photo still means "he logged something").
 */
data class DayTotals(
    val day: LocalDate,
    val kcal: Int,
    val meals: Int,
    val entries: Int,
    val markedComplete: Boolean,
    /** 008 FR-E41: the stored state, the skipped slots and the photos waiting for details (schema 4). */
    val state: app.kalil.core.day.DayStateKind? = null,
    val skipped: Set<app.kalil.core.model.MealSlot> = emptySet(),
    val pendingPhotos: Int = 0,
    /** 008 FR-E60: the day's earliest live entry time (null = unknown: an entry then counts as logged). */
    val firstAt: Long? = null,
)

/**
 * The calendar dot: none, hollow (some logging), filled (a complete day, DR-09); 008 FR-E43: FASTED — a hollow dot
 * whose TalkBack says „צום“.
 */
enum class DayMark { NONE, LOGGED, COMPLETE, FASTED }

/** One History row: the date, kcal vs that day's target, and its mark. */
data class DayRow(val day: LocalDate, val kcal: Int, val targetKcal: Int, val mark: DayMark)

/** T416 (US-L8, L9): what History shows for each day. */
object DayHistory {
    /** FR-E42/E43 (complete = the target's rule) and FR-E60 (logged = an entry, a state or a skip). */
    fun mark(t: DayTotals?, targetKcal: Int, now: Long = Long.MAX_VALUE): DayMark {
        if (t == null) return DayMark.NONE
        // A-4: a FASTED row on a day with food reads as no state.
        val state = t.state.takeUnless { it == app.kalil.core.day.DayStateKind.FASTED && t.entries > 0 }
        return when {
            state == app.kalil.core.day.DayStateKind.FASTED && t.pendingPhotos == 0 -> DayMark.FASTED
            DayTarget.isComplete(
                t.kcal,
                t.meals,
                t.markedComplete && state == t.state,
                targetKcal,
                state,
                t.pendingPhotos,
            ) ->
                DayMark.COMPLETE
            app.kalil.core.day.LoggedDay.isLogged(
                if (t.entries > 0) listOf(t.firstAt ?: Long.MIN_VALUE) else emptyList(),
                now,
                app.kalil.core.day.DayRowState(state, t.skipped, t.markedComplete),
            ) -> DayMark.LOGGED
            else -> DayMark.NONE
        }
    }

    /** Days with something to show, newest first, up to [today] (a future day from a clock change is left out). */
    fun rows(
        totals: List<DayTotals>,
        today: LocalDate,
        now: Long = Long.MAX_VALUE,
        targetOn: (LocalDate) -> Int,
    ): List<DayRow> =
        totals.filter { it.day <= today }
            .sortedByDescending { it.day }
            .mapNotNull { t ->
                val target = targetOn(t.day)
                val mark = mark(t, target, now)
                if (mark == DayMark.NONE) null else DayRow(t.day, t.kcal, target, mark)
            }
}

/** T416: the month calendar's grid and limits. */
object MonthGrid {
    private const val WEEK = 7

    /** Whole weeks of [month], starting on [firstDay]; null = a blank cell outside the month. */
    fun weeks(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
        val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + WEEK) % WEEK
        val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        val padded = cells + List((WEEK - cells.size % WEEK) % WEEK) { null }
        return padded.chunked(WEEK)
    }

    /**
     * The locale's first weekday. A language-only Hebrew locale ("iw"/"he", as the app's language setting makes it)
     * has no region to ask, so it gets Israel's (Sunday).
     */
    fun firstDayOfWeek(locale: Locale): DayOfWeek {
        val hebrew = locale.language == "iw" || locale.language == "he"
        val regional = if (hebrew && locale.country.isEmpty()) Locale.forLanguageTag("he-IL") else locale
        return WeekFields.of(regional).firstDayOfWeek
    }

    /** Any day back to [oldest], and up to a week ahead (CR-07: planned meals, G19). */
    fun canOpen(day: LocalDate, today: LocalDate, oldest: LocalDate): Boolean = day in oldest..latest(today)

    fun hasPrevious(month: YearMonth, oldest: LocalDate): Boolean = month > YearMonth.from(oldest)

    fun hasNext(month: YearMonth, today: LocalDate): Boolean = month < YearMonth.from(latest(today))

    /** CR-07: the last day that can be opened — a planned meal can be [CopyPlan.MAX_DAYS_AHEAD] days ahead. */
    fun latest(today: LocalDate): LocalDate = today.plusDays(app.kalil.core.food.CopyPlan.MAX_DAYS_AHEAD)
}
