package app.kalil.core.habits

import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek

/** T075: fasting state machine (CUTOFF / INTERMITTENT, presets, break-early), floor safety (FR-035), insight stats. */
class FastingAndInsightsTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private val sixteenEight = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = at(12), windowEndMin = at(20))

    @Test
    fun `presets set the eating window from its start`() {
        assertThat(FastingPlan.preset("16:8", startMin = at(12))).isEqualTo(sixteenEight)
        assertThat(FastingPlan.preset("14:10", startMin = at(10))!!.windowEndMin).isEqualTo(at(20))
        assertThat(FastingPlan.preset("18:6", startMin = at(13))!!.windowEndMin).isEqualTo(at(19))
        assertThat(FastingPlan.preset("nope", startMin = at(12))).isNull()
    }

    @Test
    fun `intermittent - eating inside the window, fasting outside, with countdowns`() {
        assertThat(FastingStateMachine.state(sixteenEight, at(13))).isEqualTo(FastState.Eating(closesInMin = 7 * 60))
        assertThat(
            FastingStateMachine.state(sixteenEight, at(21)),
        ).isEqualTo(FastState.Fasting(opensInMin = 15 * 60, fastedMin = 60))
        assertThat(FastingStateMachine.state(sixteenEight, at(9))).isEqualTo(
            FastState.Fasting(
                opensInMin = 3 * 60,
                fastedMin =
                    13 * 60,
            ),
        )
        assertThat(FastingStateMachine.insideFast(sixteenEight, at(21))).isTrue()
        assertThat(FastingStateMachine.insideFast(sixteenEight, at(12))).isFalse()
    }

    @Test
    fun `an eating window across midnight works`() {
        val late = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = at(18), windowEndMin = at(2))
        assertThat(FastingStateMachine.state(late, at(23))).isEqualTo(FastState.Eating(closesInMin = 3 * 60))
        assertThat(FastingStateMachine.insideFast(late, at(10))).isTrue()
    }

    @Test
    fun `cut-off - open until the cut-off, closed after, reminder 30 min before`() {
        val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = at(21))
        assertThat(FastingStateMachine.state(cutoff, at(20, 30))).isEqualTo(FastState.Open(closesInMin = 30))
        assertThat(FastingStateMachine.state(cutoff, at(21, 30))).isEqualTo(
            FastState.KitchenClosed(
                opensInMin =
                    6 * 60 + 30,
            ),
        )
        assertThat(FastingStateMachine.insideFast(cutoff, at(22))).isTrue()
        assertThat(FastingStateMachine.insideFast(cutoff, at(5))).isFalse() // the next day starts at 04:00
        assertThat(
            FastingStateMachine.reminders(cutoff),
        ).containsExactly(Reminder(at(20, 30), ReminderKind.CUTOFF_SOON))
        assertThat(FastingStateMachine.reminders(sixteenEight))
            .containsExactly(
                Reminder(at(12), ReminderKind.WINDOW_OPENS),
                Reminder(at(19, 30), ReminderKind.WINDOW_CLOSES_SOON),
            )
        assertThat(FastingStateMachine.state(FastingPlan(FastingMode.OFF), at(12))).isEqualTo(FastState.Off)
    }

    @Test
    fun `a fast is planned from window end to the next window start, broken early is recorded neutrally`() {
        val fast = FastingStateMachine.plannedFast(sixteenEight)
        assertThat(fast.plannedHours).isWithin(1e-9).of(16.0)
        assertThat(
            FastingStateMachine.outcome(plannedMin = 16 * 60, actualMin = 16 * 60 + 5),
        ).isEqualTo(FastOutcome.COMPLETED)
        assertThat(
            FastingStateMachine.outcome(plannedMin = 16 * 60, actualMin = 14 * 60),
        ).isEqualTo(FastOutcome.BROKEN_EARLY)
    }

    @Test
    fun `F09_B1 FR-035 - never restrict below the floor - the fast lifts for today once eating time is over`() {
        // 21:00, window closed, only 900 kcal eaten vs a 1500 floor → the fast is off for today.
        assertThat(FloorSafety.liftToday(eatenKcal = 900, floorKcal = 1500, eatingTimeOver = true)).isTrue()
        assertThat(FloorSafety.liftToday(eatenKcal = 1600, floorKcal = 1500, eatingTimeOver = true)).isFalse()
        assertThat(FloorSafety.liftToday(eatenKcal = 900, floorKcal = 1500, eatingTimeOver = false)).isFalse()
        // A window shorter than 4 h makes the floor hard to reach → warn when it's chosen.
        assertThat(
            FloorSafety.windowTooShort(
                FastingPlan(FastingMode.INTERMITTENT, windowStartMin = at(18), windowEndMin = at(21)),
            ),
        ).isTrue()
        assertThat(FloorSafety.windowTooShort(sixteenEight)).isFalse()
    }

    @Test
    fun `insights - only from 7 days, share after 21 00, top reason, weekday vs weekend`() {
        val week = (0 until 7).map { d ->
            OffScheduleEvent(
                dayIndex = d,
                dayOfWeek = DayOfWeek.of(d % 7 + 1),
                minuteOfDay = if (d <
                    5
                ) {
                    at(22)
                } else {
                    at(16)
                },
                reason = if (d % 2 == 0) CheckInReason.BORED else CheckInReason.HUNGRY,
            )
        } +
            OffScheduleEvent(
                dayIndex = 2,
                dayOfWeek = DayOfWeek.WEDNESDAY,
                minuteOfDay = at(22, 30),
                reason = CheckInReason.BORED,
            )
        val days = (0 until 7).map { DayOfWeek.of(it % 7 + 1) }
        assertThat(InsightStats.compute(week.filter { it.dayIndex < 6 }, days.take(6))).isNull()
        val s = InsightStats.compute(week, days)!!
        assertThat(s.events).isEqualTo(8)
        assertThat(s.afterNinePmPercent).isEqualTo(75) // 6 of 8 at/after 21:00
        assertThat(s.topReason).isEqualTo(CheckInReason.BORED)
        assertThat(s.topReasonPercent).isEqualTo(63) // 5 of 8, rounded
        assertThat(s.weekdayPerDay).isWithin(1e-9).of(6.0 / 5) // Sun–Thu events / 5 weekdays logged
        assertThat(s.weekendPerDay).isWithin(1e-9).of(1.0) // Fri + Sat (Israel), one each
        assertThat(s.busiestHour).isEqualTo(22)
    }

    @Test
    fun `per-day rates divide by logged days, and the small hours count as late`() {
        // 20 logged days (Sun..Thu ×4), one 01:00 snack on 5 of them.
        val days = List(4) {
            listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
        }.flatten()
        val events = (0 until 5).map { OffScheduleEvent(it, DayOfWeek.MONDAY, at(1), null) }
        val s = InsightStats.compute(events, days)!!
        assertThat(s.weekdayPerDay).isWithin(1e-9).of(0.25)
        assertThat(s.weekendPerDay).isEqualTo(0.0)
        assertThat(s.afterNinePmPercent).isEqualTo(100)
    }

    @Test
    fun `eating time is over only after today's window closed or after the cut-off`() {
        val plan = FastingPlan.preset("16:8", at(12))!! // eat 12:00–20:00
        assertThat(FloorSafety.eatingTimeOver(plan, at(8))).isFalse() // morning part of the fast
        assertThat(FloorSafety.eatingTimeOver(plan, at(13))).isFalse()
        assertThat(FloorSafety.eatingTimeOver(plan, at(22))).isTrue()
        assertThat(FloorSafety.eatingTimeOver(plan, at(2))).isTrue() // still the same logical day
        val late = FastingPlan.preset("16:8", at(18))!! // 18:00–02:00, crosses midnight
        assertThat(FloorSafety.eatingTimeOver(late, at(3))).isTrue()
        assertThat(FloorSafety.eatingTimeOver(late, at(5))).isFalse()
        val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = at(20))
        assertThat(FloorSafety.eatingTimeOver(cutoff, at(21))).isTrue()
        assertThat(FloorSafety.eatingTimeOver(cutoff, at(19))).isFalse()
    }

    @Test
    fun `a cut-off at the 04 00 day start means no cut-off`() {
        val plan = FastingPlan(FastingMode.CUTOFF, cutoffMin = FastingPlan.DEFAULT_DAY_START)
        assertThat(FastingStateMachine.state(plan, at(10))).isEqualTo(FastState.Off)
    }

    @Test
    fun `F09_E1 cut-off at midnight - open all evening, closed until the 04 00 day start`() {
        val midnight = FastingPlan(FastingMode.CUTOFF, cutoffMin = 0)
        assertThat(FastingStateMachine.state(midnight, at(23))).isEqualTo(FastState.Open(closesInMin = 60))
        assertThat(FastingStateMachine.state(midnight, at(1))).isEqualTo(FastState.KitchenClosed(opensInMin = 3 * 60))
        assertThat(FastingStateMachine.insideFast(midnight, at(4))).isFalse()
    }
}
