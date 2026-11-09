package app.kalil.core.notify

import app.kalil.core.health.DailyChecks

/** One scheduled reminder: when it was due and whether it fired. */
data class ReminderOutcome(val scheduledAt: Long, val fired: Boolean)

/**
 * Reminder reliability (R04, SM-T-12) over a rolling 7 days: no counters to reset, so a check held by quiet
 * hours or a skipped Sunday changes nothing. An alarm due before the last boot was missed because the phone was
 * off, not because the OS killed it — it does not count.
 */
object ReminderReliability {
    private const val WINDOW_MILLIS = 7 * 24 * 3_600_000L

    fun alert(outcomes: List<ReminderOutcome>, now: Long, lastBootAt: Long? = null): Boolean {
        val window = outcomes.filter { it.scheduledAt in (now - WINDOW_MILLIS + 1)..now }
        val fired = window.count { it.fired }
        val missed = window.count { !it.fired && (lastBootAt == null || it.scheduledAt >= lastBootAt) }
        return DailyChecks.reliabilityAlert(fired, missed)
    }
}
