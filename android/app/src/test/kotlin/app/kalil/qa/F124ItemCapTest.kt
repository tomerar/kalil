package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.FoodSource
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.OpenFoodFacts
import app.kalil.ui.add.BarcodePhase
import app.kalil.ui.add.BarcodeViewModel
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ItemProblem
import app.kalil.ui.add.itemProblem
import app.kalil.ui.library.AmountDraft
import app.kalil.ui.library.AmountUnit
import app.kalil.ui.library.amountStep
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F1-24 (H3-5, FR-L53): one item never goes above the per-item caps (NutritionValidator: 2,500 kcal, 1,000 g of each
 * macro) — not through the amount step, not through a barcode's amount, not through the manual form's macros.
 */
@RunWith(AndroidJUnit4::class)
class F124ItemCapTest : FlowTest() {
    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    @Test
    fun `F124 manual entry - a macro above 1000 g is refused`() {
        val form = ItemForm(name = "Shake", kcal = "400", protein = "5000")
        assertThat(itemProblem(form)).isEqualTo(ItemProblem.MACROS)
        assertThat(itemProblem(form.copy(protein = "1000"))).isNull()
    }

    @Test
    fun `F124 amount step - an amount whose kcal is above the cap cannot be logged`() {
        val pizza = LibraryFoodEntity(
            id = "pizza",
            createdAt = 0,
            updatedAt = 0,
            name = "Pizza",
            kcalPerServing = 700.0,
            proteinG = 30.0,
            carbsG = 80.0,
            fatG = 28.0,
            basis = "perServing",
        )
        val ok = amountStep(pizza, AmountDraft(AmountUnit.Servings, "3"))
        assertThat(ok.preview).isNotNull()
        val tooMuch = amountStep(pizza, AmountDraft(AmountUnit.Servings, "40"))
        assertThat(tooMuch.preview).isNull() // Log disabled
        assertThat(tooMuch.overCap).isTrue()
    }

    @Test
    fun `F124 barcode - 2000 g of a 500 kcal per 100 g product is refused, nothing saved`() = runTest {
        val vm = BarcodeViewModel(
            SavedStateHandle(),
            PhotoStore(ctx, t.dayClock),
            BarcodeScanner(ctx),
            OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/"),
            library,
            t.db.profileDao(),
            UndoEvents(),
        )
        vm.edit {
            copy(
                phase = BarcodePhase.NOT_FOUND,
                barcode = "7290011194246",
                name = "Chocolate",
                kcal100 = "500",
                protein100 = "6",
                carbs100 = "60",
                fat100 = "30",
                grams = "2000",
            )
        }
        vm.log()
        real { vm.state.first { it.invalid || it.done } }
        real { delay(SETTLE_MS) }
        assertThat(vm.state.value.done).isFalse()
        assertThat(vm.state.value.overCap).isTrue()
        assertThat(t.db.foodEntryDao().all().filter { it.source == FoodSource.BARCODE }).isEmpty()
        assertThat(NutritionValidator.MAX_KCAL_PER_ITEM).isEqualTo(2500.0)
    }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    private companion object {
        const val WAIT_MS = 10_000L
        const val SETTLE_MS = 300L
    }
}
