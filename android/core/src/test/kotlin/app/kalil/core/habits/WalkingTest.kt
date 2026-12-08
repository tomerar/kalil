package app.kalil.core.habits

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** 009 T564 (FR-RX40…RX42, NC-2 (a)): brisk walking minutes and the gradual weekly goal. */
class WalkingTest {
    private val zone = ZoneId.of("Asia/Jerusalem")

    @Test
    fun `a minute counts from 100 steps, not at 99`() {
        assertThat(WalkMinutes.cadence(listOf(99L, 100L, 101L, 0L, 140L))).isEqualTo(3)
        assertThat(WalkMinutes.ofDay(listOf(99L, 99L), loggedMin = 0)).isEqualTo(0)
        assertThat(WalkMinutes.ofDay(listOf(100L, 100L), loggedMin = 0)).isEqualTo(2)
    }

    @Test
    fun `a logged 30-minute walk beats 25 cadence minutes, never added on top`() {
        val buckets = List(25) { 110L } + List(20) { 40L }
        assertThat(WalkMinutes.ofDay(buckets, loggedMin = 30)).isEqualTo(30)
        assertThat(WalkMinutes.ofDay(buckets, loggedMin = 10)).isEqualTo(25)
        assertThat(WalkMinutes.ofDay(emptyList(), loggedMin = 0)).isEqualTo(0)
    }

    @Test
    fun `the logical day runs 04 to 04 and follows DST - 23 and 25 hours`() {
        // Israel: clocks forward Fri 2026-03-27 02:00, back Sun 2026-10-25 02:00.
        val spring = WalkMinutes.dayRange(LocalDate.of(2026, 3, 26), zone)
        assertThat(Duration.between(spring.first, spring.second).toMinutes()).isEqualTo(23 * 60)
        val fall = WalkMinutes.dayRange(LocalDate.of(2026, 10, 24), zone)
        assertThat(Duration.between(fall.first, fall.second).toMinutes()).isEqualTo(25 * 60)
        val plain = WalkMinutes.dayRange(LocalDate.of(2026, 11, 7), zone)
        assertThat(plain.first).isEqualTo(LocalDate.of(2026, 11, 7).atTime(4, 0).atZone(zone).toInstant())
        assertThat(Duration.between(plain.first, plain.second).toMinutes()).isEqualTo(24 * 60)
    }

    @Test
    fun `a week across DST sums its seven days, Sunday to Saturday`() {
        val sunday = LocalDate.of(2026, 3, 22)
        val days = (0L..7L).associate { sunday.plusDays(it) to 20 } // the next Sunday is not this week
        assertThat(WalkMinutes.week(days, LocalDate.of(2026, 3, 27))).isEqualTo(140)
        assertThat(WalkMinutes.week(days - sunday.plusDays(3), sunday.plusDays(6))).isEqualTo(120)
        assertThat(WalkMinutes.week(emptyMap(), sunday)).isEqualTo(0)
    }

    @Test
    fun `the first goal is the two-week average rounded to 10, at least 60 and at most the target`() {
        val thisWeek = LocalDate.of(2026, 11, 1)

        fun first(a: Int, b: Int, target: Int = WalkGoal.DEFAULT_TARGET) =
            WalkGoal.next(null, mapOf(thisWeek.minusWeeks(2) to a, thisWeek.minusWeeks(1) to b), thisWeek, target)
        assertThat(first(80, 100)).isEqualTo(WalkGoalState(90, thisWeek))
        assertThat(first(80, 89)).isEqualTo(WalkGoalState(80, thisWeek)) // 84.5 → 80
        assertThat(first(80, 90)).isEqualTo(WalkGoalState(90, thisWeek)) // 85 → 90
        assertThat(first(10, 0)).isEqualTo(WalkGoalState(60, thisWeek))
        assertThat(first(300, 280)).isEqualTo(WalkGoalState(150, thisWeek))
        assertThat(first(10, 0, target = 40)).isEqualTo(WalkGoalState(40, thisWeek))
        assertThat(WalkGoal.next(null, emptyMap(), thisWeek, 150)).isEqualTo(WalkGoalState(60, thisWeek))
    }

    @Test
    fun `plus 15 after a met week, unchanged after a missed one, never above the target`() {
        val w0 = LocalDate.of(2026, 10, 4)
        val start = WalkGoalState(90, w0)
        val met = mapOf(w0 to 95)
        assertThat(WalkGoal.next(start, met, w0.plusWeeks(1), 150)).isEqualTo(WalkGoalState(105, w0.plusWeeks(1)))
        assertThat(
            WalkGoal.next(start, mapOf(w0 to 89), w0.plusWeeks(1), 150),
        ).isEqualTo(WalkGoalState(90, w0.plusWeeks(1)))
        // Three weeks later: met, missed, met → 90 + 15 + 0 + 15.
        val weeks = mapOf(w0 to 90, w0.plusWeeks(1) to 20, w0.plusWeeks(2) to 120)
        assertThat(WalkGoal.next(start, weeks, w0.plusWeeks(3), 150).goal).isEqualTo(120)
        assertThat(WalkGoal.next(WalkGoalState(140, w0), mapOf(w0 to 200), w0.plusWeeks(1), 150).goal).isEqualTo(150)
        // The same week again: nothing moves (the week is not over).
        assertThat(WalkGoal.next(start, met, w0, 150)).isEqualTo(start)
    }

    @Test
    fun `Kalil never lowers it - a lower target he set does, and a clock set back starts nothing new`() {
        val w0 = LocalDate.of(2026, 10, 4)
        assertThat(WalkGoal.next(WalkGoalState(120, w0), emptyMap(), w0.plusWeeks(4), 150).goal).isEqualTo(120)
        assertThat(WalkGoal.next(WalkGoalState(120, w0), emptyMap(), w0, 90).goal).isEqualTo(90)
        assertThat(WalkGoal.next(WalkGoalState(120, w0), emptyMap(), w0.minusWeeks(1), 150))
            .isEqualTo(WalkGoalState(120, w0))
    }

    @Test
    fun `the target is 30 to 300 in steps of 10`() {
        assertThat(WalkGoal.clampTarget(20)).isEqualTo(30)
        assertThat(WalkGoal.clampTarget(310)).isEqualTo(300)
        assertThat(WalkGoal.clampTarget(155)).isEqualTo(160)
        assertThat(WalkGoal.clampTarget(150)).isEqualTo(150)
    }

    // ---- 014 T690: the walk suggestion (plan §3.5, A-26) ------------------------------------------------------------

    @Test
    fun `T690 walk minutes for the steps left - ceil of remaining over 100, capped at 90`() {
        assertThat(WalkMinutes.forRemaining(1)).isEqualTo(1)
        assertThat(WalkMinutes.forRemaining(100)).isEqualTo(1)
        assertThat(WalkMinutes.forRemaining(101)).isEqualTo(2)
        assertThat(WalkMinutes.forRemaining(2_350)).isEqualTo(24)
        assertThat(WalkMinutes.forRemaining(9_000)).isEqualTo(90)
        assertThat(WalkMinutes.forRemaining(20_000)).isEqualTo(90)
        assertThat(WalkMinutes.MAX_SUGGESTION_MIN).isEqualTo(90)
    }

    @Test
    fun `T690 at or past the goal - no suggestion`() {
        assertThat(WalkMinutes.forRemaining(0)).isNull()
        assertThat(WalkMinutes.forRemaining(-500)).isNull()
    }
}
