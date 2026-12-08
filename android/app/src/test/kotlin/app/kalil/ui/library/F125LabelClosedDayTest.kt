package app.kalil.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.data.repo.DayStatusRepository
import app.kalil.food.UndoEvents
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

/**
 * F1-25 (H3-9, D-94): create from the label on a closed day — the product is saved, the log asks „היום סגור“. When
 * he answers „לא עכשיו“ and taps Save again (after opening the day), the same product is logged: never a name clash
 * with the row this form just saved, never a second „Bar (2)“.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F125LabelClosedDayTest {
    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val t get() = rig.t
    private val undo = UndoEvents()
    private val today = "2026-11-07"

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        rig.close() // BUG-156: its view models stop before Main is reset
        Dispatchers.resetMain()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private val days by lazy {
        DayStatusRepository(t.db.dayStatusDao(), t.dayClock, rig.food.writeClock, rig.food.changes)
    }

    @Test
    fun `F125 a second Save after Not now logs the saved product - no clash, no second row`() {
        real { days.setState(today, DayStateKind.COMPLETE) }
        val handle = SavedStateHandle(mapOf("barcode" to "729", "slot" to "SNACK"))
        val vm = MyFoodEditViewModel(handle, rig.library, undo)
        vm.edit { copy(name = "Bar", kcal = "200", per100 = false, servingGrams = "40", eatenGrams = "40") }
        real { vm.save().join() }
        real { rig.food.changes.dayLockAsks.ask.first { it != null } }
        rig.food.changes.dayLockAsks.take() // „לא עכשיו“
        real { days.reopen(today) }

        real { vm.save().join() }

        assertThat(vm.state.value.clash).isNull()
        real { vm.state.first { it.done } }
        assertThat(vm.state.value.logged).isTrue()
        val rows = real { t.db.libraryFoodDao().all() }.filter { it.deletedAt == null && it.barcode == "729" }
        assertThat(rows.map { it.name }).containsExactly("Bar")
        assertThat(real { t.db.foodEntryDao().all() }.count { it.deletedAt == null }).isEqualTo(1)
    }
}
