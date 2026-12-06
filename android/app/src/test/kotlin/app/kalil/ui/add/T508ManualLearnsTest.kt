package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.testAddFood
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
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
import org.junit.Test
import org.junit.runner.RunWith

/** 006 T508 (FR-B08, A-14): manual entry learns; quick calories never; saving as a favorite is not counted twice. */
@RunWith(AndroidJUnit4::class)
class T508ManualLearnsTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** B41: each view model made here — stopped before Main is reset (see [close]). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /**
     * B41: a save's `finally` resumes on Main after `done` is seen; resetting Main under it failed the run with
     * "Dispatchers.Main is used concurrently with setting it" (here or in the next test). Stop the view models first.
     */
    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm() = ManualEntryViewModel(SavedStateHandle(), food, library, undo).also { made += it }

    private suspend fun ManualEntryViewModel.awaitDone() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.done } } }

    @Test
    fun `T508 a manual entry is remembered - the next time it is one of his foods, linked to its item`() = runTest {
        val v = vm()
        v.onItem(0, ItemForm(name = "Mom's soup", grams = "300", kcal = "210", protein = "9", carbs = "30", fat = "5"))
        v.save()
        v.awaitDone()
        val rows = t.db.libraryFoodDao().all()
        assertThat(rows.map { it.name }).containsExactly("Mom's soup")
        assertThat(rows.single().useCount).isEqualTo(1)
        val entry = food.get((undo.flow.first() as UndoEvent.Logged).entryId)!!
        assertThat(entry.items.single().libraryFoodId).isEqualTo(rows.single().id)
        // Undo forgets it again (G20)
        food.undo(undo.flow.first())
        assertThat(t.db.libraryFoodDao().all().single().deletedAt).isNotNull()
    }

    @Test
    fun `F36_M1 manual entry saved to My foods - one row, counted once (A-14)`() = runTest {
        val v = vm()
        v.onItem(
            0,
            ItemForm(name = "Granola bowl", grams = "250", kcal = "420", protein = "12", carbs = "60", fat = "14"),
        )
        v.onSaveToMyFoods(true)
        v.save()
        v.awaitDone()
        val rows = t.db.libraryFoodDao().all().filter { it.deletedAt == null }
        assertThat(rows).hasSize(1)
        assertThat(rows.single().favorite).isFalse() // 007 FR-M13: saving is not pinning
        assertThat(rows.single().useCount).isEqualTo(1)
    }

    @Test
    fun `F36_B2 quick calories never create a library food (A-14)`() = runTest {
        val add = testAddFood(SavedStateHandle(), library, undo, food, t, bank = emptyList()).also { made += it }
        add.onQuery("250") // 007 FR-M07: the number query
        add.logQuickKcal("Quick calories")
        withContext(Dispatchers.Default) { withTimeout(10_000) { add.logged.first { it > 0 } } }
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
        assertThat(t.db.libraryFoodDao().all()).isEmpty()
    }
}
