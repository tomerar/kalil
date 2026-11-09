package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.DrinkOverride
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DrinkEdit
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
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
 * T414b/T414c (G13, B4, L7, L11): one FoodRepository function owns both sides of a drink — the water row and, for a
 * caloric drink, its linked food entry — in one transaction; delete and Undo from either side move both.
 */
@RunWith(AndroidJUnit4::class)
class DrinkLinkTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"

    @After fun close() = t.close()

    private suspend fun log(drink: String, ml: Int, name: String = drink, id: String? = null, day: String? = null) =
        food.logDrink(
            if (id == null) DrinkRequest(drink, ml, name, day = day) else DrinkRequest(drink, ml, name, id, day),
        ) as DrinkOutcome.Logged

    private suspend fun water(id: String) = t.db.waterEntryDao().get(id)!!

    private suspend fun dayKcal(day: String = today) = food.observeDay(day).first().sumOf { it.kcal }

    private suspend fun dayMl(day: String = today) = t.db.waterEntryDao().observeTotal(day).first()

    @Test
    fun `F26_G2 T414b coffee with milk adds 250 ml and its calories, delete takes both, Undo brings both`() = runTest {
        val out = log("coffee_milk", 250, "Coffee with milk")
        assertThat(dayMl()).isEqualTo(250)
        assertThat(dayKcal()).isWithin(1e-6).of(100.0) // G12: 40 kcal / 100 ml
        val linked = food.get(out.foodEntryId!!)!!
        assertThat(water(out.undo.entryId).foodEntryId).isEqualTo(linked.entry.id)
        assertThat(linked.items.single().name).isEqualTo("Coffee with milk")
        assertThat(linked.items.single().ml).isEqualTo(250.0)
        assertThat(linked.items.single().unit).isEqualTo("ml")
        assertThat(linked.entry.mealSlot).isEqualTo(MealSlot.SNACK) // outside every meal window (G13)

        val deleted = food.deleteDrink(out.undo.entryId)!!
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayKcal()).isEqualTo(0.0) // its calories disappear too
        assertThat(water(out.undo.entryId).deletedAt).isEqualTo(food.get(linked.entry.id)!!.entry.deletedAt)

        assertThat(food.undo(deleted)).isTrue()
        assertThat(dayMl()).isEqualTo(250)
        assertThat(dayKcal()).isWithin(1e-6).of(100.0)
        assertThat(food.undo(deleted)).isFalse() // idempotent
    }

    @Test
    fun `T414b G13 deleting the linked food from Today removes the drink too, Undo restores both`() = runTest {
        val out = log("juice", 200)
        assertThat(food.softDelete(out.foodEntryId!!)).isTrue()
        assertThat(dayMl()).isEqualTo(0) // the drink went with its food
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(food.undo(UndoEvent.Deleted(out.foodEntryId!!))).isTrue()
        assertThat(dayMl()).isEqualTo(200)
        assertThat(dayKcal()).isWithin(1e-6).of(90.0)
    }

    @Test
    fun `T414b G13 a batch delete of the linked food takes the drink, its Undo brings it back`() = runTest {
        val out = log("beer", 330)
        val batch = food.softDeleteMany(listOf(out.foodEntryId!!))!!
        assertThat(dayMl()).isEqualTo(0)
        food.undo(batch)
        assertThat(dayMl()).isEqualTo(330)
    }

    @Test
    fun `T414b Undo of a logged latte removes the drink and its food`() = runTest {
        val out = log("coffee_milk", 250)
        assertThat(food.undo(out.undo)).isTrue()
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(food.undo(out.undo)).isFalse()
    }

    @Test
    fun `T414b water, tea and coffee log no food entry`() = runTest {
        listOf("water", "tea", "coffee", "diet_soda", "sparkling").forEach {
            assertThat(log(it, 200).foodEntryId).isNull()
        }
        assertThat(food.observeDay(today).first()).isEmpty()
        assertThat(dayMl()).isEqualTo(1000)
        assertThat(t.db.waterEntryDao().all().map { it.drink }.toSet())
            .containsExactly("water", "tea", "coffee", "diet_soda", "sparkling")
    }

    @Test
    fun `T414b G12 his drink values win over the catalog`() = runTest {
        val mine = DrinkCatalog(mapOf("other" to DrinkOverride(per100Ml = Nutrients(30.0, 0.0, 7.5, 0.0))))
        val out = food.logDrink(DrinkRequest("other", 200, "Kombucha", catalog = mine)) as DrinkOutcome.Logged
        assertThat(food.get(out.foodEntryId!!)!!.kcal).isWithin(1e-6).of(60.0)
    }

    @Test
    fun `T414e B7 a drink with the same id is logged once`() = runTest {
        log("milk", 250, id = "fire-1")
        assertThat(food.logDrink(DrinkRequest("milk", 250, "Milk", "fire-1"))).isEqualTo(DrinkOutcome.AlreadySaved)
        assertThat(dayMl()).isEqualTo(250)
        assertThat(food.observeDay(today).first()).hasSize(1)
    }

    @Test
    fun `T414c G13 a latte edited to water drops its food, Undo brings the latte and its calories back`() = runTest {
        val out = log("coffee_milk", 250)
        val edit = food.editDrink(out.undo.entryId, DrinkEdit("water", 300, "Water"))!!
        assertThat(dayMl()).isEqualTo(300)
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(water(out.undo.entryId).foodEntryId).isNull()
        assertThat(water(out.undo.entryId).deletedAt).isNull() // the drink stays when only its food goes

        assertThat(food.undo(edit)).isTrue()
        assertThat(water(out.undo.entryId).drink).isEqualTo("coffee_milk")
        assertThat(water(out.undo.entryId).foodEntryId).isEqualTo(out.foodEntryId)
        assertThat(dayMl()).isEqualTo(250)
        assertThat(dayKcal()).isWithin(1e-6).of(100.0)
    }

    @Test
    fun `T414c water edited to juice creates its food, Undo removes it again`() = runTest {
        val out = log("water", 250)
        val edit = food.editDrink(out.undo.entryId, DrinkEdit("juice", 200, "Juice"))!!
        assertThat(edit.createdFoodId).isNotNull()
        assertThat(dayKcal()).isWithin(1e-6).of(90.0)
        assertThat(food.undo(edit)).isTrue()
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(dayMl()).isEqualTo(250)
        assertThat(water(out.undo.entryId).deletedAt).isNull()
    }

    @Test
    fun `F26_M1 T414c a new amount rescales the calories, a new time moves the drink and its food`() = runTest {
        val out = log("milk", 250)
        food.editDrink(out.undo.entryId, DrinkEdit("milk", 500, "Milk", LocalTime.of(9, 30)))!!
        assertThat(dayKcal()).isWithin(1e-6).of(300.0)
        val w = water(out.undo.entryId)
        val f = food.get(out.foodEntryId!!)!!
        assertThat(f.items).hasSize(1)
        assertThat(f.entry.loggedAt).isEqualTo(w.loggedAt)
        assertThat(app.kalil.core.logicalday.LogicalDay.minuteOfDay(w.loggedAt, w.tzOffsetMin)).isEqualTo(9 * 60 + 30)
    }

    @Test
    fun `F26_M1 T414b G13 moving the linked food to yesterday moves the drink with it`() = runTest {
        val out = log("soda", 330)
        food.move(
            listOf(out.foodEntryId!!),
            app.kalil.core.food.CopyPlan.Target(java.time.LocalDate.parse("2026-11-06")),
        )
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayMl("2026-11-06")).isEqualTo(330)
    }

    @Test
    fun `F26_R1 T414c past days - a drink added to an earlier day lands on that day`() = runTest {
        log("water", 500, day = "2026-11-05")
        assertThat(dayMl("2026-11-05")).isEqualTo(500)
        assertThat(dayMl()).isEqualTo(0)
    }

    @Test
    fun `F26_G2 coffee with milk 200 ml - fluids +200 and an 80 kcal linked food, delete takes both, Undo both`() =
        runTest {
            val out = log("coffee_milk", 200, "Coffee with milk")
            assertThat(dayMl()).isEqualTo(200)
            val linked = food.get(out.foodEntryId!!)!!
            assertThat(linked.kcal).isWithin(1e-9).of(80.0) // G12: 40 kcal / 100 ml
            assertThat(water(out.undo.entryId).foodEntryId).isEqualTo(linked.entry.id)
            val deleted = food.deleteDrink(out.undo.entryId)!!
            assertThat(dayMl()).isEqualTo(0)
            assertThat(dayKcal()).isEqualTo(0.0)
            assertThat(food.undo(deleted)).isTrue()
            assertThat(dayMl()).isEqualTo(200)
            assertThat(dayKcal()).isWithin(1e-9).of(80.0)
        }

    @Test
    fun `F26_R1 yesterday - a drink added and then edited there changes yesterday's totals only`() = runTest {
        log("water", 500, "Water") // today
        val y = log("juice", 200, "Juice", day = "2026-11-06")
        assertThat(dayMl("2026-11-06")).isEqualTo(200)
        assertThat(dayKcal("2026-11-06")).isWithin(1e-9).of(90.0)
        val undo = food.editDrink(y.undo.entryId, DrinkEdit("juice", 300, "Juice"))!!
        assertThat(water(y.undo.entryId).logicalDay).isEqualTo("2026-11-06") // stays on its day
        assertThat(dayMl("2026-11-06")).isEqualTo(300)
        assertThat(dayKcal("2026-11-06")).isWithin(1e-9).of(135.0)
        assertThat(dayMl()).isEqualTo(500) // today untouched
        assertThat(dayKcal()).isEqualTo(0.0)
        assertThat(food.undo(undo)).isTrue()
        assertThat(dayMl("2026-11-06")).isEqualTo(200)
        assertThat(dayKcal("2026-11-06")).isWithin(1e-9).of(90.0)
    }

    @Test
    fun `T414b L11 the same drink within a few minutes is a possible duplicate`() = runTest {
        log("coffee", 200)
        assertThat(food.possibleDuplicateDrink("coffee")).isTrue()
        assertThat(food.possibleDuplicateDrink("tea")).isFalse()
        t.advance(4 * 60_000L)
        assertThat(food.possibleDuplicateDrink("coffee")).isFalse()
    }
}
