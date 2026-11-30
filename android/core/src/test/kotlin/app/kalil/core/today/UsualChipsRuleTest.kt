package app.kalil.core.today

import app.kalil.core.habits.FastState
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 006 T506 (FR-B13, A-11, R36): when Today shows "usual now" chips under a meal. */
class UsualChipsRuleTest {
    private fun shown(
        slot: MealSlot = MealSlot.LUNCH,
        state: SlotState = SlotState.NOW,
        dayOffset: Int = 0,
        craving: Boolean = false,
        fast: FastState = FastState.Off,
        selecting: Boolean = false,
        mode: LifeMode = LifeMode.NORMAL,
    ) = TodayRules.usualChips(slot, state, dayOffset, craving, fast, selecting, mode)

    @Test
    fun `T506 the meal in state NOW, today, nothing in the way - shown`() {
        assertThat(shown()).isTrue()
        assertThat(shown(fast = FastState.Eating(120))).isTrue()
        assertThat(shown(fast = FastState.Open(60))).isTrue()
        assertThat(shown(mode = LifeMode.TRAVEL)).isTrue()
    }

    @Test
    fun `F35_B1 Sick or Break, a fast or cut-off, selection mode, a past or ahead day, not NOW - no chips (A-11)`() {
        assertThat(shown(mode = LifeMode.SICK)).isFalse()
        assertThat(shown(mode = LifeMode.BREAK)).isFalse()
        assertThat(shown(fast = FastState.Fasting(60, 600))).isFalse()
        assertThat(shown(fast = FastState.KitchenClosed(300))).isFalse()
        assertThat(shown(selecting = true)).isFalse()
        assertThat(shown(dayOffset = 1)).isFalse()
        assertThat(shown(dayOffset = -1)).isFalse()
        listOf(SlotState.LOGGED, SlotState.MISSED, SlotState.UPCOMING).forEach {
            assertThat(shown(state = it)).isFalse()
        }
    }

    @Test
    fun `F35_B2 SNACK while the craving chip shows - no usual snack chips (R36)`() {
        assertThat(shown(slot = MealSlot.SNACK, craving = true)).isFalse()
        assertThat(shown(slot = MealSlot.SNACK, craving = false)).isTrue()
        assertThat(shown(slot = MealSlot.DINNER, craving = true)).isTrue()
    }
}
