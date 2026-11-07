package app.kalil.core.habits

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MealTimingTest {
    private val windows = DefaultSchedule.mealWindows // 08:00–09:30, 12:30–14:00, 16:30–17:30, 19:00–20:30

    @Test
    fun `inside a window - that slot, on schedule`() {
        assertThat(
            MealTiming.classify(windows, 13 * 60),
        ).isEqualTo(MealTiming.Result(MealSlot.LUNCH, offSchedule = false))
        assertThat(
            MealTiming.classify(windows, 8 * 60),
        ).isEqualTo(MealTiming.Result(MealSlot.BREAKFAST, offSchedule = false))
        assertThat(
            MealTiming.classify(windows, 20 * 60 + 30),
        ).isEqualTo(MealTiming.Result(MealSlot.DINNER, offSchedule = false))
    }

    @Test
    fun `outside every window - off schedule snack`() {
        assertThat(
            MealTiming.classify(windows, 22 * 60),
        ).isEqualTo(MealTiming.Result(MealSlot.SNACK, offSchedule = true))
        assertThat(
            MealTiming.classify(windows, 11 * 60),
        ).isEqualTo(MealTiming.Result(MealSlot.SNACK, offSchedule = true))
    }

    @Test
    fun `no windows configured - snack, not off schedule`() {
        assertThat(
            MealTiming.classify(emptyList(), 600),
        ).isEqualTo(MealTiming.Result(MealSlot.SNACK, offSchedule = false))
    }
}
