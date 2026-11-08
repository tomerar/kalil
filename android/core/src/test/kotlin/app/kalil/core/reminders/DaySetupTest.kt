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
    fun `a late dinner for a night owl (sleep 01-00) is fine, a backwards-looking but valid day too`() {
        val late = listOf(MealWindow(MealSlot.DINNER, at(22), at(23, 30)))
        assertThat(DaySetup.problems(at(9), at(1), late)).isEmpty()
        assertThat(DaySetup.problems(at(7), at(23), listOf(MealWindow(MealSlot.LUNCH, at(12, 30), at(14))))).isEmpty()
    }

    // ---- v2 (003 T302, FR-E02): per-meal problems, each with a suggested fix ----

    private val defaults = listOf(
        MealWindow(MealSlot.BREAKFAST, at(8), at(9, 30)),
        MealWindow(MealSlot.LUNCH, at(12, 30), at(14)),
        MealWindow(MealSlot.SNACK, at(16, 30), at(17, 30)),
        MealWindow(MealSlot.DINNER, at(19), at(20, 30)),
    )

    @Test
    fun `F22_B1 the 08-30 case - breakfast before wake-up, named, with the 09-00 to 10-30 fix (not WINDOW_ORDER)`() {
        val problems = DaySetup.problems(at(8, 30), at(23), defaults)
        assertThat(problems).containsExactly(
            DaySetup.DayProblem(
                DaySetup.Kind.MEAL_BEFORE_WAKE,
                MealSlot.BREAKFAST,
                fix = MealWindow(MealSlot.BREAKFAST, at(9), at(10, 30)),
            ),
        )
    }

    @Test
    fun `a meal running into quiet hours - MEAL_AFTER_QUIET with an earlier window`() {
        val late = defaults.map {
            if (it.slot ==
                MealSlot.DINNER
            ) {
                it.copy(startMin = at(21), endMin = at(22, 45))
            } else {
                it
            }
        }
        val p = DaySetup.problems(at(7), at(23), late).single()
        assertThat(p.kind).isEqualTo(DaySetup.Kind.MEAL_AFTER_QUIET)
        assertThat(p.slot).isEqualTo(MealSlot.DINNER)
        assertThat(p.fix!!.endMin).isAtMost(at(22))
    }

    @Test
    fun `WINDOW_ORDER only for a true inversion inside the day`() {
        val backwards = defaults.map {
            if (it.slot ==
                MealSlot.LUNCH
            ) {
                it.copy(startMin = at(14), endMin = at(12))
            } else {
                it
            }
        }
        val p = DaySetup.problems(at(7), at(23), backwards).single()
        assertThat(p.kind).isEqualTo(DaySetup.Kind.WINDOW_ORDER)
        assertThat(p.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(p.fix).isNotNull()
    }

    @Test
    fun `F22_E1 SHORT_DAY guesses the AM-PM slip - sleep 11-00 probably meant 23-00`() {
        val p = DaySetup.problems(at(8, 30), at(11), emptyList()).single()
        assertThat(p.kind).isEqualTo(DaySetup.Kind.SHORT_DAY)
        assertThat(p.slot).isNull()
        assertThat(p.suggestedSleepMin).isEqualTo(at(23))
        // No plausible slip (sleep 15:00 → 03:00 is also odd but awake ≥ 8 h) — still a guess; 07:00 → 07:00: none.
        assertThat(DaySetup.problems(at(7), at(7), emptyList()).single().suggestedSleepMin).isNull()
    }

    @Test
    fun `applyFixes - every problem fixed, nothing else touched, and the result is clean`() {
        val fixed = DaySetup.applyFixes(at(8, 30), at(23), defaults)
        assertThat(
            fixed.first {
                it.slot == MealSlot.BREAKFAST
            },
        ).isEqualTo(MealWindow(MealSlot.BREAKFAST, at(9), at(10, 30)))
        assertThat(fixed.filter { it.slot != MealSlot.BREAKFAST }).isEqualTo(defaults.drop(1))
        assertThat(DaySetup.problems(at(8, 30), at(23), fixed)).isEmpty()
    }

    @Test
    fun `003 re-audit E-01 - a weigh-in or water start inside the new quiet hours moves to 30 min after waking`() {
        // Wake 08:30, sleep 23:30 → quiet 23:00–08:30.
        val wake = 8 * 60 + 30
        val sleep = 23 * 60 + 30
        assertThat(DaySetup.fitReminder(ReminderSchedule.Daily(7 * 60 + 30), wake, sleep))
            .isEqualTo(ReminderSchedule.Daily(9 * 60))
        assertThat(DaySetup.fitReminder(ReminderSchedule.Daily(10 * 60), wake, sleep))
            .isEqualTo(ReminderSchedule.Daily(10 * 60)) // already fine: untouched
        assertThat(DaySetup.fitReminder(ReminderSchedule.Interval(90, 8 * 60, 21 * 60), wake, sleep))
            .isEqualTo(ReminderSchedule.Interval(90, 9 * 60, 21 * 60))
        // A late sleeper: water until 21:00 but quiet from 20:30 → the end moves in.
        assertThat(DaySetup.fitReminder(ReminderSchedule.Interval(90, 8 * 60, 21 * 60), 6 * 60, 21 * 60))
            .isEqualTo(ReminderSchedule.Interval(90, 8 * 60, 20 * 60 + 30))
        // Across midnight: wake 14:00, sleep 06:00 → quiet 05:30–14:00; a 07:30 weigh-in → 14:30.
        assertThat(DaySetup.fitReminder(ReminderSchedule.Daily(7 * 60 + 30), 14 * 60, 6 * 60))
            .isEqualTo(ReminderSchedule.Daily(14 * 60 + 30))
        assertThat(DaySetup.fitReminder(null, wake, sleep)).isNull()
    }
}
