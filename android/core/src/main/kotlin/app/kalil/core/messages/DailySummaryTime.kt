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
    private const val DAY_START_MIN = 4 * 60
    private const val DAY = 24 * 60

    fun minuteOfDay(quiet: QuietHours): Int {
        val beforeQuiet = Math.floorMod(quiet.startMin - LEAD_MIN, DAY)
        return if (sinceDayStart(beforeQuiet) < sinceDayStart(DEFAULT_MIN)) beforeQuiet else DEFAULT_MIN
    }

    private fun sinceDayStart(minute: Int) = Math.floorMod(minute - DAY_START_MIN, DAY)
}
