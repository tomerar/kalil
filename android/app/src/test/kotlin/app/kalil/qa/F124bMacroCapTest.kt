package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.edit.ItemValues
import app.kalil.ui.library.FormProblem
import app.kalil.ui.library.MyFoodEditViewModel
import app.kalil.ui.library.MyFoodKind
import app.kalil.ui.library.PartForm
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
 * F1-24b (FR-L53, the rest of F1-24): protein, carbs and fat ≤ 1,000 g per item in the meal's edit sheet and in My
 * foods' parts too — the rule manual entry has (`macroAboveMax`, `error_item_macros_max`).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F124bMacroCapTest {
    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val undo = UndoEvents()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        rig.close() // BUG-156: its view models stop before Main is reset
        Dispatchers.resetMain()
    }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    @Test
    fun `F1-24b the edit sheet refuses protein above 1000 g and saves nothing`() {
        val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)
        val id = real { rig.food.log(FoodSource.MANUAL, listOf(rice)) }
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, undo, rig.t.dayClock)
        real { vm.state.first { it.form != null } }
        val values = vm.state.value.form!!.items[0].values
        var protein = ""
        "5000".forEach { c ->
            protein += c
            vm.onValues(0, ItemValues(values.name, values.kcal, protein, values.carbs, values.fat))
        }

        real { vm.save().join() }

        assertThat(vm.state.value.invalid).containsExactly(0)
        assertThat(vm.state.value.done).isFalse()
        assertThat(real { rig.food.get(id) }!!.items.single().proteinG).isEqualTo(5.0)
    }

    @Test
    fun `F1-24b a My foods meal part with fat above 1000 g is refused with the macro cap message`() {
        val vm = MyFoodEditViewModel(SavedStateHandle(), rig.library, undo)
        vm.edit {
            copy(
                kind = MyFoodKind.MEAL,
                name = "Feast",
                parts = listOf(PartForm(name = "Oil", grams = "100", kcal = "900", fat = "1500")),
            )
        }

        real { vm.save().join() }

        assertThat(vm.state.value.problem).isEqualTo(FormProblem.MACROS_MAX)
        assertThat(vm.state.value.badParts).containsExactly(0)
        assertThat(real { rig.t.db.libraryFoodDao().all() }).isEmpty()
    }
}
