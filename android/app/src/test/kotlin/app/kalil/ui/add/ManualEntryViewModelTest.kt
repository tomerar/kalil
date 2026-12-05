package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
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

@RunWith(AndroidJUnit4::class)
class ManualEntryViewModelTest {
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
    fun `create with two items saved to My foods, with its undo event`() = runTest {
        val create = vm()
        create.onItem(0, ItemForm(name = "Rice", grams = "200", kcal = "260", protein = "5", carbs = "56", fat = "1"))
        create.addItem()
        create.onItem(1, ItemForm(name = "Chicken", kcal = "250,5", protein = "45"))
        create.onSaveToMyFoods(true)
        create.save()
        create.awaitDone()
        val logged = undo.flow.first() as UndoEvent.Logged
        val entry = food.get(logged.entryId)!!
        assertThat(entry.kcal).isEqualTo(510.5)
        val saved = t.db.libraryFoodDao().all().single()
        assertThat(saved.name).isEqualTo("Rice + Chicken")
        assertThat(saved.isMeal).isTrue()
        assertThat(saved.favorite).isFalse() // FR-M13: saving is not pinning
    }

    @Test
    fun `F04_B3 invalid numbers are flagged and nothing is saved`() = runTest {
        val v = vm()
        v.onItem(0, ItemForm(name = "Salad", kcal = "9000"))
        v.save()
        assertThat(v.state.value.invalid).containsExactly(0)
        assertThat(t.db.foodEntryDao().all()).isEmpty()
    }
}
