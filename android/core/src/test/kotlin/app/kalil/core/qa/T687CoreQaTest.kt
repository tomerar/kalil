package app.kalil.core.qa

import app.kalil.core.brand.BubbleMood
import app.kalil.core.brand.BubbleMoods
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import app.kalil.core.today.DayPart
import app.kalil.core.today.Greeting
import app.kalil.core.today.SlotState
import app.kalil.core.today.TodayRules
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 014 T687 (QA F78, F79 at the lowest level): the header bands at their edges (default and non-default day start and
 * close-day time) and Food's meal states by the clock, across the day-start boundary and a DST change day.
 */
class T687CoreQaTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun mood(min: Int, dayStart: Int = 4, close: Int? = null) = BubbleMoods.of(min, dayStart, close, null)

    @Test
    fun `F78_E4 the bands with the default day start (4) - 10-59 MORNING, 11-00 FOOD, 21-00 SLEEPY, 03-59, 04-00`() {
        assertThat(mood(at(10, 59))).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(11))).isEqualTo(BubbleMood.COMPANION) // Today's companion = FOOD (FR-V13)
        assertThat(mood(at(21))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(3, 59))).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(4))).isEqualTo(BubbleMood.MORNING)
    }

    @Test
    fun `F78_E5 day start 6 and a close-day time of 22-30 - 05-59 SLEEPY, 06-00 MORNING, 22-29 FOOD, 22-30 SLEEPY`() {
        val close = at(22, 30)
        assertThat(mood(at(5, 59), 6, close)).isEqualTo(BubbleMood.SLEEPY)
        assertThat(mood(at(6), 6, close)).isEqualTo(BubbleMood.MORNING)
        assertThat(mood(at(22, 29), 6, close)).isEqualTo(BubbleMood.COMPANION)
        assertThat(mood(at(22, 30), 6, close)).isEqualTo(BubbleMood.SLEEPY)
        // The greeting is Greeting.forHour, unchanged by the bands (5 / 12 / 17 / 22).
        assertThat(listOf(4, 5, 11, 12, 16, 17, 21, 22).map { Greeting.forHour(it) }).containsExactly(
            DayPart.NIGHT,
            DayPart.MORNING,
            DayPart.MORNING,
            DayPart.AFTERNOON,
            DayPart.AFTERNOON,
            DayPart.EVENING,
            DayPart.EVENING,
            DayPart.NIGHT,
        ).inOrder()
    }

    private fun states(nowMin: Int, logged: Set<MealSlot>) =
        DefaultSchedule.mealWindows.associate { it.slot to TodayRules.slotState(it, nowMin, it.slot in logged) }

    @Test
    fun `F79_G1 slot states by the clock - 08-00 logged, 12-41 now, 16-30 later`() {
        val s = states(at(12, 41), setOf(MealSlot.BREAKFAST))
        assertThat(s[MealSlot.BREAKFAST]).isEqualTo(SlotState.LOGGED) // 08:00, logged
        assertThat(s[MealSlot.LUNCH]).isEqualTo(SlotState.NOW) // 12:41
        assertThat(s[MealSlot.SNACK]).isEqualTo(SlotState.UPCOMING) // 16:30, later today
        assertThat(s[MealSlot.DINNER]).isEqualTo(SlotState.UPCOMING)
    }

    @Test
    fun `F79_B2 a meal with 0 items at its time is the now meal - from its first minute to its last`() {
        val lunch = DefaultSchedule.mealWindows.single { it.slot == MealSlot.LUNCH }
        assertThat(TodayRules.slotState(lunch, lunch.startMin, hasEntries = false)).isEqualTo(SlotState.NOW)
        assertThat(TodayRules.slotState(lunch, lunch.endMin, hasEntries = false)).isEqualTo(SlotState.NOW)
        assertThat(TodayRules.slotState(lunch, lunch.endMin + 1, hasEntries = false)).isEqualTo(SlotState.MISSED)
    }

    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun logicalDay(h: Int, m: Int, dayStart: Int): LocalDate {
        val t = ZonedDateTime.of(2026, 12, 8, h, m, 0, 0, bangkok).toInstant().toEpochMilli()
        return LogicalDay.of(t, bangkok, dayStart)
    }

    @Test
    fun `F79_E1 one minute before and after the day start - the now meal is on the right day (start 4 and 6)`() {
        val today = LocalDate.of(2026, 12, 8)
        assertThat(logicalDay(3, 59, 4)).isEqualTo(today.minusDays(1))
        assertThat(logicalDay(4, 0, 4)).isEqualTo(today)
        assertThat(logicalDay(5, 59, 6)).isEqualTo(today.minusDays(1))
        assertThat(logicalDay(6, 0, 6)).isEqualTo(today)
        // At 03:59 the meal that is "now" belongs to yesterday: no window of the new day is open yet.
        assertThat(states(at(3, 59), emptySet()).values.none { it == SlotState.NOW }).isTrue()
    }

    @Test
    fun `F79_E3 a DST change day keeps the slot times - 12-41 local is lunch now on both change days`() {
        val london = ZoneId.of("Europe/London")
        listOf(LocalDate.of(2026, 3, 29), LocalDate.of(2026, 10, 25)).forEach { day ->
            val t = ZonedDateTime.of(day.atTime(12, 41), london)
            val nowMin = t.hour * 60 + t.minute
            assertThat(nowMin).isEqualTo(at(12, 41))
            assertThat(states(nowMin, setOf(MealSlot.BREAKFAST))[MealSlot.LUNCH]).isEqualTo(SlotState.NOW)
            assertThat(LogicalDay.of(t.toInstant().toEpochMilli(), london)).isEqualTo(day)
        }
    }
}
