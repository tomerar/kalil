package app.kalil.food

import app.kalil.food.barcode.LookupResult
import app.kalil.food.barcode.OpenFoodFacts
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class OpenFoodFactsTest {
    private fun fixture(n: String) = File("src/test/resources/fixtures/off/$n").readText()

    @Test
    fun `010 K-38 the User-Agent names Kalil and its real version, nothing personal`() {
        assertThat(OpenFoodFacts.USER_AGENT).isEqualTo("Kalil/${app.kalil.BuildConfig.VERSION_NAME} (Android)")
    }

    @Test
    fun `found product - per 100 g values, Hebrew name when the app is in Hebrew, serving parsed`() {
        val he = OpenFoodFacts.parse("7290000066318", fixture("found.json"), hebrew = true) as LookupResult.Found
        assertThat(he.product.name).isEqualTo("קוטג׳ 5%")
        assertThat(he.product.kcalPer100g).isEqualTo(95.0)
        assertThat(he.product.servingGrams).isEqualTo(50.0)
        val en = OpenFoodFacts.parse("7290000066318", fixture("found.json"), hebrew = false) as LookupResult.Found
        assertThat(en.product.name).isEqualTo("Cottage cheese 5%")
    }

    @Test
    fun `unknown or nutrient-less product is not found (manual add)`() {
        assertThat(OpenFoodFacts.parse("0000", fixture("notfound.json"), false)).isEqualTo(LookupResult.NotFound)
        assertThat(OpenFoodFacts.parse("123", fixture("nonutrients.json"), false)).isEqualTo(LookupResult.NotFound)
        assertThat(OpenFoodFacts.parse("x", "garbage", false)).isEqualTo(LookupResult.NotFound)
    }
}
