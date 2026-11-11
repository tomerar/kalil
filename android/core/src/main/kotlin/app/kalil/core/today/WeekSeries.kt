package app.kalil.core.today

import java.time.LocalDate

/** One measured value on a day, with the moment it was recorded (epoch millis or any increasing stamp). */
data class DayValue<T : Any>(val day: LocalDate, val at: Long, val value: T)

/**
 * DR-31 / T461: the 7-day series behind the Today detail sheets (drinks, weight, steps, workouts, quick exercises).
 * Always the 7 days ending on the last day, oldest first. A day with nothing measured is null (not 0) — the sparkline
 * skips it and TalkBack says "none"; counts (a day with no workout really is 0) use [counts].
 */
object WeekSeries {
    const val DAYS = 7

    /** The 7 days ending on [lastDay], oldest first. */
    fun days(lastDay: LocalDate): List<LocalDate> = (DAYS - 1 downTo 0).map { lastDay.minusDays(it.toLong()) }

    /** Each day's value from [values]; a missing day is null. */
    fun <T : Any> of(values: Map<LocalDate, T>, lastDay: LocalDate): List<T?> = days(lastDay).map { values[it] }

    /** The last value of each day (by [DayValue.at]) — e.g. weight: the day's last weigh-in. */
    fun <T : Any> lastPerDay(points: List<DayValue<T>>, lastDay: LocalDate): List<T?> =
        of(points.groupBy { it.day }.mapValues { (_, v) -> v.maxBy { it.at }.value }, lastDay)

    /** How many of [done] fall on each day; a day without any is 0. */
    fun counts(done: Iterable<LocalDate>, lastDay: LocalDate): List<Int> {
        val perDay = done.groupingBy { it }.eachCount()
        return days(lastDay).map { perDay[it] ?: 0 }
    }
}
