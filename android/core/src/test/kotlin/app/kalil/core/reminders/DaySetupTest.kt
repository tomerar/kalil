package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T255 (A8): onboarding day setup — wake/sleep → quiet hours, meal windows checked against the awake day. */
class DaySetupTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun `quiet hours start 30 min before sleep and end at wake-up`() {
        assertThat(DaySetup.quietHours(wakeMin = at(7), sleepMin = at(23))).isEqualTo(QuietHours(at(22, 30), at(7)))
        assertThat(DaySetup.quietHours(wakeMin = at(6), sleepMin = at(0, 15))).isEqualTo(QuietHours(at(23, 45), at(6)))
    }

    @Test
    fun `the defaults give today's default quiet hours`() {
        assertThat(
            DaySetup.quietHours(DaySetup.DEFAULT_WAKE, DaySetup.DEFAULT_SLEEP),
        ).isEqualTo(QuietHours(at(22, 30), at(7)))
    }

    @Test
    fun `a day shorter than 8 hours awake is refused`() {
        assertThat(DaySetup.check(at(7), at(13), emptyList())).contains(DaySetup.Problem.SHORT_DAY)
        assertThat(DaySetup.check(at(7), at(7), emptyList())).contains(DaySetup.Problem.SHORT_DAY)
        assertThat(DaySetup.check(at(7), at(23), emptyList())).isEmpty()
    }

    @Test
    fun `meal windows must end after they start and sit inside the awake day`() {
        val ok = listOf(MealWindow(MealSlot.LUNCH, at(12, 30), at(14)))
        assertThat(DaySetup.check(at(7), at(23), ok)).isEmpty()
        val backwards = listOf(MealWindow(MealSlot.LUNCH, at(14), at(12)))
        assertThat(DaySetup.check(at(7), at(23), backwards)).contains(DaySetup.Problem.WINDOW_ORDER)
        val asleep = listOf(MealWindow(MealSlot.BREAKFAST, at(5), at(6)))
        assertThat(DaySetup.check(at(7), at(23), asleep)).contains(DaySetup.Problem.WINDOW_OUTSIDE_DAY)
        // The last half hour before sleep is already quiet hours: no meal reminder could arrive there.
        val tooLate = listOf(MealWindow(MealSlot.DINNER, at(21), at(22, 45)))
        assertThat(DaySetup.check(at(7), at(23), tooLate)).contains(DaySetup.Problem.WINDOW_OUTSIDE_DAY)
        // A late dinner for a night owl (sleep 01:00) is fine.
        val late = listOf(MealWindow(MealSlot.DINNER, at(22), at(23, 30)))
        assertThat(DaySetup.check(at(9), at(1), late)).isEmpty()
    }
}
