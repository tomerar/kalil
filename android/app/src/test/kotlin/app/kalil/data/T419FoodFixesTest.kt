package app.kalil.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.repo.ClaudeReplace
import app.kalil.data.repo.DrinkOutcome
import app.kalil.data.repo.DrinkRequest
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
import java.time.ZoneId

/** T419 fixes A: Claude Replace (CR-05, CR-06, CR-14), back-filled days (CR-11) and plain water (CR-19). */
@RunWith(AndroidJUnit4::class)
class T419FoodFixesTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok, no meal windows
    private val food = FoodRepository(t.db, t.dayClock)
    private val today = "2026-11-07"

    @After fun close() = t.close()

    private fun item(name: String, kcal: Double) = NewItem(name, 100.0, kcal, 1.0, 1.0, 1.0, ItemOrigin.AI)

    private val glassOfWater = NewItem(
        "Glass of water",
        null,
        0.0,
        0.0,
        0.0,
        0.0,
        ItemOrigin.AI,
        drink = "water",
        ml = 300.0,
    )

    private suspend fun import(items: List<NewItem>, note: String? = null): String = (
        food.log(
            LogRequest(
                FoodSource.CLAUDE,
                items,
                aiStatus = AiStatus.CONFIRMED,
                note = note,
                fingerprint = "fp-1",
                claudeRef = "meal-abc123",
                learn = true,
            ),
        ) as LogOutcome.Logged
    ).entryId

    private suspend fun replace(id: String, items: List<NewItem>, note: String? = null) = food.replaceClaude(
        ClaudeReplace(id, food.get(id)!!.entry.updatedAt, items, "fp-2", note = note),
    ) as ReplaceOutcome.Replaced

    private suspend fun dayMl(day: String = today) = t.db.waterEntryDao().observeTotal(day).first()

    private suspend fun liveLibrary(name: String) =
        t.db.libraryFoodDao().all().filter { it.deletedAt == null && it.name == name }

    @Test
    fun `CR-05 a Replace never links his hand-logged drink (its Undo couldn't unlink it)`() = runTest {
        val hand = food.logDrink(DrinkRequest("coffee_milk", 250, "Latte")) as DrinkOutcome.Logged
        val id = import(listOf(item("Toast", 200.0)))
        val latte = NewItem("Latte", null, 120.0, 6.0, 9.0, 6.0, ItemOrigin.AI, drink = "coffee_milk", ml = 250.0)
        replace(id, listOf(item("Toast", 200.0), latte.copy(linkWaterId = hand.undo.entryId)))
        val row = t.db.waterEntryDao().get(hand.undo.entryId)!!
        assertThat(row.foodItemId).isNull() // still his own drink
        assertThat(row.foodEntryId).isEqualTo(hand.foodEntryId)
        assertThat(food.get(hand.foodEntryId!!)!!.entry.deletedAt).isNull() // its calories still count once
    }

    @Test
    fun `CR-06 Replace keeps the library row of a name that stays - favorite, id and use count`() = runTest {
        val id = import(listOf(item("Rice", 260.0)))
        val rice = liveLibrary("Rice").single()
        t.db.libraryFoodDao().upsert(rice.copy(favorite = true, lastQty = 2.0))
        val replaced = replace(id, listOf(item("Rice", 200.0)))
        val after = liveLibrary("Rice").single()
        assertThat(after.id).isEqualTo(rice.id)
        assertThat(after.favorite).isTrue()
        assertThat(after.lastQty).isEqualTo(2.0)
        assertThat(after.useCount).isEqualTo(rice.useCount)
        assertThat(after.kcalPerServing).isEqualTo(200.0) // the correction's values are learned
        assertThat(food.undo(replaced.undo)).isTrue()
        val back = liveLibrary("Rice").single()
        assertThat(back.id).isEqualTo(rice.id)
        assertThat(back.favorite).isTrue()
        assertThat(back.useCount).isEqualTo(rice.useCount)
    }

    @Test
    fun `CR-06 a name the correction drops is still forgotten`() = runTest {
        val id = import(listOf(item("Rice", 260.0)))
        replace(id, listOf(item("Quinoa", 220.0)))
        assertThat(liveLibrary("Rice")).isEmpty()
        assertThat(liveLibrary("Quinoa")).hasSize(1)
    }

    @Test
    fun `CR-14 a correction without a note keeps the meal's note`() = runTest {
        val id = import(listOf(item("Rice", 260.0)), note = "Claude assumed a spoon of oil")
        replace(id, listOf(item("Rice", 200.0)), note = null)
        assertThat(food.get(id)!!.entry.note).isEqualTo("Claude assumed a spoon of oil")
        replace(id, listOf(item("Rice", 180.0)), note = "No oil after all")
        assertThat(food.get(id)!!.entry.note).isEqualTo("No oil after all")
    }

    @Test
    fun `CR-11 a meal back-filled across a clock change sits at noon of that day, with that day's offset`() = runTest {
        t.moveTo(ZoneId.of("Europe/London")) // 7 Nov: GMT (+0); 20 Oct: BST (+1)
        val id = food.log(FoodSource.MANUAL, listOf(item("Soup", 150.0)), day = "2026-10-20")
        val e = food.get(id)!!.entry
        assertThat(e.loggedAt).isEqualTo(Instant.parse("2026-10-20T11:00:00Z").toEpochMilli()) // 12:00 BST
        assertThat(e.tzOffsetMin).isEqualTo(60)
        assertThat(e.logicalDay).isEqualTo("2026-10-20")
        val drink = food.logDrink(DrinkRequest("water", 250, "Water", day = "2026-10-20")) as DrinkOutcome.Logged
        val w = t.db.waterEntryDao().get(drink.undo.entryId)!!
        assertThat(w.loggedAt).isEqualTo(Instant.parse("2026-10-20T11:00:00Z").toEpochMilli())
        assertThat(w.tzOffsetMin).isEqualTo(60)
    }

    @Test
    fun `CR-19 water in a mixed Claude meal is a drinks-diary row only, not a 0 kcal food item`() = runTest {
        val out = food.log(
            LogRequest(FoodSource.CLAUDE, listOf(item("Sandwich", 350.0), glassOfWater), learn = true),
        ) as LogOutcome.Logged
        assertThat(food.get(out.entryId)!!.items.map { it.name }).containsExactly("Sandwich")
        assertThat(dayMl()).isEqualTo(300)
        val water = t.db.waterEntryDao().all().single()
        assertThat(water.drink).isEqualTo("water")
        assertThat(water.foodItemId).isNull()
        assertThat(t.db.libraryFoodDao().all().map { it.name }).containsExactly("Sandwich")
        assertThat(food.undo(out.undo)).isTrue() // its Undo takes the water too
        assertThat(dayMl()).isEqualTo(0)
        assertThat(food.observeDay(today).first()).isEmpty()
    }
}
