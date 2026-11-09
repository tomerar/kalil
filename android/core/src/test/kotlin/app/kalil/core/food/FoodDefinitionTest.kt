package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class FoodDefinitionTest {
    // Bread: 250 kcal, 9 P, 48 C, 2 F per 100 g; a slice is 30 g.
    private val bread = FoodDefinition(
        name = "Bread",
        basis = FoodBasis.PER_100G,
        servingGrams = 100.0,
        values = Nutrients(250.0, 9.0, 48.0, 2.0),
        portions = listOf(NamedPortion("Slice", 30.0), NamedPortion("Half loaf", 400.0)),
    )

    // Yogurt label per cup of 150 g: 120 kcal, 15 P, 9 C, 3 F.
    private val yogurt = FoodDefinition(
        name = "Yogurt",
        basis = FoodBasis.PER_SERVING,
        servingGrams = 150.0,
        values = Nutrients(120.0, 15.0, 9.0, 3.0),
    )

    @Test
    fun `G23 stored basis strings map per100g, perServing and legacy null`() {
        assertThat(FoodBasis.fromStored("per100g")).isEqualTo(FoodBasis.PER_100G)
        assertThat(FoodBasis.fromStored("perServing")).isEqualTo(FoodBasis.PER_SERVING)
        assertThat(FoodBasis.fromStored(null)).isEqualTo(FoodBasis.PER_SERVING)
        assertThat(FoodBasis.fromStored("weird")).isEqualTo(FoodBasis.PER_SERVING)
        assertThat(FoodBasis.PER_100G.stored).isEqualTo("per100g")
        assertThat(FoodBasis.PER_SERVING.stored).isEqualTo("perServing")
    }

    @Test
    fun `T411 per serving converts to per 100 g`() {
        val per100 = yogurt.per100g()!!
        assertThat(per100.kcal).isWithin(1e-9).of(80.0)
        assertThat(per100.proteinG).isWithin(1e-9).of(10.0)
        assertThat(per100.carbsG).isWithin(1e-9).of(6.0)
        assertThat(per100.fatG).isWithin(1e-9).of(2.0)
    }

    @Test
    fun `T411 per 100 g converts to per portion`() {
        val slice = bread.perGrams(30.0)!!
        assertThat(slice.kcal).isWithin(1e-9).of(75.0)
        assertThat(slice.carbsG).isWithin(1e-9).of(14.4)
    }

    @Test
    fun `T411 switching basis keeps the food the same and round-trips`() {
        val asServing = bread.withBasis(FoodBasis.PER_SERVING, servingGrams = 30.0)!!
        assertThat(asServing.basis).isEqualTo(FoodBasis.PER_SERVING)
        assertThat(asServing.servingGrams).isEqualTo(30.0)
        assertThat(asServing.values.kcal).isWithin(1e-9).of(75.0)
        val back = asServing.withBasis(FoodBasis.PER_100G)!!
        assertThat(back.servingGrams).isEqualTo(100.0)
        assertThat(back.values.kcal).isWithin(1e-9).of(250.0)
        assertThat(back.values.fatG).isWithin(1e-9).of(2.0)
        assertThat(back.portions).isEqualTo(bread.portions)
    }

    @Test
    fun `T411 a per-serving food without grams cannot convert by weight`() {
        val bar = FoodDefinition("Bar", FoodBasis.PER_SERVING, null, Nutrients(200.0, 10.0, 20.0, 8.0))
        assertThat(bar.per100g()).isNull()
        assertThat(bar.perGrams(50.0)).isNull()
        assertThat(bar.withBasis(FoodBasis.PER_100G)).isNull()
        assertThat(bar.forGrams(50.0)).isNull()
        // …but servings still work.
        assertThat(bar.forServings(2.0)!!.kcal).isWithin(1e-9).of(400.0)
        assertThat(bar.forServings(2.0)!!.grams).isNull()
    }

    @Test
    fun `T411 logging by grams gives a NutritionItem scaled by PortionMath`() {
        val item = bread.forGrams(45.0)!!
        assertThat(item.name).isEqualTo("Bread")
        assertThat(item.grams).isEqualTo(45.0)
        assertThat(item.kcal).isWithin(1e-9).of(112.5)
        assertThat(item.confidence).isNull()
    }

    @Test
    fun `T411 named portions log their grams times the count`() {
        val item = bread.forPortion("slice", 2.0)!!
        assertThat(item.grams).isWithin(1e-9).of(60.0)
        assertThat(item.kcal).isWithin(1e-9).of(150.0)
        assertThat(bread.portion("SLICE ")).isEqualTo(NamedPortion("Slice", 30.0))
        assertThat(bread.forPortion("bowl", 1.0)).isNull()
    }

    @Test
    fun `T411 servings use the serving grams`() {
        val two = yogurt.forServings(2.0)!!
        assertThat(two.grams).isWithin(1e-9).of(300.0)
        assertThat(two.kcal).isWithin(1e-9).of(240.0)
        val half = yogurt.forServings(0.5)!!
        assertThat(half.proteinG).isWithin(1e-9).of(7.5)
    }

    @Test
    fun `T411 zero, negative and non-finite amounts give nothing`() {
        assertThat(bread.forGrams(0.0)).isNull()
        assertThat(bread.forGrams(-10.0)).isNull()
        assertThat(bread.forGrams(Double.NaN)).isNull()
        assertThat(bread.forServings(0.0)).isNull()
        assertThat(bread.forPortion("Slice", -1.0)).isNull()
        assertThat(bread.forShare(0.0)).isNull()
    }

    @Test
    fun `G23 a recipe is values for the whole pot, a share is grams over total cooked weight`() {
        val ingredients = listOf(
            NutritionItem("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0, null),
            NutritionItem("Oil", 27.0, 240.0, 0.0, 0.0, 27.0, null),
            NutritionItem("Onion", 200.0, 80.0, 2.0, 18.0, 0.0, null),
        )
        val soup = FoodDefinition.recipe("Lentil soup", ingredients, totalCookedGrams = 2000.0)!!
        assertThat(soup.isRecipe).isTrue()
        assertThat(soup.totalGrams).isEqualTo(2000.0)
        assertThat(soup.values.kcal).isWithin(1e-9).of(2070.0)
        val bowl = soup.forGrams(400.0)!!
        assertThat(bowl.kcal).isWithin(1e-9).of(414.0)
        assertThat(bowl.proteinG).isWithin(1e-9).of(25.4)
        assertThat(bowl.fatG).isWithin(1e-9).of(6.4)
        val quarter = soup.forShare(0.25)!!
        assertThat(quarter.grams).isWithin(1e-9).of(500.0)
        assertThat(quarter.kcal).isWithin(1e-9).of(517.5)
        assertThat(soup.per100g()!!.kcal).isWithin(1e-9).of(103.5)
    }

    @Test
    fun `G23 a recipe needs a positive cooked weight and at least one ingredient`() {
        val one = listOf(NutritionItem("Rice", 100.0, 130.0, 2.7, 28.0, 0.3, null))
        assertThat(FoodDefinition.recipe("R", one, 0.0)).isNull()
        assertThat(FoodDefinition.recipe("R", one, Double.POSITIVE_INFINITY)).isNull()
        assertThat(FoodDefinition.recipe("R", emptyList(), 300.0)).isNull()
    }

    @Test
    fun `G23 share of a non-recipe is servings`() {
        assertThat(yogurt.forShare(1.0)!!.kcal).isWithin(1e-9).of(120.0)
    }

    @Test
    fun `T411 a valid food passes the NutritionValidator ranges`() {
        assertThat(bread.check().ok).isTrue()
        assertThat(yogurt.check().ok).isTrue()
        assertThat(bread.check().macroMismatch).isFalse()
    }

    @Test
    fun `T411 validation reuses the NutritionValidator drop reasons`() {
        assertThat(bread.copy(name = " ").check().drop).isEqualTo(DropReason.BLANK_NAME)
        assertThat(bread.copy(values = Nutrients(-1.0, 0.0, 0.0, 0.0)).check().drop)
            .isEqualTo(DropReason.KCAL_OUT_OF_RANGE)
        assertThat(bread.copy(values = Nutrients(100.0, -1.0, 0.0, 0.0)).check().drop)
            .isEqualTo(DropReason.NEGATIVE_VALUE)
        assertThat(bread.copy(values = Nutrients(Double.NaN, 0.0, 0.0, 0.0)).check().drop)
            .isEqualTo(DropReason.NOT_A_NUMBER)
        val huge = yogurt.copy(values = Nutrients(NutritionValidator.MAX_KCAL_PER_ITEM + 1, 0.0, 0.0, 0.0))
        assertThat(huge.check().drop).isEqualTo(DropReason.KCAL_OUT_OF_RANGE)
        val heavy = yogurt.copy(servingGrams = NutritionValidator.MAX_GRAMS_PER_ITEM + 1)
        assertThat(heavy.check().drop).isEqualTo(DropReason.GRAMS_OUT_OF_RANGE)
        assertThat(yogurt.copy(servingGrams = 0.0).check().drop).isEqualTo(DropReason.GRAMS_OUT_OF_RANGE)
        assertThat(heavy.check().ok).isFalse()
    }

    @Test
    fun `T411 per 100 g density over 900 kcal is out of range`() {
        val impossible = bread.copy(values = Nutrients(950.0, 0.0, 0.0, 100.0))
        assertThat(impossible.check().drop).isEqualTo(DropReason.KCAL_OUT_OF_RANGE)
        val oil = bread.copy(values = Nutrients(884.0, 0.0, 0.0, 100.0))
        assertThat(oil.check().ok).isTrue()
    }

    @Test
    fun `T411 a recipe is checked per 100 g, so a big pot is fine`() {
        val pot = FoodDefinition.recipe(
            "Stew",
            listOf(NutritionItem("Beef", 1500.0, 2500.0, 300.0, 0.0, 140.0, null)) +
                listOf(NutritionItem("Potato", 1500.0, 1150.0, 30.0, 260.0, 1.5, null)),
            totalCookedGrams = 3500.0,
        )!!
        assertThat(pot.values.kcal).isGreaterThan(NutritionValidator.MAX_KCAL_PER_ITEM)
        assertThat(pot.check().ok).isTrue()
    }

    @Test
    fun `T411 bad named portions are reported`() {
        val bad = bread.copy(
            portions = listOf(
                NamedPortion("Slice", 30.0),
                NamedPortion(" slice", 25.0),
                NamedPortion("", 10.0),
                NamedPortion("Crate", NutritionValidator.MAX_GRAMS_PER_ITEM + 1),
                NamedPortion("Crumb", 0.0),
            ),
        )
        val check = bad.check()
        assertThat(check.ok).isFalse()
        assertThat(check.drop).isNull()
        assertThat(check.badPortions.map { it.name })
            .containsExactly(" slice", "", "Crate", "Crumb").inOrder()
    }

    @Test
    fun `T411 macro mismatch is a flag, not an error`() {
        val off = yogurt.copy(values = Nutrients(300.0, 15.0, 9.0, 3.0))
        assertThat(off.check().macroMismatch).isTrue()
        assertThat(off.check().ok).isTrue()
        val kcalOnly = yogurt.copy(values = Nutrients(300.0, 0.0, 0.0, 0.0))
        assertThat(kcalOnly.check().macroMismatch).isFalse()
    }

    @Test
    fun `T411 nutrients scale and add`() {
        val a = Nutrients(100.0, 1.0, 2.0, 3.0)
        assertThat(a * 2.0).isEqualTo(Nutrients(200.0, 2.0, 4.0, 6.0))
        assertThat(a + a).isEqualTo(Nutrients(200.0, 2.0, 4.0, 6.0))
        assertThat(Nutrients.of(NutritionItem("x", 10.0, 50.0, 1.0, 2.0, 3.0, null)))
            .isEqualTo(Nutrients(50.0, 1.0, 2.0, 3.0))
    }
}
