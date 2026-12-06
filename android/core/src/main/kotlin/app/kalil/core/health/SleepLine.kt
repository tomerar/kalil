package app.kalil.core.health

import app.kalil.core.logicalday.LogicalDay
import java.time.LocalDate

/**
 * 012 FR-W34: the quiet home line after a short night. Shown when [day]'s night is known and under 6 h 00 min, only on
 * today's home ([day] == [today], never a past day), from the read until 14:00 local, and not after ✕ for that day
 * ([dismissedDay]). [nowMinute] = minutes since local midnight; before the day start (00:00–03:59) the logical day's
 * 14:00 is already past. A statement, never a notification (the caller only draws it).
 */
object SleepLine {
    private const val SHORT_NIGHT_MINUTES = 6 * 60 // assumed threshold, to confirm (spec › assumptions)
    private const val UNTIL_MINUTE = 14 * 60
    private const val MINUTES_PER_HOUR = 60

    fun show(
        minutes: Int?,
        day: LocalDate,
        today: LocalDate,
        nowMinute: Int,
        dismissedDay: LocalDate?,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Boolean = minutes != null &&
        minutes < SHORT_NIGHT_MINUTES &&
        day == today &&
        dismissedDay != day &&
        nowMinute >= dayStartHour * MINUTES_PER_HOUR &&
        nowMinute < UNTIL_MINUTE
}
