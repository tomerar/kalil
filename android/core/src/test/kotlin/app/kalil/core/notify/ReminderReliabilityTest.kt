package app.kalil.core.notify

import app.kalil.core.health.DailyChecks
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** SM-T-12: reminder reliability over a rolling 7 days, not counters reset by the Sunday run. */
class ReminderReliabilityTest {
    private val hour = 3_600_000L
    private val day = 24 * hour
    private val now = 1_800_000_000_000L

    private fun fired(ago: Long) = ReminderOutcome(now - ago, fired = true)

    private fun missed(ago: Long) = ReminderOutcome(now - ago, fired = false)

    @Test
    fun `SM-T-12 an alert held by quiet hours is still due the next day (old counters were reset anyway)`() {
        val week = List(6) { fired((it + 1) * day) } + List(3) { missed((it + 1) * hour) }
        assertThat(ReminderReliability.alert(week, now)).isTrue()
        // Old: Sunday 23:00 was quiet → no post, counters reset to 0 → Monday shows nothing.
        assertThat(DailyChecks.reliabilityAlert(0, 0)).isFalse()
        assertThat(ReminderReliability.alert(week, now + 12 * hour)).isTrue()
    }

    @Test
    fun `SM-T-12 without a Sunday run old weeks don't dilute this week's misses`() {
        val old = List(100) { fired(10 * day + it * hour) }
        val thisWeek = List(5) { fired((it + 1) * day) } + List(3) { missed((it + 1) * hour) }
        // Old: counters were never reset → 3 missed of 108 → no alert.
        assertThat(DailyChecks.reliabilityAlert(105, 3)).isFalse()
        assertThat(ReminderReliability.alert(old + thisWeek, now)).isTrue()
    }

    @Test
    fun `SM-T-12 an alarm missed while the phone was off is not counted as missed`() {
        val bootAt = now - 2 * hour // off 22:00–08:00, booted two hours ago
        val week = List(5) { fired((it + 1) * day) } + List(3) { missed(3 * hour + it * hour) }
        assertThat(ReminderReliability.alert(week, now)).isTrue() // old: every overnight alarm = "missed"
        assertThat(ReminderReliability.alert(week, now, lastBootAt = bootAt)).isFalse()
    }

    @Test
    fun `nothing in the window - no alert`() {
        assertThat(ReminderReliability.alert(listOf(missed(8 * day)), now)).isFalse()
    }
}
