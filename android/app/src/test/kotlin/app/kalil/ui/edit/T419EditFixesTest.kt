package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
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

/** T419 fixes A, CR-17: saving the edit sheet never rewrites what he didn't touch from the rounded text he sees. */
@RunWith(AndroidJUnit4::class)
class T419EditFixesTest {
    private val t = TestDb() // Sat 2026-11-07 13:00 Bangkok
    private val food = FoodRepository(t.db, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun sheet(id: String) = EditEntryViewModel(
        SavedStateHandle(mapOf("entryId" to id)),
        food,
        undo,
        t.dayClock,
    )
        .also { vm -> real { vm.state.first { it.form != null } } }

    private val exact = NewItem("Hummus", 133.33, 123.456, 7.77, 11.111, 6.049, ItemOrigin.MANUAL)
    private val other = NewItem("Pita", 60.0, 165.0, 5.5, 33.0, 0.7, ItemOrigin.MANUAL)

    @Test
    fun `CR-17 saving only a new note keeps the untouched items' exact values`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(exact, other))
        val vm = sheet(id)
        vm.onNote("with friends")
        vm.save()
        real { vm.state.first { it.done } }
        val saved = food.get(id)!!.items.associateBy { it.name }.getValue("Hummus")
        assertThat(saved.grams).isEqualTo(133.33)
        assertThat(saved.kcal).isEqualTo(123.456)
        assertThat(saved.proteinG).isEqualTo(7.77)
        assertThat(saved.carbsG).isEqualTo(11.111)
        assertThat(saved.fatG).isEqualTo(6.049)
        assertThat(food.get(id)!!.entry.note).isEqualTo("with friends")
    }

    @Test
    fun `CR-17 a value he did type is saved as typed`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(exact))
        val vm = sheet(id)
        val i = vm.state.value.form!!.items.single()
        vm.onValues(0, i.values.copy(kcal = "130"))
        vm.save()
        real { vm.state.first { it.done } }
        val saved = food.get(id)!!.items.single()
        assertThat(saved.kcal).isEqualTo(130.0)
        assertThat(saved.proteinG).isEqualTo(7.77) // the rest stays exact
        assertThat(saved.grams).isEqualTo(133.33)
    }
}
