package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.testAddFood
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-22 (H2-7): „כמו אתמול“ was read when Add food opened. Tapped after the day start (04:00) with the sheet still
 * open, it never copies the day before yesterday onto yesterday — the row is read again for the new day.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F122RepeatYesterdayDayTest {
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    @Test
    fun `F1-22 Same as yesterday tapped after 04-00 copies nothing onto the old today`() {
        real {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Rice", 180.0, 234.0, 4.0, 50.0, 1.0, ItemOrigin.MANUAL)),
                    MealSlot.LUNCH,
                    day = "2026-11-06",
                ),
            )
        }
        val vm = testAddFood(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)), library, undo, food, t)
        real { vm.state.first { it.repeat != null } }
        t.advance(16 * 3_600_000L) // 2026-11-08 05:00: a new logical day, the sheet still open

        vm.repeatYesterday()
        real { vm.state.first { it.repeat == null } } // read again: yesterday (the 7th) had no lunch
        assertThat(real { food.observeDay("2026-11-07").first() }).isEmpty()
    }
}
