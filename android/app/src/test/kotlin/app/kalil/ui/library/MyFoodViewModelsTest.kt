package app.kalil.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.MyFoodFilter
import app.kalil.food.UndoEvents
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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

/** T412 / T413 / T415 view models: filters, archive + Undo, amount step, the form's rules and process death. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MyFoodViewModelsTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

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

    /** Lets Room's callbacks and the view model's launches finish. */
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
    private val bread = FoodDefinition(
        "Bread",
        FoodBasis.PER_100G,
        100.0,
        Nutrients(250.0, 9.0, 47.0, 3.0),
        portions = listOf(NamedPortion("Slice", 30.0)),
    )

    private fun list(): MyFoodsViewModel = MyFoodsViewModel(SavedStateHandle(), library, undo).also { vm ->
        made += vm
        // Keep the state flow subscribed (WhileSubscribed).
        watch.launch { vm.state.collect {} }
    }

    @Test
    fun `F25_U1 T412 L6 G23 filter chips and search narrow the list`() {
        runBlocking {
            library.saveFood(MyFoodDraft(rice, favorite = true))
            library.saveFood(MyFoodDraft(bread))
            library.saveRecipe(
                null,
                "Soup",
                listOf(LibraryComponent("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0)),
                2000.0,
            )
        }
        val vm = list()
        assertThat(settle({ vm.state.value.foods.size }) { it == 3 }).isEqualTo(3)
        vm.onFilter(MyFoodFilter.FAVORITES)
        assertThat(settle({ vm.state.value.foods.map { it.name } }) { it.size == 1 }).containsExactly("Rice")
        vm.onFilter(MyFoodFilter.RECIPES)
        assertThat(settle({ vm.state.value.foods.map { it.name } }) { it == listOf("Soup") }).containsExactly("Soup")
        vm.onFilter(MyFoodFilter.ALL)
        vm.onQuery("bre")
        assertThat(settle({ vm.state.value.foods.map { it.name } }) { it == listOf("Bread") }).containsExactly("Bread")
    }

    @Test
    fun `F25_M1 T412 P9 archive offers Undo - Undo puts it back`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = list()
        settle({ vm.state.value.foods }) { it.isNotEmpty() }
        vm.setArchived(r, true)
        assertThat(settle({ vm.state.value.foods }) { it.isEmpty() }).isEmpty()
        // 011 A-10 / D11-05: the archive is one journaled change; its Undo is the change bar's (a revert).
        val group = runBlocking { t.db.changeJournalDao().all().last().groupId }
        assertThat(
            runBlocking { food.changes.revert(group) },
        ).isInstanceOf(app.kalil.data.journal.RevertResult.Reverted::class.java)
        assertThat(settle({ vm.state.value.foods.map { it.id } }) { it.isNotEmpty() }).containsExactly(r.id)
    }

    @Test
    fun `T412 G23 the amount step starts at the last amount and offers the food's units`() {
        val b = runBlocking {
            val b = library.saveFood(MyFoodDraft(bread))!!
            library.logMyFood(b.id, FoodAmount.Portion("Slice", 2.0))
            library.get(b.id)!!
        }
        val vm = list()
        vm.open(b)
        // T407 (owner): the last amount in its own unit — 2 slices (it was shown as 60 g before qty/unit were kept).
        val step = vm.state.let { settle({ it.value.step }) { s -> s?.draft?.unit is AmountUnit.Portion } }!!
        assertThat(step.draft).isEqualTo(AmountDraft(AmountUnit.Portion("Slice"), "2"))
        assertThat(step.units).containsExactly(AmountUnit.Grams, AmountUnit.Portion("Slice")).inOrder()
        assertThat(step.preview!!.kcal).isWithin(1e-9).of(150.0)
        vm.onDraft(AmountDraft(AmountUnit.Portion("Slice"), "3"))
        assertThat(settle({ vm.state.value.step!!.preview!!.kcal }) { it > 200 }).isWithin(1e-9).of(225.0)
        vm.onDraft(AmountDraft(AmountUnit.Grams, "0"))
        assertThat(settle({ vm.state.value.step!!.preview }) { it == null }).isNull()
    }

    @Test
    fun `T412 SM-F-05 a double tap on Log logs once`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = list()
        vm.open(r)
        settle({ vm.state.value.step }) { it != null }
        vm.log()
        vm.log()
        assertThat(settle({ vm.state.value.logged }) { it }).isTrue()
        val entries = runBlocking { t.db.foodEntryDao().all() }
        assertThat(entries).hasSize(1)
    }

    @Test
    fun `T415 L13 a recipe's amount step offers part of the recipe and grams`() {
        val soup = runBlocking {
            library.saveRecipe(
                null,
                "Soup",
                listOf(LibraryComponent("Lentils", 500.0, 1750.0, 125.0, 300.0, 5.0)),
                2000.0,
            )!!
        }
        val vm = list()
        vm.open(soup)
        val step = settle({ vm.state.value.step }) { it != null }!!
        assertThat(step.units).containsExactly(AmountUnit.Share, AmountUnit.Grams).inOrder()
        assertThat(step.preview!!.kcal).isWithin(1e-9).of(437.5) // a quarter by default
        vm.onDraft(AmountDraft(AmountUnit.Grams, "300"))
        assertThat(settle({ vm.state.value.step!!.preview!!.kcal }) { it != 437.5 }).isWithin(1e-9).of(262.5)
    }

    private fun form(vararg args: Pair<String, Any?>) =
        MyFoodEditViewModel(SavedStateHandle(mapOf(*args)), library, undo)

    @Test
    fun `T412 L6 G23 the form is per 100 g by default and refuses a bad portion`() {
        val vm = form("kind" to "FOOD")
        assertThat(vm.state.value.form.per100).isTrue()
        vm.edit { copy(name = "Bread", kcal = "250", portions = listOf(PortionForm("Slice", ""))) }
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.PORTIONS)
        assertThat(vm.state.value.badPortions).containsExactly(0)
        vm.edit { copy(portions = listOf(PortionForm("Slice", "30"))) }
        assertThat(vm.state.value.problem).isNull()
        vm.save()
        assertThat(settle({ vm.state.value.done }) { it }).isTrue()
        val saved = runBlocking { library.observeMyFoods().first().single() }
        assertThat(app.kalil.food.MyFoods.definition(saved).portions).containsExactly(NamedPortion("Slice", 30.0))
    }

    @Test
    fun `F25_B1 T412 L6 a blank name or too many calories is refused with a reason`() {
        val vm = form()
        vm.edit { copy(kcal = "100") }
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.NAME)
        vm.edit { copy(name = "Oil", kcal = "950") }
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.KCAL)
        assertThat(vm.state.value.rejects).isEqualTo(2)
        assertThat(runBlocking { library.observeMyFoods().first() }).isEmpty()
    }

    @Test
    fun `F25_E1 T412 L6 Duplicate and edit saves a new food - the original stays`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = form("id" to r.id, "copy" to true)
        vm.start { "$it (copy)" }
        assertThat(settle({ vm.state.value.form.name }) { it.isNotEmpty() }).isEqualTo("Rice (copy)")
        assertThat(vm.state.value.editing).isFalse()
        vm.edit { copy(kcal = "120") }
        vm.save()
        settle({ vm.state.value.done }) { it }
        val all = runBlocking { library.observeMyFoods().first() }
        assertThat(all.map { it.name to it.kcalPerServing }).containsExactly("Rice" to 130.0, "Rice (copy)" to 120.0)
    }

    @Test
    fun `F25_I1 T412 interruption - what was typed survives process death`() {
        val handle = SavedStateHandle(mapOf("kind" to "FOOD"))
        val vm = MyFoodEditViewModel(handle, library, undo)
        vm.edit { copy(name = "Hummus", kcal = "250") }
        val again = MyFoodEditViewModel(handle, library, undo)
        again.start()
        assertThat(settle({ again.state.value.form.name }) { it.isNotEmpty() }).isEqualTo("Hummus")
        assertThat(again.state.value.form.kcal).isEqualTo("250")
    }

    @Test
    fun `T415 L13 the recipe form - an ingredient from My foods follows its grams, cooked weight required`() {
        val r = runBlocking { library.saveFood(MyFoodDraft(rice))!! }
        val vm = form("kind" to "RECIPE")
        vm.edit { copy(name = "Rice pot") }
        vm.onQuery("ric")
        val found = settle({ vm.state.value.suggestions }) { it.isNotEmpty() }
        vm.pick(found.single { it.id == r.id })
        assertThat(vm.state.value.form.parts.single().kcal).isEqualTo("130")
        vm.onPart(0, vm.state.value.form.parts.single().copy(grams = "500"))
        assertThat(vm.state.value.form.parts.single().kcal).isEqualTo("650")
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.COOKED)
        vm.edit { copy(cookedGrams = "1300") }
        assertThat(vm.state.value.totalPer100!!.kcal).isWithin(1e-9).of(50.0)
        vm.save()
        assertThat(settle({ vm.state.value.done }) { it }).isTrue()
        val pot = runBlocking { library.observeMyFoods().first().single { it.name == "Rice pot" } }
        assertThat(pot.totalGrams).isEqualTo(1300.0)
        assertThat(pot.kcalPerServing).isEqualTo(650.0)
    }

    @Test
    fun `T412 L6 the meal form saves a meal of its parts`() {
        val vm = form("kind" to "MEAL")
        vm.edit { copy(name = "Breakfast", parts = listOf(PartForm("Egg", "100", "140", "12", "1", "10"))) }
        vm.addPart()
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.PARTS)
        assertThat(vm.state.value.badParts).containsExactly(1)
        vm.removePart(1)
        vm.save()
        assertThat(settle({ vm.state.value.done }) { it }).isTrue()
        val meal = runBlocking { library.observeMyFoods().first().single() }
        assertThat(meal.isMeal).isTrue()
        assertThat(meal.kcalPerServing).isEqualTo(140.0)
    }

    @Test
    fun `T413 G30 the label form starts with the barcode only and needs a weight for a portion`() {
        val vm = form("barcode" to "729", "slot" to "SNACK")
        assertThat(vm.state.value.form).isEqualTo(app.kalil.ui.library.MyFoodForm(barcode = "729"))
        vm.edit { copy(name = "Bar", kcal = "200", per100 = false) }
        vm.save()
        assertThat(settle({ vm.state.value.problem }) { it != null }).isEqualTo(FormProblem.BARCODE_WEIGHT)
        vm.edit { copy(servingGrams = "40", eatenGrams = "40") }
        vm.save()
        assertThat(settle({ vm.state.value.done }) { it }).isTrue()
        assertThat(vm.state.value.logged).isTrue()
        val e = runBlocking { t.db.foodEntryDao().all().single() }
        assertThat(e.mealSlot).isEqualTo(app.kalil.core.model.MealSlot.SNACK)
        assertThat(runBlocking { food.get(e.id)!!.kcal }).isWithin(1e-9).of(200.0)
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val POLL = 10L
    }
}
