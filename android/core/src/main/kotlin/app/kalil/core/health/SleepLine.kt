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
    const val SHORT_NIGHT_MINUTES = 6 * 60 // assumed threshold, to confirm (spec › assumptions)

    /** 14:00 local: the line ends; the app's read and its home tick use the same minute (T634 PT-11). */
    const val UNTIL_MINUTE = 14 * 60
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

    /**
     * T634 R-2 (A-33): whether today's night is still worth reading again ([minutes] null = none known yet). A night
     * that would show the line (under 6 h) may still be partial — a watch that splits the night or syncs late — so it
     * is read again (every 30 min, the caller's cadence) until 14:00, when the line ends anyway; a full night stops.
     */
    fun readAgain(minutes: Int?, nowMinute: Int): Boolean =
        minutes == null || (minutes < SHORT_NIGHT_MINUTES && nowMinute < UNTIL_MINUTE)
}
