package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * 011 review R8, R15 (FR-H31 "one tap per item", D-94): the add flow's "+" on a closed day waits for the ask, and its
 * „פתח והוסף“ adds the item to the tray and gives the next item its own id; a second "+" tapped while the first is
 * saving is logged too.
 */
@RunWith(AndroidJUnit4::class)
class R8R15AddFlowTest {
    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, changes = food.changes)

    @After fun close() = t.close()

    private fun saveFood(name: String, kcal: Double): String = runBlocking {
        library.saveFood(
            MyFoodDraft(FoodDefinition(name, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))),
        )!!.id
    }

    private fun vm() = app.kalil.data.testAddFood(
        SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
        library,
        UndoEvents(),
        food,
        t,
        bank = emptyList(),
    )

    private fun liveNames() = runBlocking {
        t.db.foodItemDao().all().filter { it.deletedAt == null }.map { it.name }.sorted()
    }

    private fun until(check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (runCatching(check).getOrDefault(false)) return
            check(System.currentTimeMillis() < end) { "condition still false after 10000 ms: ${liveNames()}" }
            Thread.sleep(20)
        }
    }

    @Test
    fun `R8 Reopen and add from the flow adds the item to the tray - the next item is logged under its own id`() {
        val yogurt = saveFood("Yogurt", 60.0)
        val bread = saveFood("Bread", 250.0)
        runBlocking { days.setState("2026-11-07", DayStateKind.COMPLETE) }
        val vm = vm()
        vm.log(yogurt)
        until { food.changes.dayLockAsks.ask.value != null }
        assertThat(liveNames()).isEmpty()
        runBlocking {
            val ask = food.changes.dayLockAsks.take()!!
            days.reopen(ask.day)
            ask.then()
        }
        until { liveNames() == listOf("Yogurt") }
        until { vm.logged.value == 1 } // the flow (tray, next id, cleared search) follows the ask's write
        vm.log(bread)
        until { liveNames() == listOf("Bread", "Yogurt") } // never the yogurt's outcome again (SM-F-05)
    }

    @Test
    fun `R15 a second plus tapped while the first saves is logged too - one tap per item`() {
        val yogurt = saveFood("Yogurt", 60.0)
        val bread = saveFood("Bread", 250.0)
        val vm = vm()
        vm.log(yogurt)
        vm.log(bread) // before the yogurt's write ended
        until { liveNames() == listOf("Bread", "Yogurt") }
        until { vm.logged.value == 2 } // both "+" finished
        vm.log(bread) // a double tap of the same "+" while it saves is still one
        vm.log(bread)
        until { liveNames().size >= 3 }
        Thread.sleep(200)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertThat(liveNames()).hasSize(3)
    }
}
