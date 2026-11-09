package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PortionMathTest {
    private val rice = NutritionItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, 0.8)

    @Test
    fun `changing grams scales kcal and macros proportionally`() {
        val r = PortionMath.scale(rice, 250.0)
        assertThat(r.grams).isEqualTo(250.0)
        assertThat(r.kcal).isWithin(1e-9).of(325.0)
        assertThat(r.carbsG).isWithin(1e-9).of(70.0)
    }

    @Test
    fun `items without grams or zero grams are not scaled`() {
        assertThat(PortionMath.scale(rice.copy(grams = null), 100.0)).isEqualTo(rice.copy(grams = null))
        assertThat(PortionMath.scale(rice, -5.0)).isEqualTo(rice)
    }

    @Test
    fun `hidden fat amounts add an oil item (FR-004)`() {
        assertThat(PortionMath.hiddenFat(HiddenFat.NONE)).isNull()
        val tbsp = PortionMath.hiddenFat(HiddenFat.TABLESPOON)!!
        assertThat(tbsp.fatG).isWithin(1e-9).of(13.5)
        assertThat(tbsp.kcal).isWithin(1e-9).of(120.0)
        assertThat(PortionMath.hiddenFat(HiddenFat.TWO_TABLESPOONS)!!.kcal).isWithin(1e-9).of(240.0)
        assertThat(PortionMath.hiddenFat(HiddenFat.TEASPOON)!!.kcal).isWithin(1e-9).of(40.0)
    }

    // ---- T401 (FR-L01): grams / portion / multiplier [L2] -------------------------------------------------------

    private val toast = Portion(grams = 60.0, qty = 2.0, kcal = 160.0, proteinG = 6.0, carbsG = 30.0, fatG = 2.0)

    @Test
    fun `T401 L2 a new gram amount rescales kcal, macros and the count`() {
        val r = PortionMath.rescale(toast, AmountUnit.GRAM, 90.0)
        assertThat(r.grams).isWithin(1e-9).of(90.0)
        assertThat(r.qty).isWithin(1e-9).of(3.0)
        assertThat(r.kcal).isWithin(1e-9).of(240.0)
        assertThat(r.proteinG).isWithin(1e-9).of(9.0)
        assertThat(r.carbsG).isWithin(1e-9).of(45.0)
        assertThat(r.fatG).isWithin(1e-9).of(3.0)
    }

    @Test
    fun `T401 L2 a new count of portions or pieces rescales the grams too`() {
        val r = PortionMath.rescale(toast, AmountUnit.PIECE, 1.0)
        assertThat(r.grams).isWithin(1e-9).of(30.0)
        assertThat(r.kcal).isWithin(1e-9).of(80.0)
        assertThat(PortionMath.rescale(toast, AmountUnit.PORTION, 4.0).kcal).isWithin(1e-9).of(320.0)
    }

    @Test
    fun `T401 L2 the meal multiplier halves and doubles every part`() {
        val half = PortionMath.multiply(toast, 0.5)
        assertThat(half).isEqualTo(Portion(30.0, 1.0, 80.0, 3.0, 15.0, 1.0))
        assertThat(PortionMath.multiply(half, 2.0)).isEqualTo(toast)
        assertThat(PortionMath.multiply(toast, 0.0)).isEqualTo(toast) // never zeroes a meal
        assertThat(PortionMath.multiply(toast, Double.NaN)).isEqualTo(toast)
        val rice = PortionMath.multiply(NutritionItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, 0.8), 2.0)
        assertThat(rice.grams).isEqualTo(300.0)
        assertThat(rice.kcal).isEqualTo(390.0)
    }

    @Test
    fun `T401 L2 an unknown amount is set without changing the values, a bad one changes nothing`() {
        val noWeight = toast.copy(grams = null)
        assertThat(PortionMath.rescale(noWeight, AmountUnit.GRAM, 120.0)).isEqualTo(noWeight.copy(grams = 120.0))
        assertThat(PortionMath.rescale(toast, AmountUnit.GRAM, 0.0)).isEqualTo(toast)
        assertThat(PortionMath.rescale(toast, AmountUnit.GRAM, -3.0)).isEqualTo(toast)
    }

    @Test
    fun `T401 L2 switching the unit keeps the values - a missing count becomes one portion`() {
        assertThat(PortionMath.amountOf(toast, AmountUnit.GRAM)).isEqualTo(60.0)
        assertThat(PortionMath.amountOf(toast, AmountUnit.PIECE)).isEqualTo(2.0)
        val grams = Portion(150.0, null, 195.0, 4.0, 42.0, 0.5)
        val asPortion = PortionMath.withUnit(grams, AmountUnit.PORTION)
        assertThat(asPortion).isEqualTo(grams.copy(qty = 1.0))
        assertThat(PortionMath.rescale(asPortion, AmountUnit.PORTION, 2.0).grams).isWithin(1e-9).of(300.0)
        // No weight known: grams stay unknown (the owner types them), nothing is invented.
        assertThat(PortionMath.withUnit(toast.copy(grams = null), AmountUnit.GRAM).grams).isNull()
    }
}
