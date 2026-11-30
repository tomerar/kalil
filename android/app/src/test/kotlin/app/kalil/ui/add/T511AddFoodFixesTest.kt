package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.testAddFood
import app.kalil.data.testLocal
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvents
import app.kalil.ui.library.FoodValuesSource
import app.kalil.ui.library.MyFoodEditViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/** 006 T511 review fixes in Add food and the ingredient picker (findings 6, 7, 11). */
@RunWith(AndroidJUnit4::class)
class T511AddFoodFixesTest {
    private val t = TestDb() // 13:00 Bangkok: lunch
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()
    private val local = testLocal()
    private val appleId = BankFoods.promotedId("apple")

    @After fun close() {
        repeat(3) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(100)
        }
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

    private fun vm(slot: MealSlot = MealSlot.LUNCH) =
        testAddFood(SavedStateHandle(mapOf("slot" to slot.name)), library, undo, food, t, local = local)

    @Test
    fun `T511 finding 11 an already-promoted food's amount step shows its source - the bank's, then Your values`() {
        runBlocking { library.logBank(TestBank.food("apple"), false, FoodAmount.Grams(100.0)) }
        val vm = vm()
        val sub = CoroutineScope(Dispatchers.Main).launch { vm.state.collect {} }
        vm.open(runBlocking { library.get(appleId)!! })
        assertThat(settle({ vm.state.value.stepSource }) { it != null }).isEqualTo(FoodValuesSource.MOH)
        vm.dismissStep()
        // he edited it: his values
        runBlocking {
            val row = t.db.libraryFoodDao().get(appleId)!!
            t.db.libraryFoodDao().upsert(row.copy(origin = FoodOrigin.OWNER, kcalPerServing = 60.0))
        }
        vm.open(runBlocking { library.get(appleId)!! })
        assertThat(settle({ vm.state.value.stepSource }) { it == FoodValuesSource.YOURS })
            .isEqualTo(FoodValuesSource.YOURS)
        sub.cancel()
    }

    @Test
    fun `T511 finding 7 a new slot cancels the running usual-now job - only the new slot's suggestions land`() {
        val vm = vm()
        val first = vm.usualJob
        vm.onSlot(MealSlot.SNACK)
        assertThat(first!!.isCancelled || first.isCompleted).isTrue()
        val second = vm.usualJob
        vm.onSlot(MealSlot.BREAKFAST)
        assertThat(second!!.isCancelled || second.isCompleted).isTrue()
        val sub = CoroutineScope(Dispatchers.Main).launch { vm.state.collect {} }
        val breakfast = TestBank.foods.filter { it.coldRank(MealSlot.BREAKFAST) != null }
            .sortedBy { it.coldRank(MealSlot.BREAKFAST) }.map { it.id }.take(6)
        val shown = settle({ vm.state.value.usual.mapNotNull { (it as? FoodPick.Bank)?.food?.id } }) { it == breakfast }
        assertThat(shown).isEqualTo(breakfast)
        sub.cancel()
    }

    @Test
    fun `T511 finding 6 the ingredient picker names a bank food in the language on screen, not the JVM default`() {
        val vm = MyFoodEditViewModel(SavedStateHandle(mapOf("kind" to "RECIPE")), library, undo, TestBank.bank())
        vm.setHebrew(true) // the screen is Hebrew; the JVM default locale is English
        vm.onQuery("lentils")
        val found = settle({ vm.state.value.suggestions }) { it.isNotEmpty() }
        assertThat(found.map { it.name }).contains(TestBank.food("lentils").nameHe)
    }
}
