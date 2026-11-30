package app.kalil.ui.add

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 006 T505 (FR-B06, A-13): yesterday's meal as row 1 of "usual now" — one tap, idempotent, Undo. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T505RepeatYesterdayTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @After fun close() {
        repeat(3) {
            compose.waitForIdle()
            Thread.sleep(150)
        }
        t.close()
    }

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    private fun entries(day: String) = runBlocking { food.observeDay(day).first() }

    private fun yesterdayLunch() = runBlocking {
        val items = listOf(
            NewItem("Rice", 180.0, 234.0, 4.0, 50.0, 1.0, ItemOrigin.MANUAL),
            NewItem("Chicken", 150.0, 248.0, 46.0, 0.0, 5.0, ItemOrigin.MANUAL),
        )
        food.log(LogRequest(FoodSource.MANUAL, items, MealSlot.LUNCH, day = "2026-11-06"))
    }

    private fun vm() = testAddFood(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)), library, undo, food, t)

    @Test
    fun `F35_G4 yesterday's lunch is row 1 - one tap repeats all items, a second tap adds nothing, Undo removes it`() {
        yesterdayLunch()
        val vm = vm()
        var logged = false
        var taps = 1 // the meal header "+"
        compose.setContent {
            KalilTheme {
                AddFoodRoute(onBack = {}, onLogged = { logged = true }, onMethod = {
                    _,
                    _,
                    ->
                }, viewModel = vm)
            }
        }
        until { compose.onNodeWithText("2 items · 482 kcal").assertExists() }
        // A-13: it counts toward the 6
        assertThat(vm.state.value.usual.size).isAtMost(5)
        compose.onNodeWithText("Same as yesterday").performClick()
        taps++
        compose.onNode(hasContentDescription("Log the same as yesterday")).performClick() // a second tap at once
        until { assertThat(logged).isTrue() }
        assertThat(taps).isEqualTo(2) // SC-B3: repeat yesterday = 2 from the meal header
        val today = entries("2026-11-07")
        assertThat(today.flatMap { it.items }.map { it.name }).containsExactly("Rice", "Chicken")
        assertThat(today.all { it.entry.mealSlot == MealSlot.LUNCH && it.entry.copiedFromId != null }).isTrue()
        // the same showing again (a redelivered tap) writes nothing
        vm.repeatYesterday()
        compose.waitForIdle()
        assertThat(entries("2026-11-07")).hasSize(1)
        val event = undo.flow.replayCache.last() as UndoEvent.Copied
        assertThat(runBlocking { food.undo(event) }).isTrue()
        assertThat(entries("2026-11-07")).isEmpty()
    }

    @Test
    fun `T505 nothing yesterday, or already copied - no repeat row (A-13)`() {
        val vm = vm()
        compose.setContent {
            KalilTheme { AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = vm) }
        }
        until { assertThat(vm.state.value.usual).isNotEmpty() } // the cold-start basics
        assertThat(vm.state.value.repeat).isNull()
        yesterdayLunch()
        runBlocking {
            val ids = entries("2026-11-06").map { it.entry.id }
            food.copy(ids, app.kalil.core.food.CopyPlan.Target(java.time.LocalDate.parse("2026-11-07"), MealSlot.LUNCH))
        }
        vm.refreshUsual()
        compose.waitForIdle()
        until { assertThat(vm.state.value.usual).isNotEmpty() }
        assertThat(vm.state.value.repeat).isNull()
    }
}
