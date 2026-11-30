package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.library.MyFoodEditViewModel
import app.kalil.ui.library.PartForm
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/** 007 F40 E1 (T522, A-17): a recipe part is the one item editor — its name field is the ingredient picker. */
@RunWith(AndroidJUnit4::class)
class F40RecipePartEditorTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> settle(read: () -> T, done: (T) -> Boolean): T {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            ShadowLooper.idleMainLooper()
            val v = read()
            if (done(v) || System.currentTimeMillis() > end) return v
            Thread.sleep(20)
        }
    }

    @Test
    fun `F40_E1 typing a part's name suggests his food and the bank, a pick fills that part by value`() {
        val rice = runBlocking {
            library.saveFood(
                MyFoodDraft(FoodDefinition("אורז", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))),
            )!!
        }
        val vm =
            MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "RECIPE")), library, UndoEvents(), TestBank.bank())
        vm.setHebrew(true)
        vm.addPart()
        for (c in "אור") vm.onPartName(0, vm.state.value.form.parts[0].let { it.copy(name = it.name + c) })
        val found = settle({ vm.state.value.suggestions }) { it.isNotEmpty() }
        assertThat(vm.state.value.suggestFor).isEqualTo(0)
        assertThat(found.first().id).isEqualTo(rice.id) // his first, as in Add food
        vm.pickInto(0, found.first())
        val part: PartForm = vm.state.value.form.parts.single()
        assertThat(part.name).isEqualTo("אורז")
        assertThat(part.kcal).isEqualTo("130")
        assertThat(vm.state.value.suggestions).isEmpty()
        // by value: grams rescale the part; nothing is written to the library
        vm.onPart(0, part.copy(grams = "200"))
        assertThat(vm.state.value.form.parts.single().kcal).isEqualTo("260")
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).hasSize(1)
    }
}
