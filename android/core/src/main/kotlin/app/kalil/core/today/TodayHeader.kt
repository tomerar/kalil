package app.kalil.core.today

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Part of the day for Today's greeting (design-system v2 §J). */
enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }

/** DR-32: the time-of-day greeting, from the local hour. */
object Greeting {
    private const val HOURS = 24
    private const val MORNING_FROM = 5
    private const val AFTERNOON_FROM = 12
    private const val EVENING_FROM = 17
    private const val NIGHT_FROM = 22

    fun forHour(hour: Int): DayPart = when (Math.floorMod(hour, HOURS)) {
        in MORNING_FROM until AFTERNOON_FROM -> DayPart.MORNING
        in AFTERNOON_FROM until EVENING_FROM -> DayPart.AFTERNOON
        in EVENING_FROM until NIGHT_FROM -> DayPart.EVENING
        else -> DayPart.NIGHT
    }
}

/** A logging streak: [days] logged in a row, and whether this week's forgiven day is still unused. */
data class Streak(val days: Int, val freezeAvailable: Boolean)

/**
 * DR-32: the logging streak for the StreakChip. Streaks forgive (design-system Part B §1 #4, R14):
 * - today counts once something is logged, but an empty today never breaks the streak (the day isn't over);
 * - one missed day per 7 days is bridged (a "freeze"): it is not counted and does not break the streak;
 * - two missed days in a row, or a second miss within 7 days of the last freeze, end it.
 */
object LoggingStreak {
    private const val FREEZE_EVERY_DAYS = 7L

    fun of(loggedDays: Set<LocalDate>, today: LocalDate): Streak {
        var day = if (today in loggedDays) today else today.minusDays(1)
        var count = 0
        var lastFreeze: LocalDate? = null
        var latestFreeze: LocalDate? = null
        while (true) {
            if (day in loggedDays) {
                count++
            } else {
                val free = lastFreeze == null || ChronoUnit.DAYS.between(day, lastFreeze) >= FREEZE_EVERY_DAYS
                if (!free || day.minusDays(1) !in loggedDays) break
                lastFreeze = day
                if (latestFreeze == null) latestFreeze = day
            }
            day = day.minusDays(1)
        }
        val ready = latestFreeze == null || ChronoUnit.DAYS.between(latestFreeze, today) >= FREEZE_EVERY_DAYS
        return Streak(count, freezeAvailable = count > 0 && ready)
    }
}
