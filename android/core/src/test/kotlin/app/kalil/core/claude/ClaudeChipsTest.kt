package app.kalil.core.claude

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * 014 T681 (FR-V42, ux-flows §13): a Claude card's data chips come from its `cardJson` rows only — a row whose label
 * names an area and whose value carries a number; at most three, in the card's order. Nothing is computed or added.
 */
class ClaudeChipsTest {
    @Test
    fun `FR-V42 the nightly summary - calories, protein and water, the rest stays in the card`() {
        val rows = listOf(
            "Calories" to "1820",
            "Protein g" to "122",
            "Water" to "2400",
            "Steps" to "6240",
        )
        val chips = ClaudeChips.of(rows)
        assertThat(chips.map { it.area })
            .containsExactly(ChipArea.FOOD, ChipArea.FOOD, ChipArea.WATER).inOrder()
        assertThat(chips.map { it.row }).containsExactly(0, 1, 2).inOrder()
        assertThat(chips.map { it.value }).containsExactly("1820", "122", "2400").inOrder()
        assertThat(chips.first().label).isEqualTo("Calories")
    }

    @Test
    fun `FR-V42 Hebrew labels - the same areas`() {
        val rows = listOf("קלוריות" to "1,860", "חלבון" to "132 ג׳", "שתייה" to "2.4 ל׳")
        assertThat(ClaudeChips.of(rows).map { it.area })
            .containsExactly(ChipArea.FOOD, ChipArea.FOOD, ChipArea.WATER).inOrder()
        assertThat(ClaudeChips.areaOf("צעדים")).isEqualTo(ChipArea.MOVEMENT)
        assertThat(ClaudeChips.areaOf("מגמת משקל")).isEqualTo(ChipArea.WEIGHT)
        assertThat(ClaudeChips.areaOf("צום")).isEqualTo(ChipArea.FASTING)
        assertThat(ClaudeChips.areaOf("קק״ל")).isEqualTo(ChipArea.FOOD)
    }

    @Test
    fun `FR-V42 every area - English`() {
        assertThat(ClaudeChips.areaOf("kcal")).isEqualTo(ChipArea.FOOD)
        assertThat(ClaudeChips.areaOf("Weight trend")).isEqualTo(ChipArea.WEIGHT)
        assertThat(ClaudeChips.areaOf("trend")).isEqualTo(ChipArea.WEIGHT)
        assertThat(ClaudeChips.areaOf("Workout")).isEqualTo(ChipArea.MOVEMENT)
        assertThat(ClaudeChips.areaOf("Micro-workouts")).isEqualTo(ChipArea.MOVEMENT)
        assertThat(ClaudeChips.areaOf("Fasting")).isEqualTo(ChipArea.FASTING)
        assertThat(ClaudeChips.areaOf("Mood")).isNull()
    }

    @Test
    fun `FR-V42 a row with no number or no area is no chip - never more than three`() {
        val rows = listOf(
            "Mood" to "12",
            "Water" to "plenty",
            "Calories" to "1800",
            "Protein" to "110",
            "Steps" to "5000",
            "Water" to "2000",
        )
        val chips = ClaudeChips.of(rows)
        assertThat(chips).hasSize(ClaudeChips.MAX)
        assertThat(chips.map { it.row }).containsExactly(2, 3, 4).inOrder()
        assertThat(ClaudeChips.of(emptyList())).isEmpty()
        assertThat(ClaudeChips.of(listOf("Mood" to "good"))).isEmpty()
    }

    @Test
    fun `FR-V42 a blank label is no chip`() {
        assertThat(ClaudeChips.of(listOf("" to "1800", "  " to "5"))).isEmpty()
    }
}
