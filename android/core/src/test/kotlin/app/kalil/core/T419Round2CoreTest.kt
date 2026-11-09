package app.kalil.core

import app.kalil.core.food.Cup
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.DrinkCups
import app.kalil.core.food.DrinkOverride
import app.kalil.core.food.Nutrients
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.model.FastingMode
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T419 round 2 rules in :core: the fast-safe cup (CR2-04), a late heads-up (CR2-08), plain water 0 kcal (CR2-01). */
class T419Round2CoreTest {
    private val latte = Cup("latte", "Latte", "coffee_milk", 250, 0)
    private val tea = Cup("tea", "Tea", "tea", 250, 1)
    private val juice = Cup("juice", "Juice", "juice", 250, 2)

    @Test
    fun `CR2-04 while fasting the first cup that keeps the fast - kcal at most the threshold`() {
        val catalog = DrinkCatalog()
        assertThat(DrinkCups.keepsFast(listOf(latte, tea), catalog, fastBreakKcal = 20)).isEqualTo(tea)
        assertThat(DrinkCups.keepsFast(listOf(latte, juice), catalog, fastBreakKcal = 20)).isNull() // → water
        // A threshold of 100 kcal keeps a 250 ml latte (exactly 100 kcal: "up to", G15).
        assertThat(DrinkCups.keepsFast(listOf(latte, tea), catalog, fastBreakKcal = 100)).isEqualTo(latte)
        assertThat(DrinkCups.keepsFast(listOf(latte, tea), catalog, fastBreakKcal = 99)).isEqualTo(tea)
        // Strict (0): only a cup with no calories at all.
        assertThat(DrinkCups.keepsFast(listOf(latte, juice, tea), catalog, fastBreakKcal = 0)).isEqualTo(tea)
    }

    @Test
    fun `CR2-08 a snoozed heads-up is true only while the window is still open`() {
        val window = FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60 + 30)
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 13 * 60)).isTrue()
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 13 * 60 + 30)).isFalse() // closed
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(window, 14 * 60)).isFalse()
        val cutoff = FastingPlan(FastingMode.CUTOFF, cutoffMin = 20 * 60)
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(cutoff, 19 * 60 + 50)).isTrue()
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(cutoff, 20 * 60 + 10)).isFalse() // kitchen closed
        assertThat(FastingStateMachine.snoozedHeadsUpStillTrue(FastingPlan(FastingMode.OFF), 12 * 60)).isFalse()
    }

    @Test
    fun `CR2-01 plain water is always 0 kcal, whatever the override - other drinks keep his values`() {
        val ten = DrinkOverride(per100Ml = Nutrients(10.0, 0.0, 2.5, 0.0), defaultMl = 300)
        val catalog = DrinkCatalog(mapOf(DrinkCatalog.WATER to ten, "sparkling" to ten))
        assertThat(catalog[DrinkCatalog.WATER].isCaloric).isFalse()
        assertThat(catalog[DrinkCatalog.WATER].defaultMl).isEqualTo(300) // his cup size still counts
        assertThat(catalog["sparkling"].isCaloric).isTrue()
    }
}
