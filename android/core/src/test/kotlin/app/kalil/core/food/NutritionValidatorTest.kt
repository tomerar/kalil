package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class NutritionValidatorTest {
    private fun item(
        kcal: Double = 330.0,
        p: Double = 18.0,
        c: Double = 14.0,
        f: Double = 22.0,
        grams: Double? = 300.0,
        confidence: Double? = 0.8,
        name: String = "shakshuka",
    ) = NutritionItem(name, grams, kcal, p, c, f, confidence)

    @Test
    fun `consistent item passes with no flags`() {
        val r = NutritionValidator.validate(listOf(item()), notFood = false) as ValidationResult.Items
        assertThat(r.items.single().flags).isEmpty()
        assertThat(r.dropped).isEmpty()
    }

    @Test
    fun `F05_B4 notFood or empty list means no food detected`() {
        assertThat(NutritionValidator.validate(listOf(item()), notFood = true)).isEqualTo(ValidationResult.NoFood)
        assertThat(NutritionValidator.validate(emptyList(), notFood = false)).isEqualTo(ValidationResult.NoFood)
    }

    @Test
    fun `F05_B5 absurd kcal or grams are dropped with a reason`() {
        val r = NutritionValidator.validate(
            listOf(item(kcal = 9000.0, name = "salad"), item(grams = 2500.0, name = "rice"), item(name = "ok")),
            notFood = false,
        ) as ValidationResult.Items
        assertThat(r.items.map { it.item.name }).containsExactly("ok")
        assertThat(
            r.dropped.map {
                it.reason
            },
        ).containsExactly(DropReason.KCAL_OUT_OF_RANGE, DropReason.GRAMS_OUT_OF_RANGE)
    }

    @Test
    fun `negative values are dropped`() {
        val r = NutritionValidator.validate(listOf(item(p = -1.0), item(kcal = -5.0)), notFood = false)
        r as ValidationResult.Items
        assertThat(r.items).isEmpty()
        assertThat(r.dropped.map { it.reason }).containsExactly(DropReason.NEGATIVE_VALUE, DropReason.KCAL_OUT_OF_RANGE)
    }

    @Test
    fun `boundary 2500 kcal and 2000 g are allowed`() {
        val r = NutritionValidator.validate(
            listOf(item(kcal = 2500.0, p = 100.0, c = 300.0, f = 100.0, grams = 2000.0)),
            notFood = false,
        ) as ValidationResult.Items
        assertThat(r.items).hasSize(1)
    }

    @Test
    fun `macro kcal mismatch over 25 percent is kept but flagged low confidence`() {
        // macros say 4*10 + 4*10 + 9*0 = 80 kcal vs claimed 300
        val r = NutritionValidator.validate(
            listOf(item(kcal = 300.0, p = 10.0, c = 10.0, f = 0.0)),
            false,
        ) as ValidationResult.Items
        assertThat(r.items.single().flags).containsExactly(ItemFlag.MACRO_MISMATCH)
    }

    @Test
    fun `mismatch exactly at 25 percent is accepted`() {
        // macros = 4*25 = 100; kcal 80 -> |80-100| = 20 = 25% of 80
        val r = NutritionValidator.validate(
            listOf(item(kcal = 80.0, p = 25.0, c = 0.0, f = 0.0)),
            false,
        ) as ValidationResult.Items
        assertThat(r.items.single().flags).isEmpty()
    }

    @Test
    fun `low confidence is highlighted for review`() {
        val r = NutritionValidator.validate(listOf(item(confidence = 0.4)), false) as ValidationResult.Items
        assertThat(r.items.single().flags).containsExactly(ItemFlag.LOW_CONFIDENCE)
        val missing = NutritionValidator.validate(listOf(item(confidence = null)), false) as ValidationResult.Items
        assertThat(missing.items.single().flags).isEmpty()
    }

    @Test
    fun `zero kcal water with zero macros is fine`() {
        val r = NutritionValidator.validate(
            listOf(item(kcal = 0.0, p = 0.0, c = 0.0, f = 0.0)),
            false,
        ) as ValidationResult.Items
        assertThat(r.items.single().flags).isEmpty()
    }

    @Test
    fun `confidence out of 0-1 is dropped as invalid`() {
        val r = NutritionValidator.validate(listOf(item(confidence = 1.5)), false) as ValidationResult.Items
        assertThat(r.dropped.single().reason).isEqualTo(DropReason.INVALID_CONFIDENCE)
    }

    @Test
    fun `NaN or infinite values are dropped, never kept or guessed`() {
        val r = NutritionValidator.validate(
            listOf(
                item(p = Double.NaN),
                item(grams = Double.POSITIVE_INFINITY),
                item(kcal = Double.NaN),
                item(f = Double.POSITIVE_INFINITY),
            ),
            false,
        ) as ValidationResult.Items
        assertThat(r.items).isEmpty()
        assertThat(r.dropped.map { it.reason }.toSet()).containsExactly(DropReason.NOT_A_NUMBER)
    }

    @Test
    fun `F04_B2 macro mismatch for manual entry - only when macros are given`() {
        assertThat(NutritionValidator.macroMismatch(500.0, 10.0, 10.0, 0.0)).isTrue() // 80 kcal of macros
        assertThat(NutritionValidator.macroMismatch(500.0, 0.0, 0.0, 0.0)).isFalse() // kcal only
        assertThat(NutritionValidator.macroMismatch(500.0, 30.0, 60.0, 15.0)).isFalse() // 495 kcal
    }

    @Test
    fun `PT-06 F1-24 one item over the per-item caps - kcal or any one macro`() {
        assertThat(NutritionValidator.overItemCap(2500.0, 1000.0, 1000.0, 1000.0)).isFalse() // at the caps
        assertThat(NutritionValidator.overItemCap(2500.1, 0.0, 0.0, 0.0)).isTrue()
        assertThat(NutritionValidator.overItemCap(100.0, 1000.1, 0.0, 0.0)).isTrue()
        assertThat(NutritionValidator.overItemCap(100.0, 0.0, 1000.1, 0.0)).isTrue()
        assertThat(NutritionValidator.overItemCap(100.0, 0.0, 0.0, 1000.1)).isTrue()
    }
}
