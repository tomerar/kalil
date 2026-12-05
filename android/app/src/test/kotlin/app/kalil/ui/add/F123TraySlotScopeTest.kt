package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * F1-23 (H3-3, ux §13.1 „changing it re-scopes the flow“, §13.4): the meal picker changed mid-flow — the tray then
 * speaks for the new meal: its line, its items, its ✓/×N marks and the meal's whole total are the new meal's; what was
 * added to the first meal stays saved and comes back when he picks that meal again.
 */
@RunWith(AndroidJUnit4::class)
class F123TraySlotScopeTest {
    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val watch = CoroutineScope(Dispatchers.Unconfined)

    @After fun close() {
        watch.cancel()
        t.close()
    }

    private fun saveFood(name: String, kcal: Double): String = runBlocking {
        library.saveFood(
            MyFoodDraft(FoodDefinition(name, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))),
        )!!.id
    }

    private fun until(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (runCatching(check).getOrDefault(false)) return
            check(System.currentTimeMillis() < end) { "condition still false after 10000 ms: $what" }
            Thread.sleep(20)
        }
    }

    @Test
    fun `F1-23 after the meal changes the tray shows only the new meal's items and total`() {
        val apple = saveFood("Apple", 52.0)
        val rice = saveFood("Rice", 130.0)
        val vm = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            library,
            UndoEvents(),
            food,
            t,
            bank = emptyList(),
        )
        watch.launch { vm.flow.tray.collect {} }
        val tray = vm.flow.tray

        vm.log(apple)
        until("lunch tray ${tray.value}") {
            tray.value.items.map { it.name } == listOf("Apple") && tray.value.slot == MealSlot.LUNCH
        }

        vm.onSlot(MealSlot.DINNER)
        until("empty dinner tray ${tray.value}") { tray.value.summary == null && tray.value.times.isEmpty() }

        vm.log(rice)
        until("dinner tray ${tray.value}") {
            tray.value.items.map { it.name } == listOf("Rice") &&
                tray.value.slot == MealSlot.DINNER &&
                tray.value.mealKcal == 130
        }
        assertThat(tray.value.summary!!.count).isEqualTo(1)

        vm.onSlot(MealSlot.LUNCH) // the lunch add is still saved and still this flow's
        until("lunch again ${tray.value}") {
            tray.value.items.map { it.name } == listOf("Apple") && tray.value.slot == MealSlot.LUNCH
        }
    }
}
