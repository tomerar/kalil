package app.kalil.core.today

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 011 T611 (FR-H02, ux §2.2): the one-line summaries of home's area cards. */
class AreaSummariesTest {
    @Test
    fun `food lists logged meals with their kcal and a passed meal as a dash, never an upcoming one`() {
        val parts = AreaSummaries.food(
            listOf(
                AreaSummaries.Meal(MealSlot.BREAKFAST, SlotState.LOGGED, 410.4),
                AreaSummaries.Meal(MealSlot.LUNCH, SlotState.MISSED, 0.0),
                AreaSummaries.Meal(MealSlot.SNACK, SlotState.LOGGED, 150.0),
                AreaSummaries.Meal(MealSlot.DINNER, SlotState.UPCOMING, 0.0),
                AreaSummaries.Meal(MealSlot.OTHER, SlotState.NOW, 0.0),
            ),
        )
        assertThat(parts).containsExactly(
            AreaSummaries.FoodPart(MealSlot.BREAKFAST, 410),
            AreaSummaries.FoodPart(MealSlot.LUNCH, null),
            AreaSummaries.FoodPart(MealSlot.SNACK, 150),
        ).inOrder()
    }

    @Test
    fun `water in litres with one decimal, rounded half up`() {
        assertThat(AreaSummaries.litres(1250)).isEqualTo("1.3")
        assertThat(AreaSummaries.litres(2500)).isEqualTo("2.5")
        assertThat(AreaSummaries.litres(0)).isEqualTo("0")
        assertThat(AreaSummaries.litres(2000)).isEqualTo("2")
    }

    @Test
    fun `the weight week change is the last weigh-in minus the first, null with fewer than two`() {
        assertThat(AreaSummaries.weekChange(listOf(85.0, null, 84.8, null, 84.6))).isWithin(1e-9).of(-0.4)
        assertThat(AreaSummaries.weekChange(listOf(null, 84.6, null))).isNull()
        assertThat(AreaSummaries.weekChange(emptyList())).isNull()
    }
}
