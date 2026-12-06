package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * Review 2 RR3 (BUG-102): one safe rounding for every shown kcal (and grams). A damaged row (SQLite keeps ±∞; +∞ and
 * −∞ add up to NaN) must never crash a screen — `roundToInt()` throws on NaN.
 */
class KcalRoundingTest {
    @Test
    fun `BUG-102 RR3 a value that is not finite reads 0`() {
        assertThat(Double.NaN.roundKcal()).isEqualTo(0)
        assertThat(Double.POSITIVE_INFINITY.roundKcal()).isEqualTo(0)
        assertThat(Double.NEGATIVE_INFINITY.roundKcal()).isEqualTo(0)
        assertThat(Float.NaN.roundKcal()).isEqualTo(0)
        assertThat(Float.POSITIVE_INFINITY.roundKcal()).isEqualTo(0)
    }

    @Test
    fun `BUG-102 RR3 a finite value rounds half up like the tray and clamps beyond Int`() {
        assertThat(306.5.roundKcal()).isEqualTo(307)
        assertThat(306.49.roundKcal()).isEqualTo(306)
        assertThat(1e12.roundKcal()).isEqualTo(Int.MAX_VALUE)
        assertThat((-1e12).roundKcal()).isEqualTo(Int.MIN_VALUE)
        assertThat(52.5f.roundKcal()).isEqualTo(53)
    }

    @Test
    fun `BUG-102 RR3 the tray's line reads a damaged item as 0 and still counts it`() {
        val live = listOf(MealTray.Item("e1", "Bread", 80.4), MealTray.Item("e2", "Broken", Double.NaN))
        assertThat(MealTray.summary(live)).isEqualTo(MealTray.Summary(count = 2, kcal = 0))
    }
}
