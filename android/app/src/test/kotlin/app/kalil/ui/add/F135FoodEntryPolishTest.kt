package app.kalil.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * F1-35 (H3-4, H3-6, H3-10): food entry polish — (a) after a process death the search field and its results agree;
 * (b) „שמור לאוכל שלי“ on the tray keeps line 2 (its Undo) until the food is saved — a cancelled dialog loses
 * nothing; (c) "1,200" typed in English (and Hebrew) is 1,200, never 1.2; (d) a double „מחק“ deletes and offers its
 * Undo once.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F135FoodEntryPolishTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private val watch = CoroutineScope(Dispatchers.Unconfined)

    @After fun close() {
        watch.cancel()
        t.close()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun <T> real(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    private fun vm(handle: SavedStateHandle) =
        app.kalil.data.testAddFood(handle, library, undo, food, t, bank = emptyList())

    private fun type(text: String) = text.forEach { c -> compose.onNode(hasSetTextAction()).performTextInput("$c") }

    private fun fieldText() = compose.onNode(hasSetTextAction()).fetchSemanticsNode().config
        .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.EditableText) {
            androidx.compose.ui.text.AnnotatedString("")
        }.text

    /** The saved state as the system keeps it across a process death (a new handle with the same values). */
    private fun SavedStateHandle.afterDeath() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    @Test
    fun `F1-35a after a process death the search field shows the query its results are for`() {
        real {
            library.saveFood(
                MyFoodDraft(FoodDefinition("Apple", FoodBasis.PER_100G, 100.0, Nutrients(52.0, 1.0, 1.0, 1.0))),
            )
        }
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        var current by mutableStateOf(vm(handle))
        val restore = StateRestorationTester(compose)
        restore.setContent {
            KalilTheme {
                AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = current)
            }
        }
        type("Apple")
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-Apple"), 10_000)
        compose.onNodeWithContentDescription("Log Apple, the usual amount").performClick()
        until { fieldText().isEmpty() }
        type("Ric")
        until { current.state.value.query == "Ric" }

        current = vm(handle.afterDeath())
        restore.emulateSavedInstanceStateRestore()

        until { current.state.value.query == "Ric" }
        compose.waitForIdle()
        assertThat(fieldText()).isEqualTo(current.state.value.query)
    }

    @Test
    fun `F1-35b Save to My foods keeps the tray's line 2 and its Undo until the food is saved`() {
        val add = vm(SavedStateHandle(mapOf("slot" to MealSlot.DINNER.name)))
        compose.setContent {
            KalilTheme { AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = add) }
        }
        type("350")
        compose.waitUntilAtLeastOneExists(hasTestTag("add-quick"), 10_000)
        compose.onNode(hasTestTag("add-quick")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Logged 350 kcal"), 10_000)
        // B41: line 2's name comes from the tray's read of the saved entry, a moment after the log (run 3 under a CPU
        // hog read it before: name "" then „Quick calories“) — keep line 2 as the bar draws it, then compare.
        until { (add.flow.tray.value.last as? app.kalil.ui.add.TrayChange.Added)?.name?.isNotEmpty() == true }

        val line2 = add.flow.tray.value.last
        assertThat(line2).isNotNull()

        // Under Robolectric the dialog over the focused search never lets Compose idle: the clock is driven by hand
        // and line 2 is read from the tray's state (what the bar draws).
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Save to My foods").performClick()
        compose.mainClock.advanceTimeBy(1_000)

        // The dialog is open and nothing is saved yet: line 2 and its Undo stay (a Cancel leaves them as they were).
        assertThat(add.flow.tray.value.last).isEqualTo(line2)
        assertThat(real { t.db.libraryFoodDao().all() }).isEmpty()
    }

    @Test
    fun `F1-35c 1,200 kcal typed in manual entry is 1200, a decimal comma still works`() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val manual = ManualEntryViewModel(SavedStateHandle(), food, library, undo)
            var item = ItemForm()
            "Pasta".forEach { c -> item = item.copy(name = item.name + c).also { manual.onItem(0, it) } }
            "1,200".forEach { c -> item = item.copy(kcal = item.kcal + c).also { manual.onItem(0, it) } }
            "12,5".forEach { c -> item = item.copy(fat = item.fat + c).also { manual.onItem(0, it) } }
            real { manual.save().join() }
            real { manual.state.first { it.done } }
            val saved = real { t.db.foodItemDao().all() }.single()
            assertThat(saved.kcal).isEqualTo(1200.0)
            assertThat(saved.fatG).isEqualTo(12.5)
            // thousands only in the en / he grouping shape; any other comma is a decimal separator
            val typed = mapOf("12,500" to "12500", "1,250,000" to "1250000", "1,5" to "1.5", "1,20" to "1.20")
            typed.forEach { (text, number) -> assertThat(app.kalil.ui.components.typedDecimal(text)).isEqualTo(number) }
            assertThat(app.kalil.ui.components.typedDecimal(" 0,500 ")).isEqualTo("0.500")
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `F1-35d a double Delete in the edit sheet deletes and offers its Undo once`() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)
            val id = real { food.log(FoodSource.MANUAL, listOf(rice)) }
            val events: MutableList<UndoEvent> = java.util.Collections.synchronizedList(mutableListOf())
            val edit = EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), food, undo, t.dayClock)
            real { edit.state.first { it.form != null } }
            val seen = undo.flow.replayCache.size
            watch.launch { undo.flow.collect { events += it } }
            events.clear() // the replayed log event

            val first = edit.delete()
            val second = edit.delete()
            real {
                first.join()
                second.join()
            }
            // B41: the collector is Unconfined, but an emit from inside another unconfined resume is queued on that
            // thread's event loop — it can land after join(). A marker emitted last, once seen, means every event
            // the two deletes emitted has been collected (one collector sees a shared flow in order).
            val end = UndoEvent.Copied(listOf("b41-end"))
            undo.emit(end)
            until { synchronized(events) { events.lastOrNull() == end } }

            assertThat(seen).isAtMost(1)
            assertThat(events.filterIsInstance<UndoEvent.Deleted>()).hasSize(1)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
