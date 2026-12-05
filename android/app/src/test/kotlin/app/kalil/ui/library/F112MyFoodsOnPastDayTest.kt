package app.kalil.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/**
 * F1-12 (H3-1, T408 L9): Add food opened on an earlier day logs every way onto that day — My foods and „צור מהתווית“
 * (a barcode miss) too. Their routes carried no day, so they logged onto today. TestDb: Sat 2026-11-07 13:00.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F112MyFoodsOnPastDayTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private val past = "2026-11-05"

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** B41: the state collectors this test starts and its view models — ended before Main is reset (see [close]). */
    private val watch = kotlinx.coroutines.CoroutineScope(Dispatchers.Main + kotlinx.coroutines.SupervisorJob())
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /**
     * B41: an unscoped `CoroutineScope(Main)` collector and the view model's work outlived the test; resumed on Main
     * while the next test set it, they fail that test ("Dispatchers.Main is used concurrently with setting it").
     */
    @After fun close() {
        watch.cancel()
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun <T> settle(read: () -> T, done: (T) -> Boolean): T {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            ShadowLooper.idleMainLooper()
            val v = read()
            if (done(v) || System.currentTimeMillis() > end) return v
            Thread.sleep(POLL)
        }
    }

    private val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))

    @Test
    fun `F1-12 My foods from Add food on an earlier day logs onto that day`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = MyFoodsViewModel(SavedStateHandle(mapOf("slot" to "LUNCH", "day" to past)), library, undo)
        made += vm
        watch.launch { vm.state.collect {} }
        vm.open(r)
        settle({ vm.state.value.step }) { it != null }
        vm.log()
        assertThat(settle({ vm.state.value.logged }) { it }).isTrue()
        val e = runBlocking { t.db.foodEntryDao().all().single() }
        assertThat(e.logicalDay).isEqualTo(past)
        assertThat(e.mealSlot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `F1-12 a food made from the label on an earlier day is logged onto that day`() {
        val vm = MyFoodEditViewModel(
            SavedStateHandle(mapOf("barcode" to "729", "slot" to "SNACK", "day" to past)),
            library,
            undo,
        )
        vm.edit { copy(name = "Bar", kcal = "200", per100 = false, servingGrams = "40", eatenGrams = "40") }
        vm.save()
        assertThat(settle({ vm.state.value.done }) { it }).isTrue()
        val e = runBlocking { t.db.foodEntryDao().all().single() }
        assertThat(e.logicalDay).isEqualTo(past)
    }

    @Test
    fun `F1-12 Add food and the barcode miss pass their day on`() {
        val app = java.io.File("src/main/kotlin/app/kalil/ui/KalilApp.kt").readText()
        assertThat(app).contains("MyFoodsDest(slot = slot?.name, day = day)")
        assertThat(app).contains("MyFoodEditDest(barcode = code, slot = slot, day = barcodeDay)")
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val POLL = 10L
    }
}
