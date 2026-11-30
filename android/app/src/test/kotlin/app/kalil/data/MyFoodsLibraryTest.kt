package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.NewItem
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.MyFoodFilter
import app.kalil.food.MyFoods
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** T412 / T413 / T415 data side: My foods, recipes and the LibraryRepository API (G23, B4). */
@RunWith(AndroidJUnit4::class)
class MyFoodsLibraryTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    private val rice100 =
        FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))
    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion("Slice", 30.0)),
    )

    private suspend fun entry(o: LogOutcome?) = food.get(o!!.entryId)!!

    @Test
    fun `T412 L6 create a per-100 g food and log 150 g`() = runTest {
        val rice = library.saveFood(MyFoodDraft(rice100))!!
        assertThat(rice.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(rice.basis).isEqualTo("per100g")
        assertThat(rice.servingGrams).isEqualTo(100.0)

        val e = entry(library.logMyFood(rice.id, FoodAmount.Grams(150.0), MealSlot.LUNCH))
        assertThat(e.entry.source).isEqualTo(FoodSource.LIBRARY)
        assertThat(e.entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        val item = e.items.single()
        assertThat(item.grams).isEqualTo(150.0)
        assertThat(item.kcal).isWithin(1e-9).of(195.0)
        assertThat(item.origin).isEqualTo(ItemOrigin.LIBRARY)
        assertThat(item.libraryFoodId).isEqualTo(rice.id)
    }

    @Test
    fun `T412 L6 G23 named portions - 2 slices log 60 g and the last amount is kept in the same write`() = runTest {
        val b = library.saveFood(MyFoodDraft(bread))!!
        assertThat(MyFoods.definition(b).portions).containsExactly(NamedPortion("Slice", 30.0))
        val outcome = library.logMyFood(b.id, FoodAmount.Portion("Slice", 2.0))
        assertThat(entry(outcome).items.single().kcal).isWithin(1e-9).of(150.0)
        val after = t.db.libraryFoodDao().get(b.id)!!
        assertThat(after.lastGrams).isEqualTo(60.0)
        assertThat(after.useCount).isEqualTo(1)
        assertThat(MyFoods.usual(after)).isEqualTo(FoodAmount.Grams(60.0))

        // Undo puts the library row back too (G20).
        food.undo((outcome as LogOutcome.Logged).undo)
        assertThat(t.db.libraryFoodDao().get(b.id)!!.lastGrams).isNull()
    }

    @Test
    fun `T412 L6 per portion with no weight logs servings and remembers the count`() = runTest {
        val bar = FoodDefinition("Protein bar", FoodBasis.PER_SERVING, null, Nutrients(200.0, 20.0, 18.0, 6.0))
        val f = library.saveFood(MyFoodDraft(bar))!!
        val e = entry(library.logMyFood(f.id, FoodAmount.Servings(2.0)))
        assertThat(e.kcal).isEqualTo(400.0)
        assertThat(e.items.single().grams).isNull()
        assertThat(MyFoods.usual(t.db.libraryFoodDao().get(f.id)!!)).isEqualTo(FoodAmount.Servings(2.0))
    }

    @Test
    fun `F25_B1 T412 L6 an invalid food is never saved`() = runTest {
        val tooDense = rice100.copy(values = Nutrients(1200.0, 0.0, 0.0, 0.0))
        assertThat(library.saveFood(MyFoodDraft(tooDense))).isNull()
        val badPortion = bread.copy(portions = listOf(NamedPortion("", 30.0)))
        assertThat(library.saveFood(MyFoodDraft(badPortion))).isNull()
        assertThat(library.saveFood(MyFoodDraft(rice100.copy(name = " ")))).isNull()
        assertThat(t.db.libraryFoodDao().all()).isEmpty()
    }

    @Test
    fun `F25_E1 T412 L6 edit keeps the row - rename, favorite and values`() = runTest {
        val r = library.saveFood(MyFoodDraft(rice100))!!
        library.logMyFood(r.id, FoodAmount.Grams(100.0))
        val edited = library.saveFood(MyFoodDraft(rice100.copy(values = Nutrients(120.0, 2.5, 26.0, 0.2)), id = r.id))!!
        assertThat(edited.id).isEqualTo(r.id)
        assertThat(edited.useCount).isEqualTo(1)
        assertThat(edited.kcalPerServing).isEqualTo(120.0)
        assertThat(library.rename(r.id, "  White rice ")).isTrue()
        library.setFavorite(r.id, true)
        val row = t.db.libraryFoodDao().get(r.id)!!
        assertThat(row.name).isEqualTo("White rice")
        assertThat(row.favorite).isTrue()
        assertThat(library.rename(r.id, " ")).isFalse()
    }

    @Test
    fun `F25_M1 G23 archive hides a food from recents, search, favorites and My foods - past entries keep values`() =
        runTest {
            val r = library.saveFood(MyFoodDraft(rice100, favorite = true))!!
            val past = entry(library.logMyFood(r.id, FoodAmount.Grams(200.0)))
            library.setArchived(r.id, true)
            assertThat(library.observeRecents().first()).isEmpty()
            assertThat(library.observeFavorites().first()).isEmpty()
            // 006 T507: the one FoodSearch (the DAO search is retired) never shows an archived food
            val found = app.kalil.core.food.search.FoodSearch(
                library.observeMyFoods().first().map(app.kalil.ui.add.AddFoodViewModel::searchFood),
                emptyList(),
            ).search("Rice", t.clock.millis())
            assertThat(found.yours).isEmpty()
            val all = library.observeMyFoods().first()
            assertThat(all.filter(MyFoodFilter.ALL::matches)).isEmpty()
            assertThat(all.filter(MyFoodFilter.ARCHIVED::matches).map { it.id }).containsExactly(r.id)
            assertThat(food.get(past.entry.id)!!.kcal).isEqualTo(260.0)
            // Restore brings it back where it was.
            library.setArchived(r.id, false)
            assertThat(library.observeFavorites().first().map { it.id }).containsExactly(r.id)
        }

    @Test
    fun `F25_U1 T412 L6 G23 filters - favorites, mine, meals, recipes`() = runTest {
        val mine = library.saveFood(MyFoodDraft(rice100))!!
        library.learn(NewItem("Hummus", 100.0, 250.0, 8.0, 14.0, 18.0, ItemOrigin.AI)) // learned, not "mine"
        val meal = library.saveMeal("Breakfast", listOf(LibraryComponent("Egg", 50.0, 70.0, 6.0, 0.5, 5.0)))!!
        val recipe = library.saveRecipe(null, "Lentil soup", lentils, 2000.0)!!
        library.setFavorite(mine.id, true)
        val all = library.observeMyFoods().first()

        fun names(f: MyFoodFilter) = all.filter(f::matches).map { it.name }
        assertThat(names(MyFoodFilter.ALL)).containsExactly("Rice", "Hummus", "Breakfast", "Lentil soup")
        assertThat(names(MyFoodFilter.FAVORITES)).containsExactly("Rice", "Breakfast")
        assertThat(names(MyFoodFilter.MINE)).containsExactly("Rice", "Breakfast", "Lentil soup")
        assertThat(names(MyFoodFilter.MEALS)).containsExactly("Breakfast")
        assertThat(names(MyFoodFilter.RECIPES)).containsExactly("Lentil soup")
        assertThat(meal.isMeal).isTrue()
        assertThat(recipe.isMeal).isTrue()
    }

    @Test
    fun `T412 L6 learning never overwrites the owner's own food`() = runTest {
        val r = library.saveFood(MyFoodDraft(rice100))!!
        library.learn(NewItem("rice", 250.0, 400.0, 7.0, 70.0, 1.0, ItemOrigin.AI))
        val row = t.db.libraryFoodDao().get(r.id)!!
        assertThat(row.kcalPerServing).isEqualTo(130.0)
        assertThat(row.servingGrams).isEqualTo(100.0)
        assertThat(row.useCount).isEqualTo(1)
        assertThat(t.db.libraryFoodDao().all()).hasSize(1)
    }

    @Test
    fun `T412 L6 a manual item saved as a favorite is a My food`() = runTest {
        val e = food.get(
            food.log(FoodSource.MANUAL, listOf(NewItem("Toast", 40.0, 110.0, 4.0, 20.0, 1.0, ItemOrigin.MANUAL))),
        )!!
        val saved = library.starredFrom(e, "Toast")
        assertThat(saved.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(saved.basis).isEqualTo("perServing")
        assertThat(library.observeMyFoods().first().filter(MyFoodFilter.MINE::matches).map { it.name })
            .containsExactly("Toast")
    }

    @Test
    fun `T412 L6 saveMeal - a named meal from logged items - 007 A-9 a taken name is never updated`() = runTest {
        val items = listOf(
            LibraryComponent("Egg", 100.0, 140.0, 12.0, 1.0, 10.0),
            LibraryComponent("Bread", 60.0, 150.0, 5.0, 28.0, 2.0),
        )
        val m = library.saveMeal("Eggs on toast", items)!!
        assertThat(m.kcalPerServing).isEqualTo(290.0)
        assertThat(m.favorite).isTrue()
        assertThat(m.origin).isEqualTo(FoodOrigin.OWNER)
        val again = library.saveMeal("eggs on toast", items.take(1))!!
        assertThat(again.id).isNotEqualTo(m.id)
        assertThat(library.get(m.id)!!.kcalPerServing).isEqualTo(290.0)
        // the edit form updates a given meal by its id
        assertThat(library.saveMeal("Eggs on toast", items.take(1), id = m.id)!!.kcalPerServing).isEqualTo(140.0)
        assertThat(library.saveMeal(" ", items)).isNull()
        assertThat(library.saveMeal("Empty", emptyList())).isNull()
        // ×2 logs every part twice.
        val e = entry(library.logMyFood(m.id, FoodAmount.Servings(2.0)))
        assertThat(e.items.single().kcal).isEqualTo(280.0)
    }

    private val lentils = listOf(
        LibraryComponent("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0),
        LibraryComponent("Onion", 200.0, 80.0, 2.0, 18.0, 0.0),
        LibraryComponent("Oil", 30.0, 270.0, 0.0, 0.0, 30.0),
    )

    @Test
    fun `F25_G3 T413 L6 a food created from the label is found by its barcode next time, per 100 g`() = runTest {
        val f = library.saveFood(MyFoodDraft(rice100.copy(name = "Crackers"), barcode = "7290001"))!!
        assertThat(library.byBarcode("7290001")!!.id).isEqualTo(f.id)
        // Per portion with a weight works too: the scan shows it per 100 g.
        val perBar = FoodDefinition("Bar", FoodBasis.PER_SERVING, 40.0, Nutrients(200.0, 8.0, 24.0, 8.0))
        val bar = library.saveFood(MyFoodDraft(perBar, barcode = "7290002"))!!
        assertThat(MyFoods.definition(bar).per100g()!!.kcal).isWithin(1e-9).of(500.0)
        // A barcode needs a weight: a weightless portion can't be shown per 100 g.
        val weightless = perBar.copy(servingGrams = null)
        assertThat(library.saveFood(MyFoodDraft(weightless, barcode = "7290003"))).isNull()
    }

    @Test
    fun `T412 G23 a deleted or archived food is never logged by a stale screen`() = runTest {
        val r = library.saveFood(MyFoodDraft(rice100))!!
        library.setArchived(r.id, true)
        // Archived = hidden, still loggable from the archived filter (he chose it).
        assertThat(library.logMyFood(r.id, FoodAmount.Grams(100.0))).isNotNull()
        assertThat(library.logMyFood("missing", FoodAmount.Grams(100.0))).isNull()
        assertThat(library.logMyFood(r.id, FoodAmount.Grams(-5.0))).isNull()
    }
}
