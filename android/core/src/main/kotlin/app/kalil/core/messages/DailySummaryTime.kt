package app.kalil.core.messages

import app.kalil.core.reminders.QuietHours

/**
 * When Claude's daily SUMMARY is delivered (A2, contracts/data-repo-layout.md › Delivery rules):
 * 22:00, or 30 min before quiet hours start if that is earlier in the owner's day (day starts 04:00).
 * Exported in profile.json so the review task writes the summary for that minute.
 */
object DailySummaryTime {
    const val DEFAULT_MIN = 22 * 60
    private const val LEAD_MIN = 30

    /** A summary written before noon would sum up almost nothing. */
    private const val EARLIEST_MIN = 12 * 60
    private const val DAY_START_MIN = 4 * 60
    private const val DAY = 24 * 60

    fun minuteOfDay(quiet: QuietHours): Int {
        val beforeQuiet = Math.floorMod(quiet.startMin - LEAD_MIN, DAY)
        val rel = sinceDayStart(beforeQuiet)
        return when {
            // An evening quiet start (owner goes to bed early): 30 min before it.
            rel in sinceDayStart(EARLIEST_MIN) until sinceDayStart(DEFAULT_MIN) -> beforeQuiet
            // Quiet hours that start at night or in the morning (night shift): the usual 22:00 if awake then.
            !quiet.contains(DEFAULT_MIN) -> DEFAULT_MIN
            else -> beforeQuiet
        }
    }

    private fun sinceDayStart(minute: Int) = Math.floorMod(minute - DAY_START_MIN, DAY)
}
