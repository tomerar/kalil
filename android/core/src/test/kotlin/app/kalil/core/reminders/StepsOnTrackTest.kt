package app.kalil.core.reminders

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * DR-06 (FR-020): the walk reminder asks whether today's steps keep pace with the goal. The goal is
 * spread evenly over the waking day (the end of quiet hours to their start).
 */
class StepsOnTrackTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    // Waking day 07:00–22:00 = 900 minutes.
    private val quiet = QuietHours(at(22), at(7))

    @Test
    fun `DR-06 on pace means no walk reminder`() {
        // 17:00 → 600 of 900 minutes → 2/3 of 9000 = 6000 expected.
        assertThat(ReminderRules.stepsOnTrack(6000, 9000, at(17), quiet)).isTrue()
        assertThat(ReminderRules.stepsOnTrack(7200, 9000, at(17), quiet)).isTrue()
    }

    @Test
    fun `DR-06 behind pace means the walk reminder shows`() {
        assertThat(ReminderRules.stepsOnTrack(5999, 9000, at(17), quiet)).isFalse()
        assertThat(ReminderRules.stepsOnTrack(0, 9000, at(12), quiet)).isFalse()
    }

    @Test
    fun `DR-06 goal met is always on track`() {
        assertThat(ReminderRules.stepsOnTrack(9000, 9000, at(8), quiet)).isTrue()
        assertThat(ReminderRules.stepsOnTrack(12000, 9000, at(21, 59), quiet)).isTrue()
    }

    @Test
    fun `DR-06 at the start of the day nothing is expected yet`() {
        assertThat(ReminderRules.stepsOnTrack(0, 9000, at(7), quiet)).isTrue()
    }

    @Test
    fun `DR-06 after the waking day the whole goal is expected`() {
        assertThat(ReminderRules.stepsOnTrack(8999, 9000, at(22, 30), quiet)).isFalse()
        assertThat(ReminderRules.stepsOnTrack(8999, 9000, at(23, 59), quiet)).isFalse()
    }

    @Test
    fun `DR-06 quiet hours that do not wrap midnight`() {
        // Quiet 01:00–06:00 → waking 06:00–01:00 (19 h = 1140 min); 15:30 = 570 min in → half the goal.
        val late = QuietHours(at(1), at(6))
        assertThat(ReminderRules.stepsOnTrack(4000, 8000, at(15, 30), late)).isTrue()
        assertThat(ReminderRules.stepsOnTrack(3999, 8000, at(15, 30), late)).isFalse()
        // 00:30 is still the waking day (1110 of 1140 min).
        assertThat(ReminderRules.stepsOnTrack(7700, 8000, at(0, 30), late)).isFalse()
    }

    @Test
    fun `DR-06 no quiet hours spreads the goal over the whole day`() {
        val none = QuietHours(0, 0)
        assertThat(ReminderRules.stepsOnTrack(4000, 8000, at(12), none)).isTrue()
        assertThat(ReminderRules.stepsOnTrack(3999, 8000, at(12), none)).isFalse()
    }

    @Test
    fun `DR-06 a zero goal is always on track`() {
        assertThat(ReminderRules.stepsOnTrack(0, 0, at(17), quiet)).isTrue()
    }
}
