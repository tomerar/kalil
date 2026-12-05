package app.kalil.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T419 round 2 in the edit sheet: it never traps him (FT2-01 = CR2-03), no Duplicate on an empty meal (FT2-13), and a
 * save already running is never undone by a swipe (FT2-16). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EditRound2FixesTest {
    @get:Rule val compose = createComposeRule()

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

    /** An old waiting photo with nothing in it: the sheet opens on a blank new-item form (T409). */
    private fun emptyMeal(): String =
        runBlocking { food.log(FoodSource.PHOTO, emptyList(), aiStatus = AiStatus.PENDING) }

    /** The "Changes not saved" events of [vm], collected while the test runs. */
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

    /** Typed one character at a time, as a finger does (1.0.1 lesson). */
    private fun EditEntryViewModel.typeName(text: String) {
        text.forEach { c -> onNewItem((state.value.newItem ?: ItemForm()).let { it.copy(name = it.name + c) }) }
    }

    private fun EditEntryViewModel.typeAmount(i: Int, text: String) {
        onAmount(i, "")
        text.forEach { c -> onAmount(i, state.value.form!!.items[i].amount + c) }
    }

    // ---- FT2-01 (S2) = CR2-03 -------------------------------------------------------------------------------------

    @Test
    fun `FT2-01 an empty meal's sheet closes on Back and writes nothing`() = runTest {
        val id = emptyMeal()
        val before = food.get(id)!!.entry.updatedAt
        val vm = sheet(id)
        val events = unsaved(vm)
        assertThat(vm.state.value.newItem).isNotNull() // the blank form he never touched
        val closing = vm.dismiss()
        real { vm.state.first { it.done } }
        settled(closing, events, 0)
        assertThat(events).isEmpty() // nothing to restore: no snackbar
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(before)
        assertThat(undo.flow.replayCache).isEmpty()
    }

    @Test
    fun `FT2-01 a half-typed item closes with Changes not saved - the meal stays as it was, Restore has the draft`() =
        runTest {
            val id = emptyMeal()
            val before = food.get(id)!!
            val vm = sheet(id)
            val events = unsaved(vm)
            vm.typeName("Ome") // no calories yet: it can't be added as typed
            val closing = vm.dismiss()
            real { vm.state.first { it.newItemInvalid } }
            settled(closing, events, 1)
            assertThat(events).hasSize(1) // the sheet closes; Today offers Restore
            assertThat(vm.state.value.done).isFalse() // the draft stays for Restore
            assertThat(vm.state.value.newItem!!.name).isEqualTo("Ome")
            val now = food.get(id)!!
            assertThat(now.entry.updatedAt).isEqualTo(before.entry.updatedAt) // the meal as it was
            assertThat(now.items).isEmpty()
        }

    @Test
    fun `FT2-01 a cleared amount closes with Changes not saved - the meal keeps its amount`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        val events = unsaved(vm)
        vm.typeAmount(0, "") // he cleared it
        val closing = vm.dismiss()
        real { vm.state.first { it.invalid.isNotEmpty() } }
        settled(closing, events, 1)
        assertThat(events).hasSize(1)
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(200.0)
        // A second dismiss of the same draft (he closed it again after Restore) is the same answer, never a trap.
        val again = vm.dismiss()
        real { vm.state.first { it.rejects >= 2 } }
        settled(again, events, 2)
        assertThat(events).hasSize(2)
    }

    @Test
    fun `FT2-01 Back on the sheet with a half-typed item closes it, and Restore reopens it with his text`() {
        val id = emptyMeal()
        val vm = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, undo, t.dayClock)
        var open by mutableStateOf<String?>(id)
        var notSaved = 0
        compose.setContent {
            KalilTheme {
                open?.let {
                    EditEntrySheet(
                        vm,
                        onClose = { open = null },
                        onNotSaved = {
                            notSaved++
                            open = null
                        },
                    )
                }
            }
        }
        compose.eventually {
            runCatching { compose.onNode(hasSetTextAction() and hasText("Food")).assertExists() }.isSuccess
        }
        val name = compose.onNode(hasSetTextAction() and hasText("Food"))
        "Ome".forEach { name.performTextInput(it.toString()) }
        compose.waitForIdle()
        Espresso.pressBack() // Back: the sheet's dismiss
        compose.eventually { open == null }
        assertThat(notSaved).isEqualTo(1)
        assertThat(runBlocking { food.get(id)!!.items }).isEmpty()
        compose.runOnIdle { open = id } // "Restore" on Today's snackbar: the same sheet, same session
        compose.eventually { runCatching { compose.onNodeWithText("Ome").assertExists() }.isSuccess }
    }

    // The "not saved" copy itself is FT3-01's now (EditRound3FixesTest).

    // ---- FT2-13 -------------------------------------------------------------------------------------------------

    @Test
    fun `FT2-13 an empty meal offers no Duplicate - a meal with items does`() {
        var state by mutableStateOf(EditEntrySamples.emptyMeal)
        compose.setContent { KalilTheme { EditEntryContent(state, EditEntryActions()) } }
        compose.onNode(hasText("Duplicate") and hasClickAction()).assertDoesNotExist()
        compose.onNode(hasText("Delete") and hasClickAction()).assertExists() // he can still remove it
        state = EditEntrySamples.lunch
        compose.onNode(hasText("Duplicate") and hasClickAction()).assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT2-13 Hebrew at 200 percent - no שכפל on an empty meal`() {
        compose.setContent { KalilTheme { EditEntryContent(EditEntrySamples.emptyMeal, EditEntryActions()) } }
        val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        compose.onNode(hasText(res.getString(R.string.action_duplicate)) and hasClickAction()).assertDoesNotExist()
    }

    // ---- FT2-16 -------------------------------------------------------------------------------------------------

    @Test
    fun `FT2-16 Save then a swipe - one write, the sheet closes once and never comes back`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        val events = unsaved(vm)
        vm.typeAmount(0, "150")
        vm.save()
        val closing = vm.dismiss() // the swipe right after the tap
        real { vm.state.first { it.done } }
        settled(closing, events, 0)
        assertThat(events).isEmpty() // no "not saved", no bounce
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(150.0)
        assertThat(undo.flow.replayCache.filterIsInstance<UndoEvent.Edited>()).hasSize(1)
    }
}
