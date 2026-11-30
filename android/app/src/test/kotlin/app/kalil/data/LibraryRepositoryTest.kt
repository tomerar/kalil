package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Clock 13:00 Bangkok (lunch window). */
@RunWith(AndroidJUnit4::class)
class LibraryRepositoryTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @After fun close() = t.close()

    private val shakshuka = NewItem("Shakshuka", 300.0, 330.0, 18.0, 14.0, 22.0, ItemOrigin.MANUAL)
    private val bread = NewItem("Bread", 60.0, 160.0, 5.0, 30.0, 2.0, ItemOrigin.MANUAL)

    @Test
    fun `log picks the current meal window, off-schedule outside windows`() = runTest {
        val now = t.clock.millis()
        t.db.mealWindowDao().upsertAll(
            DefaultSchedule.mealWindows.map {
                MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
            },
        )
        val id = food.log(FoodSource.MANUAL, listOf(shakshuka))
        val e = food.get(id)!!.entry
        assertThat(e.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(e.offSchedule).isFalse()
        t.advance(9 * 3_600_000L) // 22:00
        val late = food.get(food.log(FoodSource.MANUAL, listOf(bread)))!!.entry
        assertThat(late.mealSlot).isEqualTo(MealSlot.SNACK)
        assertThat(late.offSchedule).isTrue()
    }

    @Test
    fun `F04_G1 save meal as favorite then re-log it in one call (SC-001)`() = runTest {
        val first = food.get(food.log(FoodSource.MANUAL, listOf(shakshuka, bread)))!!
        val fav = library.saveAsFavorite(first, "Shakshuka + bread")
        assertThat(library.observeFavorites().first().map { it.name }).containsExactly("Shakshuka + bread")
        assertThat(fav.kcalPerServing).isEqualTo(490.0)

        val relogged = food.get(library.log(fav.id)!!.entryId)!!
        assertThat(relogged.entry.source).isEqualTo(FoodSource.LIBRARY)
        assertThat(relogged.items.map { it.name }).containsExactly("Shakshuka", "Bread")
        assertThat(relogged.kcal).isEqualTo(490.0)
        assertThat(t.db.libraryFoodDao().get(fav.id)!!.useCount).isEqualTo(2)
    }

    @Test
    fun `corrections are learned and preferred next time (FR-005)`() = runTest {
        library.learn(NewItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, ItemOrigin.AI))
        library.learn(NewItem("rice", 250.0, 325.0, 7.0, 70.0, 1.0, ItemOrigin.MANUAL)) // owner corrected
        // 006 T507: the DAO search is retired; the one FoodSearch finds it
        val id = app.kalil.core.food.search.FoodSearch(
            library.observeMyFoods().first().map(app.kalil.ui.add.AddFoodViewModel::searchFood),
            emptyList(),
        ).search("rice", t.clock.millis()).yours.single()
        val rice = library.get(id)!!
        assertThat(rice.servingGrams).isEqualTo(250.0)
        assertThat(rice.useCount).isEqualTo(2)
    }

    @Test
    fun `F04_G3 barcode product saved per 100 g, logged by amount, found by barcode next time`() = runTest {
        val per100 = app.kalil.food.LibraryComponent("Cottage 5%", 100.0, 95.0, 11.0, 1.3, 5.0)
        val f = library.saveProduct("7290000066318", "Cottage 5%", per100)
        val entry = food.get(library.logAmount(f.id, 250.0)!!.entryId)!!
        assertThat(entry.entry.source).isEqualTo(FoodSource.BARCODE)
        assertThat(entry.kcal).isWithin(1e-9).of(237.5)
        assertThat(entry.items.single().origin).isEqualTo(ItemOrigin.BARCODE)
        assertThat(library.byBarcode("7290000066318")!!.id).isEqualTo(f.id)
        // Saving again updates the same row (no duplicates).
        library.saveProduct("7290000066318", "Cottage cheese 5%", per100)
        assertThat(t.db.libraryFoodDao().all().count { it.barcode == "7290000066318" }).isEqualTo(1)
    }

    @Test
    fun `learning a photo item never overwrites a barcode product with the same name (review P4 #2)`() = runTest {
        val bamba = library.saveProduct(
            "729",
            "Bamba",
            app.kalil.food.LibraryComponent("Bamba", 100.0, 540.0, 15.0, 50.0, 33.0),
        )
        library.learn(NewItem("Bamba", 25.0, 135.0, 4.0, 12.0, 8.0, ItemOrigin.AI))
        val product = t.db.libraryFoodDao().get(bamba.id)!!
        assertThat(product.kcalPerServing).isEqualTo(540.0)
        assertThat(product.servingGrams).isEqualTo(100.0)
        assertThat(t.db.libraryFoodDao().all().count { it.name == "Bamba" }).isEqualTo(2)
    }
}
