package app.kalil.core.reminders

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T301 (003 FR-E01, U-O-03): meal times worked out from wake-up and bedtime — the owner never computes them. */
class MealPlanSuggesterTest {
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    private fun plan(wake: Int, sleep: Int) = MealPlanSuggester.suggest(wake, sleep).associateBy { it.slot }

    @Test
    fun `F22_G1 the owner's 08-30 case - breakfast 09-00 to 10-30, lunch 12-30, dinner ends by 20-30`() {
        val p = plan(at(8, 30), at(23))
        assertThat(p.getValue(MealSlot.BREAKFAST)).isEqualTo(MealWindow(MealSlot.BREAKFAST, at(9), at(10, 30)))
        assertThat(p.getValue(MealSlot.LUNCH)).isEqualTo(MealWindow(MealSlot.LUNCH, at(12, 30), at(14)))
        assertThat(p.getValue(MealSlot.DINNER).endMin).isAtMost(at(20, 30))
    }

    @Test
    fun `lunch starts at least 3 hours after breakfast, dinner ends at least 30 min before quiet hours`() {
        listOf(at(5) to at(21), at(7) to at(23), at(10) to at(1), at(11) to at(2)).forEach { (wake, sleep) ->
            val p = plan(wake, sleep)

            fun since(m: Int) = Math.floorMod(m - wake, 24 * 60)
            val breakfast = p.getValue(MealSlot.BREAKFAST)
            val lunch = p.getValue(MealSlot.LUNCH)
            val dinner = p.getValue(MealSlot.DINNER)
            assertThat(since(breakfast.startMin)).isIn(30..44) // wake + 30 min, on the next quarter hour
            assertThat(since(lunch.startMin) - since(breakfast.startMin)).isAtLeast(180)
            val quietStart = since(DaySetup.quietHours(wake, sleep).startMin)
            assertThat(since(dinner.endMin)).isAtMost(quietStart - 30)
            // Every suggestion passes the day check — nothing to fix.
            assertThat(DaySetup.problems(wake, sleep, p.values.toList())).isEmpty()
        }
    }

    @Test
    fun `the snack sits between lunch and dinner, in time order`() {
        val p = plan(at(7), at(23))
        val snack = p.getValue(MealSlot.SNACK)
        assertThat(snack.startMin).isAtLeast(p.getValue(MealSlot.LUNCH).endMin)
        assertThat(snack.endMin).isAtMost(p.getValue(MealSlot.DINNER).startMin)
        assertThat(MealPlanSuggester.suggest(at(7), at(23)).map { it.slot })
            .containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER).inOrder()
    }

    @Test
    fun `night shift - wake 20-00, sleep 12-00 - still a sensible day, no problems`() {
        val p = plan(at(20), at(12))
        assertThat(p.getValue(MealSlot.BREAKFAST).startMin).isEqualTo(at(20, 30))
        assertThat(DaySetup.problems(at(20), at(12), p.values.toList())).isEmpty()
    }

    @Test
    fun `times are on the quarter hour`() {
        MealPlanSuggester.suggest(at(6, 50), at(22, 40)).forEach {
            assertThat(it.startMin % 15).isEqualTo(0)
            assertThat(it.endMin % 15).isEqualTo(0)
        }
    }

    @Test
    fun `every possible day (8 h or more awake, any wake time) - real meals, a snack, and nothing to fix`() {
        for (wake in 0 until 24 * 60 step 15) {
            for (awake in 8 * 60..20 * 60 step 15) {
                val sleep = (wake + awake) % (24 * 60)
                val meals = MealPlanSuggester.suggest(wake, sleep)
                assertThat(meals.map { it.slot }).containsExactly(
                    MealSlot.BREAKFAST,
                    MealSlot.LUNCH,
                    MealSlot.SNACK,
                    MealSlot.DINNER,
                ).inOrder()
                meals.forEach { assertThat(Math.floorMod(it.endMin - it.startMin, 24 * 60)).isAtLeast(30) }
                assertThat(DaySetup.problems(wake, sleep, meals)).isEmpty()
            }
        }
    }
}
