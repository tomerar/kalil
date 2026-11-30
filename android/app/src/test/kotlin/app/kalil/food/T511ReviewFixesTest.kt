package app.kalil.food

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.food.search.SearchFood
import app.kalil.core.model.FoodOrigin
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.testLocal
import app.kalil.data.testUsualNow
import app.kalil.ui.library.MyFoodsViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper

/** 006 T511 review fixes: bank ownership, dismissal keys, promotion of a tombstone, learn by alias. */
@RunWith(AndroidJUnit4::class)
class T511ReviewFixesTest {
    private val t = TestDb() // 13:00 Bangkok: lunch
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val local = testLocal()
    private val dao = t.db.libraryFoodDao()
    private val appleId = BankFoods.promotedId("apple")

    @After fun close() = t.close()

    private fun logBank(id: String, slot: MealSlot? = null) = runBlocking {
        library.logBank(TestBank.food(id), true, FoodAmount.Grams(100.0), slot)!!
    }

    private fun picks(slot: MealSlot) = runBlocking { testUsualNow(t, food, local = local).picks(slot, limit = 50) }

    private fun mine(slot: MealSlot) = picks(slot).filterIsInstance<UsualFood.Mine>().map { it.food.id }

    private fun basics(slot: MealSlot) = picks(slot).filterIsInstance<UsualFood.Basic>().map { it.food.id }

    @Test
    fun `T511 finding 1 usual now - his promoted roasted almonds no longer hide the almonds basic`() {
        assertThat(basics(MealSlot.SNACK)).contains("almonds")
        logBank("almonds-roasted", MealSlot.LUNCH) // alias שקדים = the almonds' name
        assertThat(basics(MealSlot.SNACK)).contains("almonds")
        logBank("almonds", MealSlot.LUNCH)
        assertThat(basics(MealSlot.SNACK)).doesNotContain("almonds") // his own row now stands for it
    }

    @Test
    fun `T511 finding 2 a basic dismissed by its bank id stays away after he logs it (A-10)`() {
        runBlocking { local.setDismissed("apple", true) } // Add food / Today dismiss a Basic by its bank id
        repeat(3) { logBank("apple") }
        assertThat(mine(MealSlot.LUNCH)).doesNotContain(appleId)
        assertThat(basics(MealSlot.SNACK)).doesNotContain("apple")
    }

    @Test
    fun `T511 finding 2 a promoted food dismissed by its library id keeps its basic away once the row is gone`() {
        val out = logBank("apple") as LogOutcome.Logged
        runBlocking { local.setDismissed(appleId, true) } // dismissed as his food
        assertThat(runBlocking { food.undo(out.undo) }).isTrue() // the row is a tombstone again
        assertThat(basics(MealSlot.SNACK)).doesNotContain("apple")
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
    fun `T511 D6-03 My foods - suggest again shows for a row whose bank link is dismissed and clears both keys`() {
        runBlocking { local.setDismissed("apple", true) }
        logBank("apple")
        runBlocking { local.setDismissed(appleId, true) }
        val row = runBlocking { dao.get(appleId)!! }
        assertThat(MyFoods.dismissKeys(row)).containsExactly(appleId, "apple")
        val vm = MyFoodsViewModel(SavedStateHandle(), library, app.kalil.food.UndoEvents(), local)
        vm.suggestAgain(row)
        assertThat(settle({ runBlocking { local.dismissedFoods() } }) { it.isEmpty() }).isEmpty()
    }

    @Test
    fun `T511 finding 8 a tombstoned promoted row comes back with the bank's values, like the logged item`() {
        val out = logBank("apple") as LogOutcome.Logged
        runBlocking {
            food.undo(out.undo)
            // a tombstone that carries his edited values (he made it his, then deleted it)
            val row = dao.get(appleId)!!
            dao.upsert(row.copy(kcalPerServing = 90.0, origin = FoodOrigin.OWNER, name = "תפוח שלי"))
        }
        assertThat(runBlocking { dao.get(appleId)!!.deletedAt }).isNotNull()
        val again = logBank("apple")
        val row = runBlocking { dao.get(appleId)!! }
        val item = runBlocking { food.get(again.entryId)!!.items.single() }
        assertThat(row.deletedAt).isNull()
        assertThat(row.kcalPerServing).isEqualTo(52.0)
        assertThat(row.origin).isEqualTo(FoodOrigin.LEARNED)
        assertThat(row.name).isEqualTo("תפוח")
        assertThat(item.kcal).isWithin(0.01).of(52.0)
    }

    @Test
    fun `T511 finding 9 Claude's Apple is a use of his promoted apple, not a second row`() {
        logBank("apple")
        runBlocking {
            val item = NewItem("Apple", 150.0, 78.0, 0.4, 17.0, 0.3, ItemOrigin.AI)
            food.log(LogRequest(FoodSource.CLAUDE, listOf(item), learn = true))
        }
        val rows = runBlocking { dao.all() }
        assertThat(rows.map { it.id }).containsExactly(appleId)
        assertThat(rows.single().useCount).isEqualTo(2)
        assertThat(rows.single().kcalPerServing).isEqualTo(52.0) // A-1: never rewritten
    }

    @Test
    fun `T511 finding 1 index - his promoted dill leaves fennel in search`() {
        logBank("dill")
        val rows = runBlocking { dao.all() }
        val index = FoodSearch(rows.map { SearchFood(it.id, it.name, MyFoods.aliases(it.aliasesJson)) }, TestBank.foods)
        assertThat(index.search("שומר", 0).bank.map { it.id }).contains("fennel")
    }
}
