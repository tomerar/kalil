package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T419 round 3 in the edit sheet: the "not saved" snackbar says why and what its action does (FT3-01), an empty meal
 * with his changes never closes silently (CR3-03 = FT3-07), and a dismiss before the meal loaded just closes (CR3-04).
 * Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EditRound3FixesTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private fun sheet(id: String) = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, undo, t.dayClock)
        .also { vm -> runBlocking { real { vm.state.first { it.form != null } } } }

    private fun emptyMeal(): String =
        runBlocking { food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING) }

    private fun unsaved(vm: EditEntryViewModel): MutableList<NotSaved> {
        val seen = java.util.Collections.synchronizedList(mutableListOf<NotSaved>())
        CoroutineScope(Dispatchers.Unconfined).launch { vm.closedUnsaved.collect { seen += it } }
        return seen
    }

    /**
     * B41: [closing] (a dismiss) has run and [events] holds [n] answers. The sheet's state flips before its event is
     * sent, and an Unconfined collector's resume can be queued behind the sender: under a CPU hog FT3-01 read [] here.
     */
    private suspend fun settled(closing: Job, events: List<NotSaved>, n: Int) = real {
        closing.join()
        while (synchronized(events) { events.size } < n) delay(5)
    }

    private fun EditEntryViewModel.typeName(text: String) {
        text.forEach { c -> onNewItem((state.value.newItem ?: ItemForm()).let { it.copy(name = it.name + c) }) }
    }

    private fun EditEntryViewModel.typeNote(text: String) {
        text.forEach { c -> onNote(state.value.form!!.note + c) }
    }

    private fun EditEntryViewModel.typeAmount(i: Int, text: String) {
        onAmount(i, "")
        text.forEach { c -> onAmount(i, state.value.form!!.items[i].amount + c) }
    }

    private fun res(): android.content.res.Resources =
        ApplicationProvider.getApplicationContext<android.content.Context>().resources

    // ---- FT3-01 (S3) ----------------------------------------------------------------------------------------------

    @Test
    fun `FT3-01 a half-typed item closes with Not saved - an item needs a fix`() = runTest {
        val vm = sheet(emptyMeal())
        val events = unsaved(vm)
        vm.typeName("Ome")
        val closing = vm.dismiss()
        real { vm.state.first { it.newItemInvalid } }
        settled(closing, events, 1)
        assertThat(events).containsExactly(NotSaved.NEEDS_FIX)
    }

    @Test
    fun `FT3-01 a meal changed meanwhile closes with Not saved - the meal changed`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        val events = unsaved(vm)
        vm.typeAmount(0, "150")
        val other = food.get(id)!! // the same meal changed in another place (a notification, a second sheet)
        food.save(other.entry.copy(note = "from elsewhere"), other.items)
        val closing = vm.dismiss()
        real { vm.state.first { it.conflict } }
        settled(closing, events, 1)
        assertThat(events).containsExactly(NotSaved.MEAL_CHANGED)
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(200.0) // nothing of his written over it
    }

    @Test
    fun `FT3-01 the copy says why and what the action does`() {
        assertThat(res().getString(R.string.snack_edit_not_saved)).isEqualTo("Not saved — an item needs a fix")
        assertThat(res().getString(R.string.snack_edit_not_saved_changed)).isEqualTo("Not saved — the meal changed")
        assertThat(res().getString(R.string.action_restore_draft)).isEqualTo("Keep editing")
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT3-01 Hebrew - לא נשמר, חסר משהו בפריט · המשך לעריכה`() {
        assertThat(res().getString(R.string.snack_edit_not_saved)).isEqualTo("לא נשמר — חסר משהו בפריט")
        assertThat(res().getString(R.string.snack_edit_not_saved_changed)).isEqualTo("לא נשמר — הארוחה השתנתה")
        assertThat(res().getString(R.string.action_restore_draft)).isEqualTo("המשך לעריכה")
    }

    // ---- CR3-03 = FT3-07 ------------------------------------------------------------------------------------------

    @Test
    fun `CR3-03 FT3-07 an empty meal with a new note never closes silently - Keep editing has it`() = runTest {
        val id = emptyMeal()
        val before = food.get(id)!!.entry.updatedAt
        val vm = sheet(id)
        val events = unsaved(vm)
        vm.typeNote("Leftovers")
        vm.onSlot(MealSlot.DINNER)
        val closing = vm.dismiss()
        real { vm.state.first { it.rejects > 0 } }
        settled(closing, events, 1)
        assertThat(events).containsExactly(NotSaved.NEEDS_FIX) // it closes with "Not saved · Keep editing"
        assertThat(vm.state.value.done).isFalse()
        assertThat(vm.state.value.form!!.note).isEqualTo("Leftovers") // his draft waits for Keep editing
        assertThat(vm.state.value.form!!.slot).isEqualTo(MealSlot.DINNER)
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(before)
    }

    @Test
    fun `CR3-03 an untouched empty meal still just closes`() = runTest {
        val vm = sheet(emptyMeal())
        val events = unsaved(vm)
        val closing = vm.dismiss()
        real { vm.state.first { it.done } }
        settled(closing, events, 0)
        assertThat(events).isEmpty()
    }

    // ---- CR3-04 ---------------------------------------------------------------------------------------------------

    @Test
    fun `CR3-04 a dismiss before the meal loaded just closes - no false Not saved`() = runTest {
        val vm = EditEntryViewModel(SavedStateHandle(), food, undo, t.dayClock) // nothing loaded yet
        val events = unsaved(vm)
        val closing = vm.dismiss()
        real { vm.state.first { it.done } }
        settled(closing, events, 0)
        assertThat(events).isEmpty()
    }
}
