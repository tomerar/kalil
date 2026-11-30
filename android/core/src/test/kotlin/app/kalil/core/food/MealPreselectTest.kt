package app.kalil.core.food

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T521 (FR-M22, A-11): the meal the one MealPicker opens with. */
class MealPreselectTest {
    @Test
    fun `F39_E1 on today the clock's meal is preselected`() {
        assertThat(MealPreselect.of(null, today = true, clock = MealSlot.LUNCH)).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `F39_E1 the meal of the plus he tapped wins over the clock, on any day`() {
        assertThat(MealPreselect.of(MealSlot.DINNER, today = true, clock = MealSlot.LUNCH)).isEqualTo(MealSlot.DINNER)
        assertThat(MealPreselect.of(MealSlot.DINNER, today = false, clock = MealSlot.LUNCH)).isEqualTo(MealSlot.DINNER)
    }

    @Test
    fun `F39_E1 between windows (16-30) the clock says OTHER - the picker shows Other preselected`() {
        assertThat(MealPreselect.of(null, today = true, clock = MealSlot.OTHER)).isEqualTo(MealSlot.OTHER)
        assertThat(MealPreselect.showsOther(MealSlot.OTHER)).isTrue()
        assertThat(MealPreselect.showsOther(MealSlot.LUNCH)).isFalse()
    }

    @Test
    fun `F39_E1 a back-filled day from the FAB with no meal given is Other`() {
        assertThat(MealPreselect.of(null, today = false, clock = MealSlot.LUNCH)).isEqualTo(MealSlot.OTHER)
    }

    @Test
    fun `A-26 the four chips keep the 1_5_0 time order`() {
        assertThat(MealPreselect.CHIPS)
            .containsExactly(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER).inOrder()
    }
}
