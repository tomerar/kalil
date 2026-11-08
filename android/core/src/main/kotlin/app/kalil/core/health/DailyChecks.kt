package app.kalil.core.health

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Daily self-checks (T110): GitHub token expiry (R02) and reminder reliability (R04). */
object DailyChecks {
    private val TOKEN_THRESHOLDS = listOf(14, 3, 0)
    private const val MIN_REMINDERS = 5
    private const val MAX_MISSED_SHARE = 0.2

    /** The reminder threshold to send now (14, 3 or 0 days left), or null; each threshold once. */
    fun tokenReminder(expiry: LocalDate, today: LocalDate, lastSent: Int?): Int? {
        val left = ChronoUnit.DAYS.between(today, expiry)
        // The most urgent threshold already reached and not sent yet.
        return TOKEN_THRESHOLDS.filter { left <= it && (lastSent == null || it < lastSent) }.minOrNull()
    }

    fun reliabilityAlert(fired: Int, missed: Int): Boolean {
        val total = fired + missed
        return total >= MIN_REMINDERS && missed > total * MAX_MISSED_SHARE
    }
}
