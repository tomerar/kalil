package app.kalil.core.target

import app.kalil.core.trend.Pace
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * 015 T705 (FR-D22, A-2, A-29; SC-D2): the projected date — None → Reached → NotEnough → NotDown → the weeks at the
 * capped pace → Far → OnDate, counted from the last weigh-in and snapped to the Sunday on or after it.
 */
class GoalDateTest {
    private val today = LocalDate.of(2026, 12, 9) // Wednesday

    private fun known(kgPerWeek: Double, trendNow: Double = 90.0, lastWeighIn: LocalDate = today) =
        Pace.Known(kgPerWeek, kgPerWeek / trendNow * 100, trendNow, lastWeighIn)

    private fun of(
        pace: Pace,
        goal: Double? = 80.0,
        trendNow: Double? = (pace as? Pace.Known)?.trendNow ?: 90.0,
        mode: Mode = Mode.LOSS,
        on: LocalDate = today,
    ) = GoalDate.of(pace, trendNow, goal, mode, on)

    @Test
    fun `F87 G1 losing 0_5 kg a week, 10 kg to go - 20 weeks, the Sunday on or after`() {
        // today + 140 days = Wednesday 28 April 2027 → Sunday 2 May.
        assertThat(of(known(-0.5))).isEqualTo(GoalDate.OnDate(LocalDate.of(2027, 5, 2), 20.0, false, 10.0, 0.5))
    }

    @Test
    fun `F87 E1 a pace 2 percent slower in the same week - the same date`() {
        val slower = of(known(-0.49)) as GoalDate.OnDate // 143 days → Friday 30 April
        assertThat(slower.day).isEqualTo(LocalDate.of(2027, 5, 2))
    }

    @Test
    fun `F87 E1 minus 0_50 and minus 0_49 land Monday and Tuesday of one week - the same Sunday`() {
        // From Wednesday 9.12: 47 days (−0.50) → Monday 25.1; 47.96 → 48 days (−0.49) → Tuesday 26.1.
        val goal = 90.0 - 47.0 / 14
        val a = of(known(-0.50), goal = goal) as GoalDate.OnDate
        val b = of(known(-0.49), goal = goal) as GoalDate.OnDate
        assertThat(today.plusDays(47).dayOfWeek).isEqualTo(java.time.DayOfWeek.MONDAY)
        assertThat(Math.round(a.weeks * 7)).isEqualTo(47)
        assertThat(Math.round(b.weeks * 7)).isEqualTo(48)
        assertThat(a.day).isEqualTo(b.day)
        assertThat(a.day).isEqualTo(LocalDate.of(2027, 1, 31))
    }

    @Test
    fun `F87 E1 a pair that straddles a Sunday - exactly 7 days apart`() {
        // 46 days (−0.50) → Sunday 24.1 stays; 46.94 → 47 days (−0.49) → Monday 25.1 → Sunday 31.1.
        val goal = 90.0 - 46.0 / 14
        val a = of(known(-0.50), goal = goal) as GoalDate.OnDate
        val b = of(known(-0.49), goal = goal) as GoalDate.OnDate
        assertThat(a.day).isEqualTo(LocalDate.of(2027, 1, 24))
        assertThat(java.time.temporal.ChronoUnit.DAYS.between(a.day, b.day)).isEqualTo(7)
    }

    @Test
    fun `F87 M1 faster than 1 percent a week - the date uses 1 percent and says it was capped`() {
        val date = of(known(-1.5, trendNow = 100.0), goal = 90.0) as GoalDate.OnDate
        assertThat(date.weeks).isWithin(1e-9).of(10.0) // 10 kg at 1 kg (1 % of 100) a week
        assertThat(date.capped).isTrue()
        assertThat(date.day).isEqualTo(GoalDate.snap(today.plusDays(70)))
    }

    @Test
    fun `F87 E2 more than 104 weeks - Far, exactly 104 still a date`() {
        assertThat(of(known(-0.5, trendNow = 100.0), goal = 47.5)).isEqualTo(GoalDate.Far) // 105 weeks
        assertThat(of(known(-0.5, trendNow = 100.0), goal = 48.0)).isInstanceOf(GoalDate.OnDate::class.java)
    }

