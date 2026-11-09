package app.kalil.ui.edit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

/** T419 fixes B in the edit sheet: FT-04 (the ×½/×2 label), FT-05 (Save pinned; dismiss keeps changes, Undo). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EditT419FixesTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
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

    private suspend fun sheet(id: String) = EditEntryViewModel(
        SavedStateHandle(mapOf("entryId" to id)),
        food,
        undo,
        t.dayClock,
    )
        .also { vm -> real { vm.state.first { it.form != null } } }

    /** Typed one character at a time, as a finger does (1.0.1 lesson). */
    private fun EditEntryViewModel.type(i: Int, text: String) {
        onAmount(i, "")
        text.forEach { c -> onAmount(i, state.value.form!!.items[i].amount + c) }
    }

    // ---- FT-05 ----------------------------------------------------------------------------------------------------

    @Test
    fun `FT-05 dismissing the sheet with a typed change saves it, with Meal updated and Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val vm = sheet(id)
        vm.type(0, "150")
        var kept = false
        vm.dismiss { kept = true }
        real { vm.state.first { it.done } }
        assertThat(kept).isFalse()
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(150.0) // never lost
        val edited = undo.flow.first() as UndoEvent.Edited // "Meal updated · Undo"
        food.undo(edited)
        assertThat(food.get(id)!!.items.single().grams).isEqualTo(200.0)
    }

    @Test
    fun `FT-05 dismissing an untouched sheet just closes - nothing written, no Undo`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(rice))
        val before = food.get(id)!!.entry.updatedAt
        val vm = sheet(id)
        vm.dismiss {}
        real { vm.state.first { it.done } }
        assertThat(food.get(id)!!.entry.updatedAt).isEqualTo(before)
        assertThat(undo.flow.replayCache).isEmpty()
    }

    @Test
    fun `FT-05 a draft that can't be saved as typed stays open with the problem marked - nothing lost or written`() =
        runTest {
            val id = food.log(FoodSource.MANUAL, listOf(rice))
            val vm = sheet(id)
            vm.type(0, "0") // an amount of 0 isn't a valid item
            var kept = false
            vm.dismiss { kept = true }
            real { vm.state.first { it.invalid.isNotEmpty() } }
            assertThat(kept).isTrue() // the sheet comes back
            assertThat(vm.state.value.done).isFalse()
            assertThat(vm.state.value.form!!.items.single().amount).isEqualTo("0") // the draft is kept
            assertThat(food.get(id)!!.items.single().grams).isEqualTo(200.0)
        }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT-05 Save is on screen without scrolling - a long meal at 200 percent text`() {
        val many = EditEntrySamples.lunch.let { s ->
            s.copy(form = s.form!!.copy(items = List(6) { i -> s.form!!.items[i % 2].copy(id = "x$i") }))
        }
        compose.setContent { KalilTheme { EditEntryContent(many, EditEntryActions()) } }
        compose.onNode(hasText("Save") and hasClickAction()).assertIsDisplayed()
        compose.onNode(hasText("Delete") and hasClickAction()).assertIsDisplayed()
    }

    // ---- FT-04 ----------------------------------------------------------------------------------------------------

    @Test
    fun `FT-04 the half and double chips are labelled Whole meal`() {
        compose.setContent { KalilTheme { EditEntryContent(EditEntrySamples.lunch, EditEntryActions()) } }
        compose.onNodeWithText("Whole meal:").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("×½").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `FT-04 Hebrew at 200 percent - כל הארוחה next to the chips`() {
        compose.setContent { KalilTheme { EditEntryContent(EditEntrySamples.lunch, EditEntryActions()) } }
        compose.onNodeWithText("כל הארוחה:").performScrollTo().assertIsDisplayed()
    }
}
