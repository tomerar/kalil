package app.kalil.core.food

import app.kalil.core.claude.ClaudeMealParser
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DrinkCatalogTest {
    private val catalog = DrinkCatalog()

    @Test
    fun `G12 every contract drink code has a default`() {
        assertThat(DrinkCatalog.DEFAULTS.keys).containsExactlyElementsIn(ClaudeMealParser.DRINKS)
        DrinkCatalog.DEFAULTS.forEach { (code, d) ->
            assertThat(d.code).isEqualTo(code)
            assertThat(d.defaultMl).isGreaterThan(0)
        }
    }

    @Test
    fun `G12 a coffee counts 100 percent toward fluid unless overridden`() {
        assertThat(catalog.fluidMl("coffee", 200.0)).isWithin(1e-9).of(200.0)
        val owner = DrinkCatalog(mapOf("coffee" to DrinkOverride(fluidShare = 0.5)))
        assertThat(owner.fluidMl("coffee", 200.0)).isWithin(1e-9).of(100.0)
    }

    @Test
    fun `G12 every drink counts 100 percent toward the goal by default`() {
        ClaudeMealParser.DRINKS.forEach { code ->
            assertThat(catalog[code].fluidShare).isEqualTo(1.0)
            assertThat(catalog.fluidMl(code, 330.0)).isWithin(1e-9).of(330.0)
        }
    }

    @Test
    fun `G14 default ml for the usual cups`() {
        assertThat(catalog["water"].defaultMl).isEqualTo(250)
        assertThat(catalog["coffee"].defaultMl).isEqualTo(200)
        assertThat(catalog["tea"].defaultMl).isEqualTo(250)
        assertThat(catalog["soda"].defaultMl).isEqualTo(330)
        assertThat(catalog["beer"].defaultMl).isEqualTo(330)
    }

    @Test
    fun `G12 caloric drinks give kcal per ml from the per 100 ml table`() {
        assertThat(catalog["milk"].kcalPerMl).isWithin(1e-9).of(0.6)
        assertThat(catalog["juice"].kcalPerMl).isWithin(1e-9).of(0.45)
        assertThat(catalog["soda"].kcalPerMl).isWithin(1e-9).of(0.42)
        assertThat(catalog["beer"].kcalPerMl).isWithin(1e-9).of(0.43)
        val latte = catalog.nutrients("coffee_milk", 450.0)
        assertThat(latte.kcal).isWithin(1e-9).of(180.0)
        assertThat(latte.proteinG).isWithin(1e-9).of(9.0)
        assertThat(latte.carbsG).isWithin(1e-9).of(13.5)
        assertThat(latte.fatG).isWithin(1e-9).of(9.0)
    }

    @Test
    fun `G12 zero-calorie drinks stay zero`() {
        listOf("water", "sparkling", "tea", "coffee", "diet_soda", "other").forEach {
            assertThat(catalog[it].isCaloric).isFalse()
            assertThat(catalog.nutrients(it, 500.0)).isEqualTo(Nutrients.ZERO)
        }
        listOf("coffee_milk", "milk", "juice", "soda", "beer").forEach { assertThat(catalog[it].isCaloric).isTrue() }
    }

    @Test
    fun `G13 only a caloric drink makes a food item, values = catalog x ml over 100`() {
        assertThat(catalog.foodItem("water", 500.0, "Water")).isNull()
        val juice = catalog.foodItem("juice", 300.0, "Juice")!!
        assertThat(juice.name).isEqualTo("Juice")
        assertThat(juice.kcal).isWithin(1e-9).of(135.0)
        assertThat(juice.carbsG).isWithin(1e-9).of(30.0)
        assertThat(juice.grams).isNull()
        assertThat(catalog.foodItem("juice", 0.0, "Juice")).isNull()
        assertThat(catalog.foodItem("juice", Double.NaN, "Juice")).isNull()
    }

    @Test
    fun `G12 unknown codes map to other, a missing code is water`() {
        assertThat(DrinkCatalog.code("kombucha")).isEqualTo("other")
        assertThat(DrinkCatalog.code(" Coffee_Milk ")).isEqualTo("coffee_milk")
        assertThat(DrinkCatalog.code(null)).isEqualTo("water")
        assertThat(catalog["kombucha"].code).isEqualTo("other")
    }

    @Test
    fun `G12 other has zero kcal until the owner sets it`() {
        assertThat(catalog["other"].isCaloric).isFalse()
        val owner = DrinkCatalog(mapOf("other" to DrinkOverride(per100Ml = Nutrients(30.0, 0.0, 7.0, 0.0))))
        assertThat(owner.nutrients("kombucha", 200.0).kcal).isWithin(1e-9).of(60.0)
    }

    @Test
    fun `G12 owner overrides win field by field`() {
        val owner = DrinkCatalog(mapOf("beer" to DrinkOverride(defaultMl = 500)))
        assertThat(owner["beer"].defaultMl).isEqualTo(500)
        assertThat(owner["beer"].fluidShare).isEqualTo(1.0)
        assertThat(owner["beer"].per100Ml).isEqualTo(catalog["beer"].per100Ml)
        assertThat(owner["soda"]).isEqualTo(catalog["soda"])
    }

    @Test
    fun `G12 a fluid share above 100 percent is capped and invalid overrides are ignored`() {
        val owner = DrinkCatalog(
            mapOf(
                "milk" to DrinkOverride(fluidShare = 1.5),
                "tea" to DrinkOverride(fluidShare = -0.2, defaultMl = 0),
                "coffee" to DrinkOverride(fluidShare = Double.NaN, defaultMl = 5000),
                "juice" to DrinkOverride(per100Ml = Nutrients(-5.0, 0.0, 0.0, 0.0)),
                "soda" to DrinkOverride(per100Ml = Nutrients(Double.POSITIVE_INFINITY, 0.0, 0.0, 0.0)),
            ),
        )
        assertThat(owner["milk"].fluidShare).isEqualTo(1.0)
        assertThat(owner["tea"].fluidShare).isEqualTo(0.0)
        assertThat(owner["tea"].defaultMl).isEqualTo(250)
        assertThat(owner["coffee"]).isEqualTo(catalog["coffee"])
        assertThat(owner["juice"]).isEqualTo(catalog["juice"])
        assertThat(owner["soda"]).isEqualTo(catalog["soda"])
    }

    @Test
    fun `G12 an override for an unknown code changes nothing`() {
        val owner = DrinkCatalog(mapOf("kombucha" to DrinkOverride(defaultMl = 400)))
        assertThat(owner["other"]).isEqualTo(catalog["other"])
    }

    @Test
    fun `G12 a negative or non-finite amount counts nothing`() {
        assertThat(catalog.fluidMl("water", -100.0)).isEqualTo(0.0)
        assertThat(catalog.fluidMl("water", Double.NaN)).isEqualTo(0.0)
        assertThat(catalog.nutrients("milk", -100.0)).isEqualTo(Nutrients.ZERO)
    }
}
