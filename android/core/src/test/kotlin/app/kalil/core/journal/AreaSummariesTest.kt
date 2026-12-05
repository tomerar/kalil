package app.kalil.core.journal

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T601 (FR-H02, ux §2.2): the home area card lines. */
class AreaSummariesTest {
    private val order = listOf(MealSlot.BREAKFAST, MealSlot.SNACK, MealSlot.LUNCH, MealSlot.DINNER)

    @Test
    fun `T601 food line - logged meals, a dash for a passed meal, nothing for meals ahead`() {
        val parts = AreaSummaries.food(
            logged = mapOf(MealSlot.BREAKFAST to 410, MealSlot.SNACK to 150),
            order = order,
            passed = setOf(MealSlot.BREAKFAST, MealSlot.SNACK, MealSlot.LUNCH),
        )
        assertThat(parts).containsExactly(
            AreaSummaries.MealPart(MealSlot.BREAKFAST, 410),
            AreaSummaries.MealPart(MealSlot.SNACK, 150),
            AreaSummaries.MealPart(MealSlot.LUNCH, null),
        ).inOrder()
        assertThat(AreaSummaries.food(emptyMap(), order, emptySet())).isEmpty()
    }

    @Test
    fun `T601 water liters and the weekly weight change`() {
        assertThat(AreaSummaries.liters(1250)).isEqualTo("1.3")
        assertThat(AreaSummaries.liters(0)).isEqualTo("0.0")
        assertThat(AreaSummaries.weekChange(84.6, 85.0)).isEqualTo(-0.4)
        assertThat(AreaSummaries.weekChange(null, 85.0)).isNull()
    }
}
