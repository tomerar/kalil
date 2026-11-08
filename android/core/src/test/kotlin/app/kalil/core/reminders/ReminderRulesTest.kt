package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T060: reminder rules (US3, FR-020…FR-022). Times are minutes of the day. */
class ReminderRulesTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private val quiet = QuietHours(at(22, 30), at(7))
    private val water = ReminderSchedule.Interval(everyMin = 90, startMin = at(8), endMin = at(21))
    private val lunch = MealWindow(MealSlot.LUNCH, at(12, 30), at(14))
    private val dinner = MealWindow(MealSlot.DINNER, at(19), at(20, 30))

    private fun facts(waterMl: Int = 0, logged: Set<MealSlot> = emptySet(), weighed: Boolean = false) =
        DayFacts(waterMl = waterMl, waterGoalMl = 2500, loggedSlots = logged, weighedToday = weighed)

    @Test
    fun `water every 90 min from 08 00 to 21 00`() {
        assertThat(ReminderRules.next(water, at(7), quiet)).isEqualTo(Fire(at(8)))
        assertThat(ReminderRules.next(water, at(8), quiet)).isEqualTo(Fire(at(9, 30)))
        assertThat(ReminderRules.next(water, at(18, 30), quiet)).isEqualTo(Fire(at(20))) // last: 21:30 > 21:00
        assertThat(ReminderRules.next(water, at(20), quiet)).isEqualTo(Fire(at(8) + DAY)) // tomorrow
    }

    @Test
    fun `skip water if the goal is met`() {
        assertThat(ReminderRules.shouldShow(ReminderType.WATER, null, facts(waterMl = 1200))).isTrue()
        assertThat(ReminderRules.shouldShow(ReminderType.WATER, null, facts(waterMl = 2500))).isFalse()
    }

    @Test
    fun `meal reminder 45 min after the window, only if nothing was logged for that meal`() {
        val meals = ReminderSchedule.Meals(listOf(lunch, dinner))
        assertThat(ReminderRules.next(meals, at(13), quiet)).isEqualTo(Fire(at(14, 45), MealSlot.LUNCH))
        assertThat(ReminderRules.next(meals, at(14, 45), quiet)).isEqualTo(Fire(at(21, 15), MealSlot.DINNER))
        assertThat(ReminderRules.shouldShow(ReminderType.MEAL, MealSlot.LUNCH, facts())).isTrue()
        assertThat(
            ReminderRules.shouldShow(ReminderType.MEAL, MealSlot.LUNCH, facts(logged = setOf(MealSlot.LUNCH))),
        ).isFalse()
    }

    @Test
    fun `weigh-in only if none today`() {
        val daily = ReminderSchedule.Daily(at(7, 30))
        assertThat(ReminderRules.next(daily, at(6), quiet)).isEqualTo(Fire(at(7, 30)))
        assertThat(ReminderRules.next(daily, at(8), quiet)).isEqualTo(Fire(at(7, 30) + DAY))
        assertThat(ReminderRules.shouldShow(ReminderType.WEIGH_IN, null, facts())).isTrue()
        assertThat(ReminderRules.shouldShow(ReminderType.WEIGH_IN, null, facts(weighed = true))).isFalse()
    }

    @Test
    fun `quiet hours - no reminder inside 22 30 to 07 00, the next one outside is used`() {
        assertThat(quiet.contains(at(23))).isTrue()
        assertThat(quiet.contains(at(6, 59))).isTrue()
        assertThat(quiet.contains(at(7))).isFalse()
        val late = ReminderSchedule.Interval(everyMin = 60, startMin = at(21), endMin = at(23, 30))
        assertThat(ReminderRules.next(late, at(22), quiet)).isEqualTo(Fire(at(21) + DAY)) // 23:00 is quiet
        val earlyWeigh = ReminderSchedule.Daily(at(6, 30))
        assertThat(ReminderRules.next(earlyWeigh, at(5), quiet)).isNull() // always inside quiet hours
    }

    @Test
    fun `snooze - the reminder comes back once after the snooze, still respecting quiet hours`() {
        assertThat(ReminderRules.snoozeUntil(at(13), 30, quiet)).isEqualTo(at(13, 30))
        assertThat(ReminderRules.snoozeUntil(at(22, 15), 30, quiet)).isEqualTo(at(7) + DAY)
    }

    @Test
    fun `an interval that crosses midnight keeps working`() {
        val late = ReminderSchedule.Interval(everyMin = 60, startMin = at(20), endMin = at(0, 30))
        val noQuiet = QuietHours(at(3), at(3))
        assertThat(ReminderRules.next(late, at(22, 30), noQuiet)).isEqualTo(Fire(at(23)))
        assertThat(ReminderRules.next(late, at(23, 30), noQuiet)).isEqualTo(Fire(at(0) + DAY))
        assertThat(ReminderRules.next(late, at(0, 10), noQuiet)).isEqualTo(Fire(at(20)))
        assertThat(ReminderRules.inQuiet(ReminderSchedule.Daily(at(6, 30)), quiet)).isTrue()
        assertThat(ReminderRules.inQuiet(ReminderSchedule.Daily(at(7, 30)), quiet)).isFalse()
    }

    @Test
    fun `reliability - a reminder due over 15 min ago that never fired was killed by the OS`() {
        val due = 1_000_000L
        val min = 60_000L
        assertThat(ReminderRules.missed(scheduledAt = due, firedAt = null, now = due + 20 * min)).isTrue()
        assertThat(ReminderRules.missed(scheduledAt = due, firedAt = null, now = due + 10 * min)).isFalse()
        assertThat(ReminderRules.missed(scheduledAt = due, firedAt = due + 2_000, now = due + 60 * min)).isFalse()
        assertThat(ReminderRules.missed(scheduledAt = due, firedAt = due - 90 * min, now = due + 20 * min)).isTrue()
        assertThat(ReminderRules.missed(scheduledAt = null, firedAt = null, now = due)).isFalse()
    }

    private companion object {
        const val DAY = 24 * 60
    }
}
