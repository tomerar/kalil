package app.kalil.ui.edit

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.NewItem
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.Suggestion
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

/** 007 F40 M2 (T529, FR-M27, A-18): the edit sheet's item editor swaps a logged item; the library is not rewritten. */
@RunWith(AndroidJUnit4::class)
class F40EditSwapTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun sheet(id: String, handle: SavedStateHandle = SavedStateHandle(mapOf("entryId" to id))) =
        EditEntryViewModel(handle, food, undo, t.dayClock, library, TestBank.bank())
            .also { vm -> real { vm.state.first { it.form != null } } }

    private fun EditEntryViewModel.item() = state.value.form!!.items[0]

    @Test
    fun `F40_M2 swap a logged item for his food - linked, his values, Undo in the editor, the row not rewritten`() =
        runTest {
            val mine = library.saveFood(
                MyFoodDraft(
                    FoodDefinition("חזה עוף צלוי", FoodBasis.PER_100G, 100.0, Nutrients(165.0, 31.0, 0.0, 3.6)),
                ),
            )!!
            val before = t.db.libraryFoodDao().get(mine.id)!!
            val id = food.log(
                FoodSource.MANUAL,
                listOf(NewItem("עוף", 150.0, 300.0, 40.0, 0.0, 15.0, ItemOrigin.MANUAL)),
            )
            val handle = SavedStateHandle(mapOf("entryId" to id))
            val vm = sheet(id, handle)
            vm.swap(0, Suggestion(mine, null, FoodAmount.Grams(100.0), 165.0))
            assertThat(vm.item().values.name).isEqualTo("חזה עוף צלוי")
            assertThat(vm.item().values.kcal).isEqualTo("247.5")
            assertThat(vm.item().libraryFoodId).isEqualTo(mine.id)
            vm.unswap(0)
            assertThat(vm.item().values.name).isEqualTo("עוף")
            assertThat(vm.item().libraryFoodId).isNull()
            vm.swap(0, Suggestion(mine, null, FoodAmount.Grams(100.0), 165.0))
            // process death keeps the swap (and its Undo)
            assertThat(sheet(id, SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })).item().swapped)
                .isNotNull()
            vm.save()
            real { vm.state.first { it.done } }
            val saved = food.get(id)!!.items.single()
            assertThat(saved.name).isEqualTo("חזה עוף צלוי")
            assertThat(saved.kcal).isWithin(0.01).of(247.5)
            assertThat(saved.libraryFoodId).isEqualTo(mine.id)
            assertThat(t.db.libraryFoodDao().get(mine.id)!!.copy(updatedAt = 0)).isEqualTo(before.copy(updatedAt = 0))
        }

    @Test
    fun `A-18 a bank food swap in the edit sheet is by value - no link, no library write`() = runTest {
        val id = food.log(FoodSource.MANUAL, listOf(NewItem("פרי", 150.0, 90.0, 0.0, 20.0, 0.0, ItemOrigin.MANUAL)))
        val vm = sheet(id)
        val apple = TestBank.food("apple")
        val transient = BankFoods.transient(apple, true)
        vm.swap(0, Suggestion(transient, apple, FoodAmount.Grams(147.0), 76.0))
        assertThat(vm.item().values.name).isEqualTo("תפוח")
        assertThat(vm.item().libraryFoodId).isNull()
        vm.save()
        real { vm.state.first { it.done } }
        assertThat(food.get(id)!!.items.single().kcal).isWithin(0.01).of(78.0)
        assertThat(t.db.libraryFoodDao().all()).isEmpty()
    }

    @Test
    fun `F40_M3 swap to a food with no weight - the old grams don't stay, the saved item has the new food's amount`() =
        runTest {
            val part = app.kalil.food.LibraryComponent("Cookie", null, 120.0, 2.0, 15.0, 6.0)
            val cookie = library.saveOwner(app.kalil.food.OwnerSave("Cookie", listOf(part)))!!.written
            val id = food.log(
                FoodSource.MANUAL,
                listOf(NewItem("עוף", 150.0, 300.0, 40.0, 0.0, 15.0, ItemOrigin.MANUAL)),
            )
            val vm = sheet(id)
            vm.swap(0, Suggestion(cookie, null, FoodAmount.Servings(1.0), 120.0))
            assertThat(vm.item().values.kcal).isEqualTo("120")
            assertThat(vm.item().baseGrams).isNull() // R8: never 150 g of a cookie that has no weight
            vm.save()
            real { vm.state.first { it.done } }
            val saved = food.get(id)!!.items.single()
            assertThat(saved.grams).isNull()
            assertThat(saved.kcal).isEqualTo(120.0)
            assertThat(saved.libraryFoodId).isEqualTo(cookie.id)
        }

    @Test
    fun `F40_M4 suggestions that come back for a name no longer in the field are dropped`() = runTest {
        val mine = library.saveFood(
            MyFoodDraft(FoodDefinition("חזה עוף צלוי", FoodBasis.PER_100G, 100.0, Nutrients(165.0, 31.0, 0.0, 3.6))),
        )!!
        val id = food.log(FoodSource.MANUAL, listOf(NewItem("עוף", 150.0, 300.0, 40.0, 0.0, 15.0, ItemOrigin.MANUAL)))
        val vm = sheet(id)
        vm.swap(0, Suggestion(mine, null, FoodAmount.Grams(100.0), 165.0))
        vm.onValues(0, vm.item().values.copy(name = "חזה עוף צל")) // he edits the name: a search starts
        vm.unswap(0) // and undoes the swap at once: the name is "עוף" again, with no search for it
        real { kotlinx.coroutines.delay(1_500) }
        assertThat(vm.item().values.name).isEqualTo("עוף")
        assertThat(vm.state.value.suggestions).isEmpty()
    }
}
