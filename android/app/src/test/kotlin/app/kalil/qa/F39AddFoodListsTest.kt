package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.testAddFood
import app.kalil.data.testLocal
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.add.AddFilter
import app.kalil.ui.add.AddFoodUiState
import app.kalil.ui.add.AddFoodViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/** 007 F39 G3/G4, F37 U1 — Add food's two sections, the filters and the one-time hint (T524). */
@RunWith(AndroidJUnit4::class)
class F39AddFoodListsTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** B41: the state collectors this test starts — cancelled before Main is reset, never left for the next test. */
    private val watch = CoroutineScope(Dispatchers.Main + SupervisorJob())

    /** B41: each view model made here — stopped before Main is reset (see [close]). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /**
     * B41: the collectors and the view models' work used to outlive the test (an unscoped `CoroutineScope(Main)`):
     * resumed on Main while the next test set it, they fail that test ("Dispatchers.Main is used concurrently with
     * setting it", as in T508) — so they end here, before Main is reset and the database closes.
     */
    @After fun close() {
        watch.cancel()
        app.kalil.ui.today.stopViewModels(made)
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm(local: app.kalil.data.local.DeviceLocalStore = testLocal()): AddFoodViewModel =
        testAddFood(
            SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
            library,
            UndoEvents(),
            food,
            t,
            local = local,
        )
            .also { v ->
                made += v
                watch.launch { v.state.collect {} }
            }

    private fun AddFoodViewModel.await(check: (AddFoodUiState) -> Boolean): AddFoodUiState {
        val end = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper()
            if (check(state.value)) return state.value
            Thread.sleep(20)
        }
        return runBlocking { withTimeout(1) { state.first(check) } }
    }

    private fun food(name: String, star: Boolean = false) = runBlocking {
        library.saveFood(
            MyFoodDraft(
                FoodDefinition(name, FoodBasis.PER_100G, 100.0, Nutrients(100.0, 1.0, 1.0, 1.0)),
                favorite = star,
            ),
        )!!
    }

    @Test
    fun `F39_G3 before typing - usual now, then Yours with the starred first, nothing twice`() {
        val toast = food("Toast")
        repeat(3) { runBlocking { library.logMyFood(toast.id, FoodAmount.Grams(40.0), MealSlot.LUNCH) } }
        val granola = food("Granola", star = true)
        val oats = food("Oats", star = true)
        val v = vm()
        val s = v.await { (it.usual.map { u -> u.entity.id } + it.mine.map { m -> m.id }).toSet().size >= 3 }
        val usualIds = s.usual.map { it.entity.id }
        val mineIds = s.mine.map { it.id }
        assertThat(mineIds).containsNoneIn(usualIds) // never repeated (FR-M20)
        assertThat((usualIds + mineIds).toSet()).containsAtLeast(toast.id, granola.id, oats.id)
        assertThat(s.mine.first().favorite).isTrue() // ★ first
        assertThat(s.mine.size).isAtMost(AddFoodViewModel.MINE_SHOWN)
    }

    @Test
    fun `F39_G4 while typing - meals and recipes shows only those, basics only the bank, Yours only his`() {
        food("Lentils")
        runBlocking {
            library.saveRecipe(
                null,
                "Lentil soup",
                listOf(LibraryComponent("Lentils", 200.0, 230.0, 18.0, 40.0, 1.0)),
                800.0,
            )
            library.saveMeal(
                "Lentil plate",
                listOf(
                    LibraryComponent("A", 10.0, 10.0, 0.0, 0.0, 0.0),
                    LibraryComponent("B", 10.0, 10.0, 0.0, 0.0, 0.0),
                ),
            )
        }
        val v = vm()
        v.onQuery("lentil")
        val all = v.await { it.results.size == 3 }
        assertThat(all.filter).isEqualTo(AddFilter.ALL)
        v.onFilter(AddFilter.MEALS)
        val meals = v.await { it.filter == AddFilter.MEALS && it.results.size == 2 }
        assertThat(meals.results.map { it.name }).containsExactly("Lentil soup", "Lentil plate")
        assertThat(meals.bank).isEmpty()
        v.onFilter(AddFilter.BASICS)
        val basics = v.await { it.filter == AddFilter.BASICS && it.results.isEmpty() && it.bank.isNotEmpty() }
        assertThat(basics.moreBank).isEqualTo(0) // uncapped (A-13)
        v.onFilter(AddFilter.YOURS)
        val yours = v.await { it.filter == AddFilter.YOURS && it.results.size == 3 }
        assertThat(yours.bank).isEmpty()
    }

    @Test
    fun `A-13 the filter is kept with the query across a process death`() {
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        testAddFood(handle, library, UndoEvents(), food, t).also { made += it }.apply {
            onQuery("lentil")
            onFilter(AddFilter.BASICS)
        }
        val back =
            testAddFood(
                SavedStateHandle(
                    handle.keys().associateWith {
                        handle.get<Any?>(it)
                    },
                ),
                library,
                UndoEvents(),
                food,
                t,
            ).also { made += it }
        assertThat(back.state.value.filter).isEqualTo(AddFilter.BASICS)
        assertThat(back.state.value.query).isEqualTo("lentil")
    }

    @Test
    fun `F37_U1 the type-calories hint shows the first time Add food opens, once only`() {
        val local = testLocal()
        assertThat(vm(local).await { it.hint }.hint).isTrue()
        val again = vm(local)
        ShadowLooper.idleMainLooper()
        Thread.sleep(200)
        ShadowLooper.idleMainLooper()
        assertThat(again.state.value.hint).isFalse()
    }

    @Test
    fun `F37_B1 F37_E1 the quick row follows the number rules`() {
        val v = vm()
        listOf("0", "2501", "99999", "-5", "3.5.1", "350g", "350 גרם").forEach { q ->
            v.onQuery(q)
            assertThat(v.await { it.query == q }.quick).isNull()
        }
        listOf("350 קק״ל" to 350, " 350 " to 350, "2500" to 2500).forEach { (q, n) ->
            v.onQuery(q)
            assertThat(v.await { it.query == q }.quick).isEqualTo(n)
        }
    }

    @Test
    fun `F39_R1 change the meal, log, then Undo - nothing is left in either meal`() {
        val undo = UndoEvents()
        val v = testAddFood(SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)), library, undo, food, t)
            .also { x ->
                made += x
                watch.launch { x.state.collect {} }
            }
        v.onSlot(MealSlot.DINNER) // the compact form's change (FR-M23)
        v.onQuery("350")
        v.await { it.quick == 350 }
        v.logQuickKcal("Quick calories")
        val event = run {
            val end = System.currentTimeMillis() + 10_000
            var e: app.kalil.food.UndoEvent? = null
            while (e == null && System.currentTimeMillis() < end) {
                ShadowLooper.idleMainLooper()
                e = undo.flow.replayCache.lastOrNull()
                Thread.sleep(20)
            }
            e!!
        }
        val logged = runBlocking { food.get(event.entryId)!! }
        assertThat(logged.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(runBlocking { food.undo(event) }).isTrue()
        val live = runBlocking { t.db.foodEntryDao().all() }.filter { it.deletedAt == null }
        assertThat(live).isEmpty()
    }
}
