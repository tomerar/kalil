package app.kalil.core.day

import app.kalil.core.habits.WorkoutStats
import java.time.LocalDate

/** „השבוע: 3 מתוך 3“, or „שבוע שעבר: 6 מתוך 7“ when [lastWeek] (FR-E61, NC-1 (a), G8-21). */
data class WeekCount(val logged: Int, val of: Int, val lastWeek: Boolean)

/** One Progress bar (FR-E62): [days] = the week's days so far (7 for a past week). */
data class WeekBar(val weekStart: LocalDate, val logged: Int, val paused: Int, val days: Int, val inProgress: Boolean)

/**
 * 008 FR-E61, FR-E62 (D-73): consistency instead of the streak. Logged days come from [LoggedDay] (FR-E60); paused
 * = Sick/Break days. Weeks run Sunday–Saturday (the weekly summary's week).
 */
object Consistency {
    private const val WEEK = 7L

    /**
     * This week: its days before today, plus today once it is logged; paused days and days before [firstDataDay]
     * left out (G8-20). Nothing to count yet → last week's figure; nothing there either (or no data at all) → null.
     */
    fun week(logged: Set<LocalDate>, paused: Set<LocalDate>, today: LocalDate, firstDataDay: LocalDate?): WeekCount? {
        firstDataDay ?: return null
        val start = WorkoutStats.weekStart(today)
        val days = dates(start, today.minusDays(1)) + listOfNotNull(today.takeIf { it in logged })
        val counted = days.filter { it !in paused && it >= firstDataDay }
        if (counted.isNotEmpty()) return WeekCount(counted.count { it in logged }, counted.size, lastWeek = false)
        val last = dates(start.minusDays(WEEK), start.minusDays(1)).filter { it !in paused && it >= firstDataDay }
        return if (last.isEmpty()) null else WeekCount(last.count { it in logged }, last.size, lastWeek = true)
    }

    /**
     * Up to [weeks] bars, oldest first; the last is this week, in progress (days up to today). BUG-186: weeks that end
     * before [firstDataDay] are left out — no 0 bars for the time before Kalil had data.
     */
    fun bars(
        logged: Set<LocalDate>,
        paused: Set<LocalDate>,
        today: LocalDate,
        firstDataDay: LocalDate?,
        weeks: Int,
    ): List<WeekBar> {
        val thisWeek = WorkoutStats.weekStart(today)
        return (weeks - 1 downTo 0).filter { back ->
            val end = thisWeek.minusWeeks(back.toLong()).plusDays(WEEK - 1)
            back == 0 || firstDataDay == null || !end.isBefore(firstDataDay)
        }.map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            val end = minOf(start.plusDays(WEEK - 1), today)
            val days = dates(start, end).filter { firstDataDay == null || it >= firstDataDay }
            WeekBar(
                weekStart = start,
                logged = days.count { it in logged && it !in paused },
                paused = days.count { it in paused },
                days = dates(start, end).size,
                inProgress = back == 0,
            )
        }
    }

    private fun dates(from: LocalDate, to: LocalDate): List<LocalDate> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
}