    @Test
    fun `F87 B2 flat or gaining - NotDown, 0_1 kg a week down is a date`() {
        assertThat(of(known(-0.05))).isEqualTo(GoalDate.NotDown)
        assertThat(of(known(0.3))).isEqualTo(GoalDate.NotDown)
        assertThat(of(known(-0.1))).isInstanceOf(GoalDate.OnDate::class.java)
    }

    @Test
    fun `F87 B1 thin data - NotEnough carries what is missing`() {
        assertThat(of(Pace.NotEnough(2, 5))).isEqualTo(GoalDate.NotEnough(2, 5))
    }

    @Test
    fun `F87 E3 reached - equal and below, before any pace question`() {
        assertThat(of(known(-0.5, trendNow = 80.0))).isEqualTo(GoalDate.Reached)
        assertThat(of(known(0.2, trendNow = 79.0))).isEqualTo(GoalDate.Reached)
        assertThat(of(Pace.NotEnough(3, 0), trendNow = 79.5)).isEqualTo(GoalDate.Reached)
    }

    @Test
    fun `F87 E3 maintenance, no goal, no trend - None`() {
        assertThat(of(known(-0.5), mode = Mode.MAINTENANCE)).isEqualTo(GoalDate.None)
        assertThat(of(known(-0.5), goal = null)).isEqualTo(GoalDate.None)
        assertThat(of(Pace.NotEnough(6, 14), trendNow = null)).isEqualTo(GoalDate.None)
    }

    @Test
    fun `F87 E5 A-29 counted from the last weigh-in - the same data read 6 days later gives the same date`() {
        val pace = known(-0.5, lastWeighIn = today.minusDays(3))
        assertThat(of(pace, on = today.plusDays(6))).isEqualTo(of(pace))
        assertThat((of(pace) as GoalDate.OnDate).day).isEqualTo(GoalDate.snap(today.minusDays(3).plusDays(140)))
    }

    @Test
    fun `A-29 a day already past - the Sunday on or after today`() {
        val pace = known(-0.5, trendNow = 80.1, lastWeighIn = today.minusDays(10)) // 0.2 weeks → 9 days ago
        assertThat((of(pace) as GoalDate.OnDate).day).isEqualTo(LocalDate.of(2026, 12, 13))
    }

    @Test
    fun `the snap - a Sunday stays, a Saturday moves a day, across the year end`() {
        assertThat(GoalDate.snap(LocalDate.of(2026, 12, 13))).isEqualTo(LocalDate.of(2026, 12, 13))
        assertThat(GoalDate.snap(LocalDate.of(2026, 12, 12))).isEqualTo(LocalDate.of(2026, 12, 13))
        assertThat(GoalDate.snap(LocalDate.of(2026, 12, 30))).isEqualTo(LocalDate.of(2027, 1, 3))
    }

    @Test
    fun `D15-01 A-52 minus 0_095 is not moving and NotDown, minus 0_1 moves and gets a date`() {
        assertThat(GoalDate.moving(-0.095)).isFalse()
        assertThat(GoalDate.moving(0.095)).isFalse()
        assertThat(GoalDate.moving(-0.1)).isTrue()
        assertThat(GoalDate.moving(0.3)).isTrue()
        assertThat(of(known(-0.095))).isEqualTo(GoalDate.NotDown)
        assertThat(of(known(-0.1))).isInstanceOf(GoalDate.OnDate::class.java)
    }

    @Test
    fun `R-2 OnDate carries the kg left and the pace the date used`() {
        val plain = of(known(-0.5)) as GoalDate.OnDate // 90 → 80
        assertThat(plain.kgLeft).isWithin(1e-9).of(10.0)
        assertThat(plain.kgPerWeekUsed).isWithin(1e-9).of(0.5)
        val capped = of(known(-1.5, trendNow = 100.0), goal = 90.0) as GoalDate.OnDate
        assertThat(capped.kgLeft).isWithin(1e-9).of(10.0)
        assertThat(capped.kgPerWeekUsed).isWithin(1e-9).of(1.0) // the 1 % cap, not 1.5
        assertThat(capped.kgLeft / capped.kgPerWeekUsed).isWithin(1e-9).of(capped.weeks)
    }
}
