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

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm(entryId: String? = null) =
        ManualEntryViewModel(SavedStateHandle(mapOf("entryId" to entryId)), food, library, undo, t.dayClock)

    private suspend fun ManualEntryViewModel.awaitDone() =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first { it.done } } }

    @Test
    fun `create, edit (remove an item), delete with undo event`() = runTest {
        val create = vm()
        create.onItem(0, ItemForm(name = "Rice", grams = "200", kcal = "260", protein = "5", carbs = "56", fat = "1"))
        create.addItem()
        create.onItem(1, ItemForm(name = "Chicken", kcal = "250,5", protein = "45"))
        create.onFavorite(true)
        create.save()
        create.awaitDone()
        val logged = undo.flow.first() as UndoEvent.Logged
        val entry = food.get(logged.entryId)!!
        assertThat(entry.kcal).isEqualTo(510.5)
        assertThat(library.observeFavorites().first().single().name).isEqualTo("Rice + Chicken")

        val edit = vm(logged.entryId)
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { edit.state.first { it.editing && it.items.size == 2 } }
        }
        edit.removeItem(1)
        edit.save()
        edit.awaitDone()
        assertThat(food.get(logged.entryId)!!.items.map { it.name }).containsExactly("Rice")

        val del = vm(logged.entryId)
        withContext(Dispatchers.Default) { withTimeout(10_000) { del.state.first { it.editing } } }
        del.delete()
        del.awaitDone()
        assertThat(undo.flow.first()).isEqualTo(UndoEvent.Deleted(logged.entryId))
        assertThat(food.get(logged.entryId)!!.entry.deletedAt).isNotNull()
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
