package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T415 recipes (US-L6, G23): ingredients + total cooked weight, logged by grams or by share. */
@RunWith(AndroidJUnit4::class)
class RecipeLibraryTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    private suspend fun entry(o: LogOutcome?) = food.get(o!!.entryId)!!

    private val lentils = listOf(
        LibraryComponent("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0),
        LibraryComponent("Onion", 200.0, 80.0, 2.0, 18.0, 0.0),
        LibraryComponent("Oil", 30.0, 270.0, 0.0, 0.0, 30.0),
    )

    @Test
    fun `F25_G2 T415 L13 recipe - ingredients plus total cooked weight, log 300 g of a 2000 g pot`() = runTest {
        val soup = library.saveRecipe(null, "Lentil soup", lentils, 2000.0)!!
        assertThat(soup.totalGrams).isEqualTo(2000.0)
        assertThat(soup.kcalPerServing).isEqualTo(2100.0)
        assertThat(library.components(soup).map { it.name }).containsExactly("Lentils", "Onion", "Oil")
        val e = entry(library.logMyFood(soup.id, FoodAmount.Grams(300.0)))
        assertThat(e.items.single().name).isEqualTo("Lentil soup")
        assertThat(e.items.single().grams).isEqualTo(300.0)
        assertThat(e.kcal).isWithin(1e-9).of(315.0)
    }

    @Test
    fun `T415 L13 recipe - log by share, a quarter of the pot`() = runTest {
        val soup = library.saveRecipe(null, "Lentil soup", lentils, 2000.0)!!
        val e = entry(library.logMyFood(soup.id, FoodAmount.Share(0.25)))
        assertThat(e.items.single().grams).isEqualTo(500.0)
        assertThat(e.kcal).isWithin(1e-9).of(525.0)
        assertThat(MyFoods.usual(t.db.libraryFoodDao().get(soup.id)!!)).isEqualTo(FoodAmount.Grams(500.0))
    }

    @Test
    fun `T415 L13 a one-tap log of a recipe logs its usual amount, never the whole pot`() = runTest {
        val soup = library.saveRecipe(null, "Lentil soup", lentils, 2000.0)!!
        val e = entry(library.log(soup.id))
        assertThat(e.kcal).isWithin(1e-9).of(2100.0 * MyFoods.DEFAULT_RECIPE_SHARE)
    }

    @Test
    fun `T415 L13 a recipe needs ingredients and a cooked weight, and edit keeps its id`() = runTest {
        assertThat(library.saveRecipe(null, "Soup", emptyList(), 1000.0)).isNull()
        assertThat(library.saveRecipe(null, "Soup", lentils, 0.0)).isNull()
        val soup = library.saveRecipe(null, "Soup", lentils, 2000.0)!!
        val edited = library.saveRecipe(soup.id, "Soup", lentils.take(2), 1500.0)!!
        assertThat(edited.id).isEqualTo(soup.id)
        assertThat(edited.kcalPerServing).isEqualTo(1830.0)
        assertThat(edited.totalGrams).isEqualTo(1500.0)
    }
}
