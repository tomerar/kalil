package app.kalil.core.health

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T110 R02 / R04: early warnings that keep the motivation engine and Claude sync alive. */
class DailyChecksTest {
    private val expiry = LocalDate.of(2026, 12, 1)

    @Test
    fun `R02 token reminders at 14 days, 3 days and on expiry, each once`() {
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 11, 10), lastSent = null)).isNull()
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 11, 17), lastSent = null)).isEqualTo(14)
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 11, 20), lastSent = 14)).isNull()
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 11, 28), lastSent = 14)).isEqualTo(3)
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 12, 2), lastSent = 3)).isEqualTo(0)
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 12, 3), lastSent = 0)).isNull()
        // Set up late (5 days left): only the 3-day one is still ahead, the 14-day one is sent now.
        assertThat(DailyChecks.tokenReminder(expiry, LocalDate.of(2026, 11, 26), lastSent = null)).isEqualTo(14)
    }

    @Test
    fun `R04 weekly self-check alerts when more than a fifth of reminders were missed`() {
        assertThat(DailyChecks.reliabilityAlert(fired = 40, missed = 2)).isFalse()
        assertThat(DailyChecks.reliabilityAlert(fired = 20, missed = 6)).isTrue()
        assertThat(DailyChecks.reliabilityAlert(fired = 1, missed = 1)).isFalse() // too few to judge
    }
}
