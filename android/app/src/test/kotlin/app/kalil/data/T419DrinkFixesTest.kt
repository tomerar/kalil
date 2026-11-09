package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.ItemOrigin
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.DrinkEdit
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodRepository
import app.kalil.food.UndoEvent
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

/**
 * T419 fixes A (G13): a drinks-diary drink touches only its own item — his corrected values and the items he added to
 * its food stay (CR-01); "Keep mine" on a deleted latte brings its drink back too (CR-04).
 */
@RunWith(AndroidJUnit4::class)
class T419DrinkFixesTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"

    @After fun close() = t.close()

    private suspend fun dayKcal() = food.observeDay(today).first().sumOf { it.kcal }

    private suspend fun dayMl() = t.db.waterEntryDao().observeTotal(today).first()

    /** A latte (250 ml, 100 kcal by the catalog) whose kcal he corrected to 80, plus 20 kcal of sugar he added. */
    private suspend fun latteWithSugar(): Pair<String, String> {
        val out = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        val entryId = out.foodEntryId!!
        val meal = food.get(entryId)!!
        val latte = meal.items.single().copy(kcal = 80.0)
        val sugar = FoodItemEntity(
            id = DayClock.newId(),
            createdAt = t.clock.millis() + 1,
            updatedAt = 0,
            entryId = entryId,
            name = "Sugar",
            grams = 5.0,
            kcal = 20.0,
            proteinG = 0.0,
            carbsG = 5.0,
            fatG = 0.0,
            origin = ItemOrigin.MANUAL,
        )
        food.save(meal.entry, listOf(latte, sugar))
        return out.undo.entryId to entryId
    }

    private suspend fun items(entryId: String) = food.get(entryId)!!.items.associateBy { it.name }

    @Test
    fun `CR-01 editing a latte's time keeps his corrected kcal and his added sugar`() = runTest {
        val (waterId, entryId) = latteWithSugar()
        val undo = food.editDrink(waterId, DrinkEdit("coffee_milk", 250, "Latte", LocalTime.of(10, 0)))!!
        val after = items(entryId)
        assertThat(after.keys).containsExactly("Latte", "Sugar")
        assertThat(after.getValue("Latte").kcal).isEqualTo(80.0)
        assertThat(dayKcal()).isEqualTo(100.0)
        assertThat(t.db.waterEntryDao().get(waterId)!!.foodEntryId).isEqualTo(entryId)
        assertThat(food.undo(undo)).isTrue()
        assertThat(items(entryId).keys).containsExactly("Latte", "Sugar")
    }

    @Test
    fun `CR-01 a bigger latte rescales his corrected kcal by the ratio, the sugar stays as it was`() = runTest {
        val (waterId, entryId) = latteWithSugar()
        food.editDrink(waterId, DrinkEdit("coffee_milk", 500, "Latte"))!!
        val after = items(entryId)
        assertThat(after.getValue("Latte").kcal).isWithin(1e-9).of(160.0)
        assertThat(after.getValue("Latte").ml).isEqualTo(500.0)
        assertThat(after.getValue("Sugar").kcal).isEqualTo(20.0)
        assertThat(dayMl()).isEqualTo(500)
    }

    @Test
    fun `CR-01 a new drink type recomputes only the drink's item, from the catalog`() = runTest {
        val (waterId, entryId) = latteWithSugar()
        food.editDrink(waterId, DrinkEdit("juice", 200, "Juice"))!!
        val after = items(entryId)
        assertThat(after.keys).containsExactly("Juice", "Sugar")
        assertThat(after.getValue("Juice").kcal).isWithin(1e-9).of(90.0) // G12 juice: 45 kcal / 100 ml
        assertThat(after.getValue("Sugar").kcal).isEqualTo(20.0)
    }

    @Test
    fun `CR-01 the latte becomes black coffee - only its item goes, the sugar stays, Undo brings it back`() = runTest {
        val (waterId, entryId) = latteWithSugar()
        val undo = food.editDrink(waterId, DrinkEdit("coffee", 250, "Coffee"))!!
        assertThat(food.get(entryId)!!.entry.deletedAt).isNull()
        assertThat(items(entryId).keys).containsExactly("Sugar")
        assertThat(dayMl()).isEqualTo(250)
        assertThat(food.undo(undo)).isTrue()
        assertThat(items(entryId).getValue("Latte").kcal).isEqualTo(80.0)
        assertThat(dayKcal()).isEqualTo(100.0)
    }

    @Test
    fun `CR-01 deleting the latte from the drinks diary takes only its item, Undo brings both back`() = runTest {
        val (waterId, entryId) = latteWithSugar()
        val deleted = food.deleteDrink(waterId)!!
        assertThat(food.get(entryId)!!.entry.deletedAt).isNull() // the meal with his sugar stays
        assertThat(items(entryId).keys).containsExactly("Sugar")
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayKcal()).isEqualTo(20.0)
        assertThat(food.undo(deleted)).isTrue()
        assertThat(items(entryId).keys).containsExactly("Latte", "Sugar")
        assertThat(items(entryId).getValue("Latte").kcal).isEqualTo(80.0)
        assertThat(dayMl()).isEqualTo(250)
        assertThat(food.undo(deleted)).isFalse() // idempotent
    }

    @Test
    fun `CR-01 a latte alone is still deleted whole, with its food`() = runTest {
        val out = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        food.deleteDrink(out.undo.entryId)!!
        assertThat(food.get(out.foodEntryId!!)!!.entry.deletedAt).isNotNull()
        assertThat(dayKcal()).isEqualTo(0.0)
    }

    @Test
    fun `CR-04 Keep mine on a latte deleted meanwhile brings its drinks-diary drink back too`() = runTest {
        val out = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        val entryId = out.foodEntryId!!
        val meal = food.get(entryId)!!
        food.softDelete(entryId) // deleted while his edit sheet was open
        assertThat(dayMl()).isEqualTo(0)
        val edit = EntryEdit(meal.entry.mealSlot, listOf(meal.items.single().copy(kcal = 90.0)))
        val undo = food.restoreWithEdit(entryId, edit)!!
        assertThat(food.get(entryId)!!.entry.deletedAt).isNull()
        assertThat(dayKcal()).isEqualTo(90.0)
        assertThat(dayMl()).isEqualTo(250) // the drink came back with it
        assertThat(t.db.waterEntryDao().get(out.undo.entryId)!!.deletedAt).isNull()
        assertThat(food.undo(undo)).isTrue() // its Undo deletes both again
        assertThat(dayMl()).isEqualTo(0)
    }

    @Test
    fun `CR-04 Keep mine from the old form (restoreWithDraft) brings the drink back too`() = runTest {
        val out = food.logDrink(DrinkRequest("juice", 200, "Juice")) as DrinkOutcome.Logged
        val entryId = out.foodEntryId!!
        val meal = food.get(entryId)!!
        food.softDelete(entryId)
        val undo = food.restoreWithDraft(entryId, null, meal.items)!!
        assertThat(undo).isEqualTo(UndoEvent.Logged(entryId))
        assertThat(dayMl()).isEqualTo(200)
        assertThat(dayKcal()).isEqualTo(90.0)
    }
}
