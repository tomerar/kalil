package app.kalil.ui.library

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.testLocal
import app.kalil.data.testUsualNow
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import app.kalil.food.UndoEvents
import app.kalil.food.UsualFood
import app.kalil.ui.settings.DismissedFood
import app.kalil.ui.settings.DismissedFoodsList
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** 006 T507 (A-6, A-10, A-15, A-24): My foods and the ingredient picker use FoodSearch; edit in place; suggest again. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T507MyFoodsBankTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private val local = testLocal()
    private val appleId = BankFoods.promotedId("apple")

    @After fun close() = t.close()

    private fun <T> settle(read: () -> T, done: (T) -> Boolean): T {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            ShadowLooper.idleMainLooper()
            val v = read()
            if (done(v) || System.currentTimeMillis() > end) return v
            Thread.sleep(20)
        }
    }

    private fun promoteApple() = runBlocking {
        library.logBank(TestBank.food("apple"), false, FoodAmount.Portion("medium", 1.0))
    }

    @Test
    fun `F36_E3 edit a promoted food in My foods - becomes OWNER, keeps its link, shows Your values (A-15, A-24)`() {
        promoteApple()
        val bank = TestBank.bank()
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("id" to appleId, "kind" to "FOOD")), library, undo, bank)
        vm.start()
        assertThat(settle({ vm.state.value.source }) { it != null }).isEqualTo(FoodValuesSource.MOH)
        settle({ vm.state.value.form.name }) { it.isNotEmpty() }
        vm.edit { copy(kcal = "60") }
        vm.save()
        settle({ vm.state.value.done }) { it }
        val rows = runBlocking { t.db.libraryFoodDao().all() }
        assertThat(rows).hasSize(1) // edited in place, no copy
        val row = rows.single()
        assertThat(row.id).isEqualTo(appleId)
        assertThat(row.origin).isEqualTo(FoodOrigin.OWNER)
        assertThat(row.kcalPerServing).isEqualTo(60.0)
        assertThat(MyFoods.bankLink(row)).isEqualTo("apple")
        val again = MyFoodEditViewModel(SavedStateHandle(mapOf("id" to appleId, "kind" to "FOOD")), library, undo, bank)
        again.start()
        assertThat(settle({ again.state.value.source }) { it != null }).isEqualTo(FoodValuesSource.YOURS)
        // and a later bank log of it is a use of his row, never a rewrite
        runBlocking { library.logBank(TestBank.food("apple"), false, FoodAmount.Grams(100.0)) }
        assertThat(runBlocking { t.db.libraryFoodDao().get(appleId)!!.kcalPerServing }).isEqualTo(60.0)
    }

    @Test
    fun `T507 the ingredient picker adds a bank food by value - nothing promoted (A-6)`() {
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "RECIPE")), library, undo, TestBank.bank())
        vm.onQuery("lentils")
        val found = settle({ vm.state.value.suggestions }) { it.isNotEmpty() }
        val lentils = found.first { it.name == "Cooked lentils" }
        vm.pick(lentils)
        val part = settle({ vm.state.value.form.parts }) { it.isNotEmpty() }.single()
        assertThat(part.name).isEqualTo("Cooked lentils")
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).isEmpty()
    }

    @Test
    fun `T507 My foods search is FoodSearch - a defective spelling finds his food`() {
        runBlocking { library.logBank(TestBank.food("cottage-5"), true, FoodAmount.Grams(100.0)) }
        val vm = MyFoodsViewModel(SavedStateHandle(), library, undo, local)
        val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { vm.state.collect {} }
        vm.onQuery("קטג")
        assertThat(settle({ vm.state.value.foods.map { it.name } }) { it.isNotEmpty() }).containsExactly("קוטג׳ 5%")
        job.cancel()
    }

    @Test
    fun `F35_R1 dont suggest - hidden, logging does not bring it back, suggest again in My foods does (A-10)`() {
        repeat(3) { promoteApple() }
        val source = testUsualNow(t, food, local = local)

        fun usual() = runBlocking { source.picks(MealSlot.LUNCH) }.filterIsInstance<UsualFood.Mine>().map { it.food.id }
        assertThat(usual()).contains(appleId)
        runBlocking { local.setDismissed(appleId, true) }
        assertThat(usual()).doesNotContain(appleId)
        promoteApple() // logging it again
        assertThat(usual()).doesNotContain(appleId)
        val vm = MyFoodsViewModel(SavedStateHandle(), library, undo, local)
        assertThat(settle({ vm.state.value.dismissed }) { it.isNotEmpty() }.let { vm.state.value }).isNotNull()
        val row = runBlocking { library.observeMyFoods().first().single() }
        vm.suggestAgain(row)
        settle({ runBlocking { local.dismissedFoods() } }) { it.isEmpty() }
        assertThat(usual()).contains(appleId)
    }

    @Test
    fun `T507 Settings lists the dismissed foods - a tap suggests one again (A-10)`() {
        var restored: String? = null
        compose.setContent {
            KalilTheme { DismissedFoodsList(listOf(DismissedFood("apple", "Apple"))) { restored = it } }
        }
        compose.onNodeWithText("Not suggested").assertExists()
        compose.onNodeWithText("Apple").performClick()
        assertThat(restored).isEqualTo("apple")
    }
}
