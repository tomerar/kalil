package app.kalil.core.reminders

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * T496 (owner 2026-11-30): the weigh-in follows the wake-up time. The untouched default (07:30) that falls inside the
 * quiet hours rings 15 min after they end; a time he chose himself stays — and still gets the quiet warning.
 */
class T496WeighInWakeTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private val default = ReminderSchedule.Daily(at(7, 30))

    @Test
    fun `F31_G3 quiet ends 08-00 - the untouched 07-30 default rings at 08-15 and shows no quiet warning`() {
        val quiet = QuietHours(at(22, 30), at(8))
        val effective = ReminderRules.effectiveWeighIn(default, quiet)
        assertThat(effective).isEqualTo(ReminderSchedule.Daily(at(8, 15)))
        assertThat(ReminderRules.inQuiet(effective, quiet)).isFalse()
    }

    @Test
    fun `F31_G3 boundary - quiet ends exactly 07-30 (the default is the first awake minute) - stays 07-30`() {
        assertThat(ReminderRules.effectiveWeighIn(default, QuietHours(at(23), at(7, 30)))).isEqualTo(default)
        // One minute later the default is quiet → 07:46.
        assertThat(ReminderRules.effectiveWeighIn(default, QuietHours(at(23), at(7, 31))))
            .isEqualTo(ReminderSchedule.Daily(at(7, 46)))
    }

    @Test
    fun `F31_G3 a late riser - quiet ends 11-00 - 11-15, and a wake-up past midnight wraps`() {
        assertThat(ReminderRules.effectiveWeighIn(default, QuietHours(at(2), at(11))))
            .isEqualTo(ReminderSchedule.Daily(at(11, 15)))
        // Night shift: asleep 06:00–23:50 → 15 min after waking is 00:05.
        assertThat(ReminderRules.effectiveWeighIn(default, QuietHours(at(6), at(23, 50))))
            .isEqualTo(ReminderSchedule.Daily(at(0, 5)))
    }

    @Test
    fun `F31_E2 quiet ends 07-00 - the 07-30 default is awake already and stays 07-30`() {
        assertThat(ReminderRules.effectiveWeighIn(default, QuietHours(at(22, 30), at(7)))).isEqualTo(default)
    }

    @Test
    fun `F31_E2 a time he chose at 07-30 inside quiet hours stays 07-30 and still warns`() {
        val quiet = QuietHours(at(22, 30), at(8))
        val effective = ReminderRules.effectiveWeighIn(default, quiet, chosen = true)
        assertThat(effective).isEqualTo(default)
        assertThat(ReminderRules.inQuiet(effective, quiet)).isTrue()
    }

    @Test
    fun `F31_E2 any time other than the shipped default is his own - 06-45 inside quiet stays and warns`() {
        val quiet = QuietHours(at(22, 30), at(8))
        val his = ReminderSchedule.Daily(at(6, 45))
        assertThat(ReminderRules.weighInChosen(his)).isTrue()
        assertThat(ReminderRules.weighInChosen(default)).isFalse()
        assertThat(ReminderRules.effectiveWeighIn(his, quiet)).isEqualTo(his)
        assertThat(ReminderRules.inQuiet(his, quiet)).isTrue()
    }
}
