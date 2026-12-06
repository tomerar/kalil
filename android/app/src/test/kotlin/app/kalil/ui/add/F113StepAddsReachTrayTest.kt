package app.kalil.ui.add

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
import app.kalil.ui.library.MyFoodsViewModel
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.CoroutineScope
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
 * F1-13 (H3-2, FR-H30, ux §9 „Save returns here; the tray updates“): an item saved on a step of the add flow (My
 * foods, manual entry, barcode, the label form, review) returns to Add food's tray — before, only the search's own
 * logs reached it. A log from before the flow opened is not the flow's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class F113StepAddsReachTrayTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** B41: the state collectors this test starts and its view models — ended before Main is reset (see [close]). */
    private val watch = CoroutineScope(Dispatchers.Main + kotlinx.coroutines.SupervisorJob())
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

    private fun until(what: () -> Any?, check: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!check() && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(POLL)
        }
        assertWithMessage("${what()}").that(check()).isTrue()
    }

    private val rice = FoodDefinition("Rice", FoodBasis.PER_100G, 100.0, Nutrients(130.0, 2.7, 28.0, 0.3))

    private fun addFood(): AddFoodViewModel =
        app.kalil.data.testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            library,
            undo,
            food,
            t,
            bank = emptyList(),
        ).also { vm ->
            made += vm
            watch.launch { vm.flow.tray.collect {} }
        }

    /** My foods opened from Add food: open the food, Log (the amount step's default). */
    private fun logFromMyFoods(foodId: app.kalil.data.entity.LibraryFoodEntity) {
        val step = MyFoodsViewModel(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)), library, undo)
        made += step
        watch.launch { step.state.collect {} }
        step.open(foodId)
        until({ step.state.value }) { step.state.value.step != null }
        step.log()
        until({ step.state.value }) { step.state.value.logged }
    }

    @Test
    fun `F1-13 a food logged in My foods from Add food is in the tray when it returns`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = addFood()
        vm.flow.stepOpened() // the route: My foods opened from this flow
        logFromMyFoods(r)
        val entry = runBlocking { t.db.foodEntryDao().all().single() }
        until({ vm.flow.tray.value }) { vm.flow.tray.value.items.map { it.entryId } == listOf(entry.id) }
        assertThat(vm.flow.tray.value.summary!!.count).isEqualTo(1)
        assertThat((vm.flow.tray.value.last as TrayChange.Added).entryIds).containsExactly(entry.id) // „בטל“ on it
    }

    @Test
    fun `F1-13 a log from before Add food opened is not in its tray`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        logFromMyFoods(r) // its Undo is still the bus's replayed event
        val vm = addFood()
        Thread.sleep(TIMEOUT / 10)
        ShadowLooper.idleMainLooper()
        assertThat(vm.flow.tray.value.items).isEmpty()
    }

    /** A lunch logged elsewhere (home's usual chip, a snap's review) — its Undo offered on the shared bus. */
    private fun logElsewhere(day: String? = null) = runBlocking {
        val item = app.kalil.data.repo.NewItem(
            "Toast",
            null,
            120.0,
            4.0,
            20.0,
            2.0,
            app.kalil.core.model.ItemOrigin.MANUAL,
        )
        val out = food.log(
            app.kalil.data.repo.LogRequest(
                app.kalil.core.model.FoodSource.MANUAL,
                listOf(item),
                MealSlot.LUNCH,
                day = day,
            ),
        )
        undo.emit(out)
    }

    private fun assertTrayStaysEmpty(vm: AddFoodViewModel) {
        Thread.sleep(TIMEOUT / 10)
        ShadowLooper.idleMainLooper()
        assertThat(vm.flow.tray.value.items).isEmpty()
        assertThat(vm.flow.tray.value.last).isNull()
    }

    @Test
    fun `BUG-091 R1 a lunch logged on another tab while Add food waits is not in its tray`() {
        val vm = addFood() // Food › „+ הוסף“ (lunch), then the Today tab: the flow's view model stays
        logElsewhere()
        assertTrayStaysEmpty(vm)
    }

    @Test
    fun `BUG-091 R1 once Add food left the back stack, a log is not the flow's step`() {
        val vm = addFood()
        vm.flow.stepOpened()
        vm.flow.stepsClosed() // a tab switch saved the flow away
        logElsewhere()
        assertTrayStaysEmpty(vm)
    }

    @Test
    fun `BUG-091 R1 a step's log for another day is not in today's tray`() {
        val vm = addFood()
        vm.flow.stepOpened()
        val yesterday = runBlocking { java.time.LocalDate.parse(t.dayClock.today()).minusDays(1).toString() }
        logElsewhere(day = yesterday)
        assertTrayStaysEmpty(vm)
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val POLL = 10L
    }
}
