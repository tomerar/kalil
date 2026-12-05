package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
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
 * F1-06 (H2-2): Confirm on the photo review of a closed day asks („היום סגור. לפתוח ולהוסיף?“) and leaves "saving" —
 * the screen still works after „ביטול“ — and the ask is this screen's own: after „פתח והוסף“ the review is done.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F106ReviewClosedDayTest {
    private val t = TestDb() // Sat 2026-11-07 13:00
    private val food = FoodRepository(t.db, t.dayClock)
    private val days = DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes)
    private val asks = food.changes.dayLockAsks

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    @Test
    fun `F1-06 Confirm on a closed day - not stuck saving, Cancel keeps the review, Reopen and add finishes it`() {
        val id = real {
            food.log(
                FoodSource.PHOTO,
                listOf(NewItem("Rice", 150.0, 195.0, 4.0, 42.0, 0.5, ItemOrigin.AI, 0.4)),
                aiStatus = AiStatus.PROPOSED,
            )
        }
        real { days.setState("2026-11-07", DayStateKind.COMPLETE) }
        val vm = ReviewProposalViewModel(SavedStateHandle(mapOf("entryId" to id)), food, UndoEvents())
        real { vm.state.first { it.items.isNotEmpty() } }

        vm.confirm("Oil")
        real { asks.ask.first { it != null } }
        real { vm.state.first { !it.saving } } // the screen is not dead
        asks.cancel()
        assertThat(real { food.get(id) }!!.entry.aiStatus).isEqualTo(AiStatus.PROPOSED)

        vm.confirm("Oil") // he tries again
        real { asks.ask.first { it != null } }
        real { vm.state.first { !it.saving } } // its ask is in place
        val ask = asks.take()!!
        real {
            days.reopen(ask.day)
            ask.then()
        }
        real { vm.state.first { it.done } }
        assertThat(real { food.get(id) }!!.entry.aiStatus).isEqualTo(AiStatus.CONFIRMED)
    }
}
