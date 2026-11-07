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
}
