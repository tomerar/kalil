package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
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
 * F1-32 (H3-7): Add food restored after a process death with the id its last "+" already used (the write landed, the
 * new id was not saved yet). The next "+" is a new item: it is logged and reaches the tray — never dropped as
 * „already saved“.
 */
@RunWith(AndroidJUnit4::class)
class F132AlreadySavedNextTapTest {
    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val watch = CoroutineScope(Dispatchers.Unconfined)

    @After fun close() {
        watch.cancel()
        t.close()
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
    fun `F132 the next plus after a restore with a used id logs a new item`() {
        val rice = runBlocking {
            library.saveFood(
                MyFoodDraft(FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 3.0, 28.0, 0.3))),
            )!!.id
        }
        // The "+" before the process death: written under the id the saved state still holds.
        val used = "used-entry-id"
        runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Apple", 100.0, 52.0, 0.3, 14.0, 0.2, ItemOrigin.MANUAL)),
                    MealSlot.LUNCH,
                    entryId = used,
                ),
            )
        }
        val vm = app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name, "new_entry_id" to used)),
            library,
            UndoEvents(),
            food,
            t,
            bank = emptyList(),
        )
        watch.launch { vm.flow.tray.collect {} }

        vm.log(rice)

        until("rice logged ${vm.flow.tray.value}") { vm.flow.tray.value.items.map { it.name } == listOf("Rice") }
        val live = runBlocking { t.db.foodEntryDao().all() }.filter { it.deletedAt == null }
        assertThat(live).hasSize(2)
    }
}
