package app.kalil.core.habits

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** DR-B03 (ux-flows §5 Workouts): one row per day for the steps chart and the micro-workout bars. */
class MovementHistoryTest {
    private val today = LocalDate.of(2026, 11, 9)

    @Test
    fun `DR-B03 one row per day, oldest first, ending today`() {
        val days = WorkoutStats.dailyMovement(today, 7, emptyMap(), emptyList())
        assertThat(days.map { it.day }).isEqualTo((6L downTo 0L).map { today.minusDays(it) })
        assertThat(days.all { it.steps == null && it.microDone == 0 }).isTrue()
    }

    @Test
    fun `DR-B03 steps and micro-workouts land on their day, older or newer days are left out`() {
        val steps = mapOf(
            today to 6240,
            today.minusDays(2) to 9100,
            today.minusDays(7) to 5000, // outside 7 days
        )
        val micro = listOf(today, today, today.minusDays(1), today.minusDays(30), today.plusDays(1))
        val days = WorkoutStats.dailyMovement(today, 7, steps, micro)
        assertThat(days.last()).isEqualTo(DayMovement(today, 6240, 2))
        assertThat(days[days.size - 2]).isEqualTo(DayMovement(today.minusDays(1), null, 1))
        assertThat(days[days.size - 3]).isEqualTo(DayMovement(today.minusDays(2), 9100, 0))
        assertThat(days.sumOf { it.microDone }).isEqualTo(3)
    }

    @Test
    fun `DR-B03 a zero or negative window is empty`() {
        assertThat(WorkoutStats.dailyMovement(today, 0, emptyMap(), emptyList())).isEmpty()
    }
}
