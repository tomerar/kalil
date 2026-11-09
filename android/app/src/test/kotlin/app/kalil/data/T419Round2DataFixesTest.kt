package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.CopyPlan
import app.kalil.core.food.DrinkCatalog
import app.kalil.core.food.DrinkOverride
import app.kalil.core.food.Nutrients
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.data.repo.ClaudeReplace
import app.kalil.data.repo.DrinkEdit
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.EditOutcome
import app.kalil.data.repo.EntryEdit
import app.kalil.data.repo.FoodDrinkStep
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.ReplaceOutcome
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * T419 round 2, data: a Claude meal's plain water follows its meal (CR2-01, CR2-10), drinks whose own item is gone
 * (CR2-05) or deleted before their meal (CR2-06), and pre-CR-11 back-fills across a clock change (CR2-09).
 * Clock: Sat 2026-11-07 13:00 Bangkok, no meal windows.
 */
@RunWith(AndroidJUnit4::class)
class T419Round2DataFixesTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"

    @After fun close() = t.close()

    private fun item(name: String, kcal: Double) = NewItem(name, 100.0, kcal, 1.0, 1.0, 1.0, ItemOrigin.AI)

    private fun glass(ml: Double) =
        NewItem("Glass of water", null, 0.0, 0.0, 0.0, 0.0, ItemOrigin.AI, drink = "water", ml = ml)

    private val sandwich = item("Sandwich", 350.0)

    private suspend fun import(items: List<NewItem>, fingerprint: String = "fp-1"): LogOutcome.Logged = food.log(
        LogRequest(
            FoodSource.CLAUDE,
            items,
            aiStatus = AiStatus.CONFIRMED,
            fingerprint = fingerprint,
            claudeRef = "meal-abc123",
            learn = true,
        ),
    ) as LogOutcome.Logged

    private suspend fun dayMl(day: String = today) = t.db.waterEntryDao().observeTotal(day).first()

    private suspend fun waterOf(entryId: String) =
        t.db.waterEntryDao().all().filter { it.foodEntryId == entryId && it.deletedAt == null }

    // ---- CR2-01: the meal's plain water follows the meal --------------------------------------------------------

    @Test
    fun `CR2-01 a Claude meal's water follows the meal - delete, Undo, move to another day and copy`() = runTest {
        val id = import(listOf(sandwich, glass(300.0))).entryId
        val row = t.db.waterEntryDao().all().single()
        assertThat(row.foodEntryId).isEqualTo(id) // tracked on the meal
        assertThat(row.foodItemId).isNull() // and still no 0 kcal food item (CR-19)
        assertThat(FoodDrinkStep.isMealWater(row)).isTrue()

        food.softDelete(id)
        assertThat(dayMl()).isEqualTo(0) // deleted with its meal
        food.restore(id)
        assertThat(dayMl()).isEqualTo(300) // and back with it

        val moved = food.move(listOf(id), CopyPlan.Target(LocalDate.parse("2026-11-06")))!!
        assertThat(dayMl()).isEqualTo(0)
        assertThat(dayMl("2026-11-06")).isEqualTo(300) // moved with it
        food.undo(moved)
        assertThat(dayMl()).isEqualTo(300)

        val copied = food.copy(listOf(id), CopyPlan.Target(LocalDate.parse("2026-11-08")))!!
        assertThat(dayMl("2026-11-08")).isEqualTo(300) // the copy has its own glass
        assertThat(waterOf(copied.newIds.single()).single().foodItemId).isNull()
        food.undo(copied)
        assertThat(dayMl("2026-11-08")).isEqualTo(0)
        assertThat(dayMl()).isEqualTo(300)
    }

    @Test
    fun `CR2-01 a re-share after the meal was deleted counts its water once`() = runTest {
        val first = import(listOf(sandwich, glass(300.0))).entryId
        food.softDelete(first)
        val again = import(listOf(sandwich, glass(300.0))).entryId // G9: the deleted one is no duplicate
        assertThat(again).isNotEqualTo(first)
        assertThat(dayMl()).isEqualTo(300) // not 600: the deleted meal's glass went with it
    }

    @Test
    fun `CR2-01 deleting the meal's glass in the drinks diary takes only the glass - the sandwich stays`() = runTest {
        val id = import(listOf(sandwich, glass(300.0))).entryId
        val row = t.db.waterEntryDao().all().single()
        val deleted = food.deleteDrink(row.id)!!
        assertThat(dayMl()).isEqualTo(0)
        assertThat(food.get(id)!!.entry.deletedAt).isNull()
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Sandwich")
        assertThat(food.undo(deleted)).isTrue()
        assertThat(dayMl()).isEqualTo(300)
        assertThat(t.db.waterEntryDao().get(row.id)!!.foodEntryId).isEqualTo(id) // still the meal's
    }

    @Test
    fun `CR2-01 editing the meal's glass changes only the glass - the meal never moves or changes`() = runTest {
        val id = import(listOf(sandwich, glass(300.0))).entryId
        val before = food.get(id)!!
        val row = t.db.waterEntryDao().all().single()
        val edited = food.editDrink(row.id, DrinkEdit("water", 500, "Water", java.time.LocalTime.of(9, 0)))!!
        val after = t.db.waterEntryDao().get(row.id)!!
        assertThat(after.ml).isEqualTo(500)
        assertThat(after.foodEntryId).isEqualTo(id) // still follows the meal
        val meal = food.get(id)!!
        assertThat(meal.entry.loggedAt).isEqualTo(before.entry.loggedAt) // the meal didn't move to 09:00
        assertThat(meal.items.map { it.kcal }).isEqualTo(before.items.map { it.kcal })
        food.undo(edited)
        assertThat(t.db.waterEntryDao().get(row.id)!!.ml).isEqualTo(300)

        // A glass of water he turns into a latte becomes a drink of its own, with its own food — not the meal's.
        food.editDrink(row.id, DrinkEdit("coffee_milk", 250, "Latte"))
        val latte = t.db.waterEntryDao().get(row.id)!!
        assertThat(latte.foodEntryId).isNotEqualTo(id)
        assertThat(food.get(latte.foodEntryId!!)!!.items.single().name).isEqualTo("Latte")
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Sandwich")
    }

    @Test
    fun `CR2-01 another meal's glass is never offered as his hand-logged water to link`() = runTest {
        import(listOf(sandwich, glass(300.0)))
        assertThat(food.linkableDrink("water", t.clock.millis())).isNull()
        val hand = food.logDrink(DrinkRequest("water", 250, "Water")) as DrinkOutcome.Logged
        assertThat(food.linkableDrink("water", t.clock.millis())).isEqualTo(hand.undo.entryId)
    }

    @Test
    fun `CR2-01 a glass he already logged by hand joins the meal it was linked to, and Undo gives it back`() = runTest {
        val hand = food.logDrink(DrinkRequest("water", 300, "Water")) as DrinkOutcome.Logged
        val out = import(listOf(sandwich, glass(300.0).copy(linkWaterId = hand.undo.entryId)))
        assertThat(dayMl()).isEqualTo(300) // the same glass, once
        assertThat(t.db.waterEntryDao().get(hand.undo.entryId)!!.foodEntryId).isEqualTo(out.entryId)
        food.softDelete(out.entryId)
        assertThat(dayMl()).isEqualTo(0)
        food.restore(out.entryId)
        assertThat(food.undo(out.undo)).isTrue()
        val back = t.db.waterEntryDao().get(hand.undo.entryId)!!
        assertThat(back.deletedAt).isNull() // his own glass stays
        assertThat(back.foodEntryId).isNull()
        assertThat(dayMl()).isEqualTo(300)
    }

    @Test
    fun `CR2-01 CR2-02 the rule - a meal's water never makes the meal a drink, a drink with one item is one`() {
        fun row(drink: String, entry: String?, item: String? = null) = app.kalil.data.entity.WaterEntryEntity(
            "w",
            0,
            0,
            null,
            0,
            0,
            today,
            250,
            drink,
            entry,
            item,
        )
        assertThat(FoodDrinkStep.ownFoodId(row("water", "meal"))).isNull() // a sandwich's glass
        assertThat(FoodDrinkStep.ownFoodId(row("coffee_milk", "latte"))).isEqualTo("latte") // his latte's food
        assertThat(FoodDrinkStep.ownFoodId(row("juice", "meal", "juice-item"))).isNull() // a Claude drink item
        assertThat(FoodDrinkStep.ownFoodId(row("water", null))).isNull()

        fun food(id: String, ml: Double?) = FoodItemEntity(
            id,
            0,
            0,
            null,
            "e",
            id,
            null,
            50.0,
            1.0,
            1.0,
            1.0,
            ItemOrigin.MANUAL,
            ml = ml,
        )
        assertThat(FoodDrinkStep.drinkOnly(listOf(food("latte", 250.0)))).isTrue()
        assertThat(FoodDrinkStep.drinkOnly(listOf(food("latte", 250.0), food("sandwich", null)))).isFalse()
        assertThat(FoodDrinkStep.drinkOnly(listOf(food("sandwich", null)))).isFalse()
    }

    @Test
    fun `CR2-01 plain water stays 0 kcal even when an override says otherwise - so its row is always the meal's`() {
        val caloric = DrinkOverride(per100Ml = Nutrients(10.0, 0.0, 2.5, 0.0))
        val catalog = DrinkCatalog(mapOf("water" to caloric, "tea" to caloric))
        assertThat(catalog.foodItem("water", 250.0, "Water")).isNull()
        assertThat(catalog.foodItem("tea", 250.0, "Tea")).isNotNull() // other drinks keep his values
    }

    // ---- CR2-10: a correction that changes the water ------------------------------------------------------------

    private suspend fun replace(id: String, items: List<NewItem>) = food.replaceClaude(
        ClaudeReplace(id, food.get(id)!!.entry.updatedAt, items, "fp-2"),
    ) as ReplaceOutcome.Replaced

    @Test
    fun `CR2-10 a correction with a bigger glass updates the meal's water - never counted twice, Undo puts it back`() =
        runTest {
            val id = import(listOf(sandwich, glass(300.0))).entryId
            val replaced = replace(id, listOf(sandwich, glass(500.0)))
            assertThat(dayMl()).isEqualTo(500)
            assertThat(waterOf(id).map { it.ml }).containsExactly(500)
            assertThat(food.undo(replaced.undo)).isTrue()
            assertThat(dayMl()).isEqualTo(300)
            assertThat(food.undo(replaced.undo)).isFalse() // a second Undo changes nothing
            assertThat(dayMl()).isEqualTo(300)
        }

    @Test
    fun `CR2-10 a correction of the water only keeps the sandwich and changes just the glass`() = runTest {
        val id = import(listOf(sandwich, glass(300.0))).entryId
        val replaced = replace(id, listOf(glass(500.0)))
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Sandwich")
        assertThat(dayMl()).isEqualTo(500)
        food.undo(replaced.undo)
        assertThat(dayMl()).isEqualTo(300)
        assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Sandwich")
    }

    @Test
    fun `CR2-10 a correction with the same glass or none leaves the meal's water as it is`() = runTest {
        val id = import(listOf(sandwich, glass(300.0))).entryId
        val row = t.db.waterEntryDao().all().single()
        replace(id, listOf(item("Sandwich", 300.0), glass(300.0)))
        replace(id, listOf(item("Sandwich", 320.0)))
        assertThat(waterOf(id).map { it.id }).containsExactly(row.id)
        assertThat(dayMl()).isEqualTo(300)
    }

    // ---- CR2-05: the drink's own item is already gone -----------------------------------------------------------

    /** A latte from the drinks diary whose food he turned into a sandwich (he removed the latte item). */
    private suspend fun latteNowSandwich(): Pair<String, String> {
        val latte = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        val meal = food.get(latte.foodEntryId!!)!!
        val sandwichRow = FoodItemEntity(
            "sandwich",
            t.clock.millis(),
            0,
            null,
            meal.entry.id,
            "Sandwich",
            150.0,
            350.0,
            15.0,
            40.0,
            12.0,
            ItemOrigin.MANUAL,
        )
        food.save(meal.entry, listOf(sandwichRow))
        return latte.undo.entryId to meal.entry.id
    }

    @Test
    fun `CR2-05 deleting a drink whose own item he removed keeps his sandwich - only the drink goes`() = runTest {
        val (drink, sandwichMeal) = latteNowSandwich()
        val deleted = food.deleteDrink(drink)!!
        assertThat(food.get(sandwichMeal)!!.entry.deletedAt).isNull()
        assertThat(food.get(sandwichMeal)!!.items.map { it.name }).containsExactly("Sandwich")
        assertThat(t.db.waterEntryDao().get(drink)!!.deletedAt).isNotNull()
        assertThat(food.undo(deleted)).isTrue()
        assertThat(t.db.waterEntryDao().get(drink)!!.deletedAt).isNull()
        assertThat(food.get(sandwichMeal)!!.items.map { it.name }).containsExactly("Sandwich")
    }

    @Test
    fun `CR2-05 editing that drink never touches the sandwich - the drink gets a food of its own`() = runTest {
        val (drink, sandwichMeal) = latteNowSandwich()
        val edited = food.editDrink(drink, DrinkEdit("coffee_milk", 300, "Latte"))!!
        assertThat(food.get(sandwichMeal)!!.items.map { it.name }).containsExactly("Sandwich")
        val row = t.db.waterEntryDao().get(drink)!!
        assertThat(row.foodEntryId).isNotEqualTo(sandwichMeal)
        assertThat(food.get(row.foodEntryId!!)!!.items.single().ml).isEqualTo(300.0)
        food.undo(edited)
        assertThat(t.db.waterEntryDao().get(drink)!!.ml).isEqualTo(250)
        assertThat(food.get(sandwichMeal)!!.entry.deletedAt).isNull()

        // Made a black coffee (no calories): the sandwich still stays.
        food.editDrink(drink, DrinkEdit("coffee", 200, "Coffee"))
        assertThat(food.get(sandwichMeal)!!.entry.deletedAt).isNull()
        assertThat(food.get(sandwichMeal)!!.items.map { it.name }).containsExactly("Sandwich")
    }

    // ---- CR2-06: a drink deleted before its meal ----------------------------------------------------------------

    @Test
    fun `CR2-06 a Claude latte deleted before its meal - restoring the drink brings its meal and item back`() =
        runTest {
            val latte = NewItem("Latte", null, 120.0, 6.0, 9.0, 6.0, ItemOrigin.AI, drink = "coffee_milk", ml = 250.0)
            val id = import(listOf(item("Toast", 200.0), latte)).entryId
            val row = t.db.waterEntryDao().all().single { it.foodItemId != null }
            food.deleteDrink(row.id)
            assertThat(food.get(id)!!.items.map { it.name }).containsExactly("Toast")
            t.advance(60_000)
            food.softDelete(id)
            assertThat(food.restoreDrink(row.id)).isTrue()
            val back = food.get(id)!!
            assertThat(back.entry.deletedAt).isNull() // its meal first
            assertThat(back.items.map { it.name }).containsExactly("Toast", "Latte")
            assertThat(t.db.waterEntryDao().get(row.id)!!.deletedAt).isNull()
            assertThat(back.counts).isTrue()
        }

    @Test
    fun `CR2-06 a drinks-diary latte with a muffin - drink, then food deleted - restoring the drink revives both`() =
        runTest {
            val latte = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
            val meal = food.get(latte.foodEntryId!!)!!
            val muffin = FoodItemEntity(
                "muffin",
                t.clock.millis() + 1,
                0,
                null,
                meal.entry.id,
                "Muffin",
                90.0,
                300.0,
                5.0,
                40.0,
                12.0,
                ItemOrigin.MANUAL,
            )
            food.save(meal.entry, meal.items + muffin)
            food.deleteDrink(latte.undo.entryId) // CR-01: only the latte and its item
            t.advance(60_000)
            food.softDelete(meal.entry.id)
            assertThat(food.restoreDrink(latte.undo.entryId)).isTrue()
            val back = food.get(meal.entry.id)!!
            assertThat(back.entry.deletedAt).isNull()
            assertThat(back.items.filter { it.deletedAt == null }.map { it.name }).containsExactly("Latte", "Muffin")
            assertThat(t.db.waterEntryDao().get(latte.undo.entryId)!!.deletedAt).isNull()
        }

    // ---- CR2-09: a pre-CR-11 back-fill across a clock change ----------------------------------------------------

    @Test
    fun `CR2-09 a back-fill written before CR-11 (today's offset) is still a back-fill - an edit never flags it`() =
        runTest {
            t.moveTo(ZoneId.of("Europe/London")) // today GMT (+0); 20 Oct was BST (+1)
            // As 1.3 / early 1.4 wrote it: noon of 20 Oct with TODAY's offset (+0) — 12:00 local by its own offset.
            val at = Instant.parse("2026-10-20T12:00:00Z").toEpochMilli()
            val entry = FoodEntryEntity(
                "old-backfill",
                at,
                at,
                null,
                at,
                0,
                "2026-10-20",
                MealSlot.OTHER,
                FoodSource.MANUAL,
            )
            val soup =
                FoodItemEntity("soup", at, at, null, entry.id, "Soup", 300.0, 150.0, 5.0, 20.0, 4.0, ItemOrigin.MANUAL)
            // Only breakfast and dinner windows: a real 12:00 meal would be off-schedule (a check-in).
            t.db.mealWindowDao().upsertAll(
                listOf(
                    app.kalil.data.entity.MealWindowEntity("b", 1, 1, null, "B", MealSlot.BREAKFAST, 7 * 60, 9 * 60),
                    app.kalil.data.entity.MealWindowEntity("d", 1, 1, null, "D", MealSlot.DINNER, 19 * 60, 21 * 60),
                ),
            )
            food.save(entry, listOf(soup))
            val e = food.get(entry.id)!!
            val out = food.saveIfUnchanged(
                entry.id,
                e.entry.updatedAt,
                EntryEdit(slot = MealSlot.DINNER, items = e.items, day = null, time = null, note = null),
            )
            assertThat(out).isInstanceOf(EditOutcome.Saved::class.java)
            assertThat(food.get(entry.id)!!.entry.offSchedule).isFalse() // no check-in for a forgotten soup
        }
}
