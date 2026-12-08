package app.kalil.ui.daylock

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.DayLockAsks
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.library.MyFoodEditViewModel
import app.kalil.ui.today.TodayRig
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * F1-20 (H2-5, D-94): a screen whose save met a closed day learns what „פתח והוסף“ did — the edit sheet, the manual
 * form and the label form close with their Undo, a move/copy offers its Undo — never a save that lands while the
 * screen still waits (and a second Save then meets its own write as „the meal changed“ or a name clash).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F120RerunResultTest {
    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val t get() = rig.t
    private val food: FoodRepository get() = rig.food
    private val undo = UndoEvents()
    private val today = "2026-11-07"

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        rig.close() // BUG-156: its view models stop before Main is reset
        Dispatchers.resetMain()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private val asks: DayLockAsks get() = food.changes.dayLockAsks
    private val days by lazy { DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes) }

    private fun closeToday() = real { days.setState(today, DayStateKind.COMPLETE) }

    /** „פתח והוסף“ on the ask the screen left ([write]: the screen's save, finished — its own ask in place). */
    private fun reopenAndAdd(write: kotlinx.coroutines.Job) {
        real { write.join() }
        real { asks.ask.first { it != null } }
        val ask = asks.take()!!
        real {
            days.reopen(ask.day)
            ask.then()
        }
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F1-20 the edit sheet saved after Reopen and add closes with its Undo`() {
        val id = real { food.log(FoodSource.MANUAL, listOf(rice)) }
        closeToday()
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, undo, t.dayClock)
        real { vm.state.first { it.form != null } }
        "lunch".forEach { c -> vm.onNote(vm.state.value.form!!.note + c) }
        reopenAndAdd(vm.save())
        real { vm.state.first { it.done } }
        assertThat(vm.state.value.conflict).isFalse()
        assertThat(real { food.get(id) }!!.entry.note).isEqualTo("lunch")
        assertThat(undo.flow.replayCache).isNotEmpty()
    }

    @Test
    fun `F1-20 the manual form saved after Reopen and add closes with its Undo`() {
        closeToday()
        val vm = ManualEntryViewModel(SavedStateHandle(), food, rig.library, undo)
        vm.onItem(0, ItemForm(name = "Soup", grams = "300", kcal = "210", protein = "9", carbs = "30", fat = "5"))
        reopenAndAdd(vm.save())
        real { vm.state.first { it.done } }
        assertThat(undo.flow.replayCache).isNotEmpty()
        assertThat(real { t.db.foodEntryDao().all() }.count { it.deletedAt == null }).isEqualTo(1)
    }

    @Test
    fun `F1-20 the label form logs after Reopen and add and closes`() {
        closeToday()
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("barcode" to "729", "slot" to "SNACK")), rig.library, undo)
        vm.edit { copy(name = "Bar", kcal = "200", per100 = false, servingGrams = "40", eatenGrams = "40") }
        reopenAndAdd(vm.save())
        real { vm.state.first { it.done } }
        assertThat(vm.state.value.logged).isTrue()
        assertThat(real { t.db.foodEntryDao().all() }.count { it.deletedAt == null }).isEqualTo(1)
    }

    @Test
    fun `F1-20 a copy onto a closed day offers its Undo after Reopen and add`() {
        val id = real { food.log(FoodSource.MANUAL, listOf(rice), day = "2026-11-06") }
        closeToday()
        reopenAndAdd(
            rig.vm.moveCopy(listOf(id), copy = true, days = listOf(LocalDate.parse(today)), slot = MealSlot.DINNER),
        )
        real { rig.undo.flow.first() }
        assertThat(real { t.db.foodEntryDao().all() }.count { it.logicalDay == today }).isEqualTo(1)
    }
}
