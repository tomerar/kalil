package app.kalil.core.chart

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T670 (FR-G07, A-3): the Calories full view's „חלוקה ממוצעת“ — the average grams of protein, carbs and fat per
 * counted day and each one's share of the calories (4/4/9 kcal per gram), whole percents that add up to 100. No
 * target and no denominator: Kalil stores no carbs or fat target (A-3).
 */
class MacroSplitTest {
    @Test
    fun `average grams per counted day and the shares of the calories`() {
        val s = MacroSplit.of(listOf(DayMacros(100.0, 200.0, 60.0), DayMacros(120.0, 180.0, 80.0)))!!
        assertThat(s.days).isEqualTo(2)
        assertThat(s.proteinG).isEqualTo(110.0)
        assertThat(s.carbsG).isEqualTo(190.0)
        assertThat(s.fatG).isEqualTo(70.0)
        // 440 + 760 + 630 = 1,830 kcal → 24.04 %, 41.53 %, 34.43 %
        assertThat(listOf(s.proteinPct, s.carbsPct, s.fatPct)).containsExactly(24, 42, 34).inOrder()
    }

    @Test
    fun `the shares always add up to 100 - the largest remainder takes the rounding`() {
        val s = MacroSplit.of(listOf(DayMacros(10.0, 10.0, 4.4444)))!!
        assertThat(s.proteinPct + s.carbsPct + s.fatPct).isEqualTo(100)
    }

    @Test
    fun `days without any macro grams are not counted - a fasted day or kcal-only entries`() {
        val s = MacroSplit.of(listOf(DayMacros(0.0, 0.0, 0.0), DayMacros(50.0, 100.0, 20.0)))!!
        assertThat(s.days).isEqualTo(1)
        assertThat(s.proteinG).isEqualTo(50.0)
    }

    @Test
    fun `no counted day - no split`() {
        assertThat(MacroSplit.of(emptyList())).isNull()
        assertThat(MacroSplit.of(listOf(DayMacros(0.0, 0.0, 0.0)))).isNull()
    }
}
