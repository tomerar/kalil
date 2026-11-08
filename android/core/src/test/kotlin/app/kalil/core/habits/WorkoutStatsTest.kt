package app.kalil.core.habits

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T081: weekly adherence, week streaks, micro-workout prompts within the window, evening nudge, pace. */
class WorkoutStatsTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun `adherence counts workout days this week, capped at the plan`() {
        assertThat(WorkoutStats.adherence(planned = 3, doneDays = 2)).isEqualTo(Adherence(2, 3))
        assertThat(WorkoutStats.adherence(planned = 3, doneDays = 5)).isEqualTo(Adherence(3, 3))
        assertThat(WorkoutStats.adherence(planned = 3, doneDays = 2).met).isFalse()
    }

    @Test
    fun `week streak - consecutive met weeks back from last week, this week counts once met`() {
        // oldest → last full week
        val weeks = listOf(Adherence(3, 3), Adherence(1, 3), Adherence(3, 3), Adherence(3, 3))
        assertThat(WorkoutStats.weekStreak(weeks, current = Adherence(1, 3))).isEqualTo(2)
        assertThat(WorkoutStats.weekStreak(weeks, current = Adherence(3, 3))).isEqualTo(3)
        assertThat(WorkoutStats.weekStreak(emptyList(), current = Adherence(0, 3))).isEqualTo(0)
    }

    @Test
    fun `week starts on Sunday`() {
        // Saturday → the Sunday before
        assertThat(WorkoutStats.weekStart(LocalDate.of(2026, 11, 7))).isEqualTo(LocalDate.of(2026, 11, 1))
        assertThat(WorkoutStats.weekStart(LocalDate.of(2026, 11, 8))).isEqualTo(LocalDate.of(2026, 11, 8))
    }

    @Test
    fun `micro-workout prompts - evenly spread inside the window, next one after now`() {
        assertThat(
            MicroWorkouts.promptTimes(count = 3, startMin = at(10), endMin = at(19)),
        ).containsExactly(at(10), at(14, 30), at(19)).inOrder()
        assertThat(MicroWorkouts.promptTimes(count = 1, startMin = at(10), endMin = at(19))).containsExactly(at(14, 30))
        assertThat(MicroWorkouts.promptTimes(count = 0, startMin = at(10), endMin = at(19))).isEmpty()
        assertThat(
            MicroWorkouts.next(count = 3, startMin = at(10), endMin = at(19), nowMin = at(12)),
        ).isEqualTo(at(14, 30))
        assertThat(MicroWorkouts.next(count = 3, startMin = at(10), endMin = at(19), nowMin = at(19))).isNull()
    }

    @Test
    fun `evening nudge - only on a planned day with nothing done, once, at 19 00`() {
        assertThat(WorkoutStats.eveningNudgeDue(plannedToday = true, doneToday = false)).isTrue()
        assertThat(WorkoutStats.eveningNudgeDue(plannedToday = true, doneToday = true)).isFalse()
        assertThat(WorkoutStats.eveningNudgeDue(plannedToday = false, doneToday = false)).isFalse()
        assertThat(WorkoutStats.EVENING_NUDGE_MIN).isEqualTo(at(19))
    }

    @Test
    fun `run pace from distance and duration`() {
        assertThat(WorkoutStats.paceSecPerKm(durationMin = 30, distanceM = 5000)).isEqualTo(360) // 6:00 /km
        assertThat(WorkoutStats.paceSecPerKm(durationMin = 30, distanceM = 0)).isNull()
        assertThat(WorkoutStats.paceSecPerKm(durationMin = 30, distanceM = null)).isNull()
    }

    @Test
    fun `move ring - a workout closes it, otherwise the better of micro-workouts and steps`() {
        assertThat(
            WorkoutStats.moveRing(workoutDone = true, microDone = 0, microTarget = 3, steps = null, stepGoal = 8000),
        ).isEqualTo(1f)
        assertThat(WorkoutStats.moveRing(false, 1, 3, 2000, 8000)).isWithin(1e-6f).of(1f / 3)
        assertThat(WorkoutStats.moveRing(false, 0, 3, 6000, 8000)).isWithin(1e-6f).of(0.75f)
        assertThat(WorkoutStats.moveRing(false, 5, 3, 20000, 8000)).isEqualTo(1f)
        assertThat(WorkoutStats.moveRing(false, 0, 0, null, 0)).isEqualTo(0f)
    }

    @Test
    fun `two workouts on the same weekday plan one workout day (review M2)`() {
        val tue = 1 shl 1
        val thu = 1 shl 3
        assertThat(WorkoutStats.plannedDays(listOf(tue, tue, thu))).isEqualTo(2)
        assertThat(WorkoutStats.plannedDays(emptyList())).isEqualTo(0)
    }
}
