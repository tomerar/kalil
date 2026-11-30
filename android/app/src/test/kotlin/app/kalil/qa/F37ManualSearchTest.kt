package app.kalil.qa

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.FoodOrigin
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.LibraryRepository
import app.kalil.food.Suggestion
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryUiState
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.components.ItemSource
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

/** 007 F37 — manual entry that searches (T522, T523; FR-M01…M04, A-6, A-7). */
@RunWith(AndroidJUnit4::class)
class F37ManualSearchTest {
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val dao = t.db.libraryFoodDao()
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) =
        ManualEntryViewModel(handle, food, library, undo, TestBank.bank()).also { it.setHebrew(true) }

    private suspend fun ManualEntryViewModel.await(check: (ManualEntryUiState) -> Boolean) =
        withContext(Dispatchers.Default) { withTimeout(10_000) { state.first(check) } }

    /** Types [text] into item [i]'s name one character at a time (lesson 1.0.1), as the field sends it. */
    private fun ManualEntryViewModel.type(text: String, i: Int = 0) {
        val start = state.value.items[i].name
        for (c in text) onItem(i, state.value.items[i].copy(name = state.value.items[i].name + c))
        check(state.value.items[i].name == start + text)
    }

    private suspend fun ManualEntryViewModel.suggestions(): List<Suggestion> =
        await { it.suggestFor == 0 && it.suggestions.isNotEmpty() }.suggestions

    /** His apple: the bank's apple, logged once at 1 medium (76 kcal) — a LEARNED, bank-linked row. */
    private suspend fun hisApple() =
        library.logBank(TestBank.food("apple"), true, FoodAmount.Portion("יחידה בינונית", 1.0))!!
            .let { dao.get(BankFoods.promotedId("apple"))!! }

    private suspend fun ManualEntryViewModel.logNow() {
        save()
        await { it.done }
    }

    private suspend fun newest() = food.get(
        t.db.foodEntryDao().all().filter {
            it.source == app.kalil.core.model.FoodSource.MANUAL
        }.maxBy { it.createdAt }.id,
    )!!

    @Test
    fun `F37_G1 typing tav-pe one letter at a time suggests his apple first - a pick fills 1 medium and 76 kcal`() =
        runTest {
            val apple = hisApple()
            val v = vm()
            v.type("ת")
            assertThat(v.state.value.suggestions).isEmpty() // from 2 letters (FR-M01)
            v.type("פ")
            val list = v.suggestions()
            assertThat(list.size).isAtMost(5)
            assertThat(list.first().entity.id).isEqualTo(apple.id)
            assertThat(list.first().mine).isTrue()
            v.onPick(0, list.first())
            val item = v.await { it.items[0].linked }.items[0]
            assertThat(item.name).isEqualTo("תפוח")
            assertThat(item.qty).isEqualTo("1")
            assertThat(item.unit).isEqualTo("יחידה בינונית")
            assertThat(item.kcal.toDouble()).isWithin(0.6).of(76.0)
            assertThat(item.source).isEqualTo(ItemSource.MOH)
            v.logNow()
            val logged = newest().items.single()
            assertThat(logged.libraryFoodId).isEqualTo(apple.id)
            assertThat(logged.kcal).isWithin(0.6).of(76.0)
            assertThat(logged.unit).isEqualTo("יחידה בינונית")
            assertThat(dao.get(apple.id)!!.useCount).isEqualTo(2)
        }

    @Test
    fun `F37_M1 pick then change kcal to 90 - the entry has 90, the LEARNED row keeps 76`() = runTest {
        val apple = hisApple()
        val v = vm()
        v.type("תפ")
        v.onPick(0, v.suggestions().first())
        val picked = v.await { it.items[0].linked }.items[0]
        v.onItem(0, picked.copy(kcal = "90"))
        assertThat(v.state.value.items[0].typed).isTrue()
        assertThat(v.state.value.items[0].source).isEqualTo(ItemSource.EDITED)
        assertThat(v.state.value.items[0].pickId).isEqualTo(apple.id) // the link stays for identity
        v.logNow()
        assertThat(newest().items.single().kcal).isEqualTo(90.0)
        val row = dao.get(apple.id)!!
        assertThat(row.kcalPerServing).isEqualTo(apple.kcalPerServing)
        assertThat(row.basis).isEqualTo(apple.basis)
        assertThat(dao.all().count { it.deletedAt == null }).isEqualTo(1)
    }

    @Test
    fun `F37_M2 pick, then clear the name and type a new one - no link, a plain manual item`() = runTest {
        hisApple()
        val v = vm()
        v.type("תפ")
        v.onPick(0, v.suggestions().first())
        v.await { it.items[0].linked }
        v.onItem(0, v.state.value.items[0].copy(name = ""))
        assertThat(v.state.value.items[0].linked).isFalse()
        v.type("תפוח ירוק")
        assertThat(v.state.value.items[0].linked).isFalse()
        v.logNow()
        val item = newest().items.single()
        assertThat(item.name).isEqualTo("תפוח ירוק")
        // a plain manual item is learned as before (006 T508): its own row
        assertThat(dao.get(item.libraryFoodId!!)!!.name).isEqualTo("תפוח ירוק")
    }

    @Test
    fun `A-6 a name edited away from the pick drops the link, an equal name by niqqud keeps it`() = runTest {
        hisApple()
        val v = vm()
        v.type("תפ")
        v.onPick(0, v.suggestions().first())
        v.await { it.items[0].linked }
        v.onItem(0, v.state.value.items[0].copy(name = "תַּפּוּחַ"))
        assertThat(v.state.value.items[0].linked).isTrue()
        v.onItem(0, v.state.value.items[0].copy(name = "תפוח אדמה"))
        assertThat(v.state.value.items[0].linked).isFalse()
    }

    @Test
    fun `F37_E2 two bank foods picked in one entry - two promoted rows, one use each - a second log, no duplicate`() =
        runTest {
            suspend fun logBoth() {
                val v = vm()
                v.type("תפוח")
                v.onPick(
                    0,
                    v.suggestions().first {
                        it.key == "bank:apple" ||
                            it.entity.id == BankFoods.promotedId("apple")
                    },
                )
                v.await { it.items[0].linked }
                v.addItem()
                v.onItem(1, v.state.value.items[1].copy(name = "בננה"))
                val banana = v.await { it.suggestFor == 1 && it.suggestions.isNotEmpty() }.suggestions
                v.onPick(1, banana.first { it.key == "bank:banana" || it.entity.id == BankFoods.promotedId("banana") })
                v.await { it.items[1].linked }
                v.logNow()
            }
            logBoth()
            val apple = dao.get(BankFoods.promotedId("apple"))!!
            val banana = dao.get(BankFoods.promotedId("banana"))!!
            assertThat(apple.useCount).isEqualTo(1)
            assertThat(banana.useCount).isEqualTo(1)
            assertThat(apple.origin).isEqualTo(FoodOrigin.LEARNED)
            assertThat(newest().items.map { it.libraryFoodId }).containsExactly(apple.id, banana.id)
            logBoth()
            assertThat(dao.all().count { it.deletedAt == null }).isEqualTo(2)
            assertThat(dao.get(apple.id)!!.useCount).isEqualTo(2)
        }

    @Test
    fun `A-7 a portion chip after a pick rescales from the food, after a typed value it scales his values`() = runTest {
        hisApple()
        val v = vm()
        v.type("תפ")
        v.onPick(0, v.suggestions().first())
        v.await { it.items[0].linked }
        v.onAmount(0, "2", "יחידה בינונית")
        val two = v.await { it.items[0].qty == "2" }.items[0]
        assertThat(two.kcal.toDouble()).isWithin(1.0).of(152.9)
        assertThat(two.grams).isEqualTo("294")
        v.onAmount(0, "100", "g")
        assertThat(v.await { it.items[0].unit == "g" }.items[0].kcal).isEqualTo("52")
        v.onItem(0, v.state.value.items[0].copy(kcal = "60"))
        v.onAmount(0, "200", "g")
        assertThat(v.await { it.items[0].qty == "200" }.items[0].kcal).isEqualTo("120")
    }

    @Test
    fun `F37_I1 the typed name and the pick survive a process death - suggestions come back as he types`() = runTest {
        hisApple()
        val handle = SavedStateHandle()
        val v = vm(handle)
        v.type("תפ")
        v.onPick(0, v.suggestions().first())
        v.await { it.items[0].linked }
        val back = vm(handle)
        assertThat(back.state.value.items[0].name).isEqualTo("תפוח")
        assertThat(back.state.value.items[0].linked).isTrue()
        assertThat(back.state.value.items[0].units).isNotEmpty()
    }

    @Test
    fun `F37_B2 a name with no kcal is refused with the kcal field marked - kcal alone is valid, Quick calories`() =
        runTest {
            val v = vm()
            v.setQuickName("קלוריות מהירות")
            v.type("מרק")
            v.save()
            assertThat(v.state.value.invalid).containsExactly(0)
            assertThat(
                app.kalil.ui.add.itemProblem(v.state.value.items[0]),
            ).isEqualTo(app.kalil.ui.add.ItemProblem.KCAL)
            assertThat(t.db.foodEntryDao().all()).isEmpty()
            v.onItem(0, ItemForm(kcal = "350"))
            v.logNow()
            val item = newest().items.single()
            assertThat(item.name).isEqualTo("קלוריות מהירות")
            assertThat(item.kcal).isEqualTo(350.0)
            assertThat(item.grams).isNull()
            assertThat(item.proteinG + item.carbsG + item.fatG).isEqualTo(0.0)
        }

    @Test
    fun `A-5 an unnamed kcal-only item is never learned - no library row named Quick calories`() = runTest {
        val v = vm()
        v.setQuickName("Quick calories")
        v.onItem(0, ItemForm(kcal = "200"))
        v.logNow()
        assertThat(dao.all()).isEmpty()
        // a named kcal-only item is a normal manual item (learned)
        val named = vm()
        named.onItem(0, ItemForm(name = "עוגה", kcal = "300"))
        named.logNow()
        assertThat(dao.all().map { it.name }).containsExactly("עוגה")
    }

    @Test
    fun `A-5 save to My foods needs a name - an unnamed kcal-only item is marked, nothing saved`() = runTest {
        val v = vm()
        v.onItem(0, ItemForm(kcal = "200"))
        v.onSaveToMyFoods(true)
        v.save()
        assertThat(v.state.value.invalid).containsExactly(0)
        assertThat(t.db.foodEntryDao().all()).isEmpty()
    }

    @Test
    fun `FR-M05 A-14 the name or the kcal typed in Add food arrive prefilled`() = runTest {
        assertThat(vm(SavedStateHandle(mapOf("name" to "מרק של אמא"))).state.value.items.single().name)
            .isEqualTo("מרק של אמא")
        val k = vm(SavedStateHandle(mapOf("kcal" to "350"))).state.value.items.single()
        assertThat(k.kcal).isEqualTo("350")
        assertThat(k.name).isEmpty()
    }

    @Test
    fun `F37_R2 a picked bank food whose bank can't be read - Log ends with a kind error, never stuck, nothing written`() =
        runTest {
            val form = listOf(
                ItemForm(name = "תפוח", grams = "182", kcal = "95", bankId = "apple", qty = "1", unit = "g"),
            )
            val handle = SavedStateHandle(
                mapOf("form" to kotlinx.serialization.json.Json.encodeToString(form)),
            )
            val broken = app.kalil.food.FoodBank { throw java.io.IOException("asset gone") }
            val v = ManualEntryViewModel(handle, food, library, undo, broken).also { it.setHebrew(true) }
            assertThat(v.state.value.items.single().bankId).isEqualTo("apple")
            v.save()
            val s = v.await { it.failed }
            assertThat(s.saving).isFalse()
            assertThat(s.done).isFalse()
            assertThat(t.db.foodEntryDao().all()).isEmpty() // never an item linked to a row that doesn't exist
            assertThat(dao.all()).isEmpty()
        }
}
