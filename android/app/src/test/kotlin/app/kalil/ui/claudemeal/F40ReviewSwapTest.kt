package app.kalil.ui.claudemeal

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.data.TestBank
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.ui.add.ItemPick
import app.kalil.ui.add.withSwap
import app.kalil.ui.add.withUnswap
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/** 007 F40 M1/R1 (T529, FR-M27, A-18): the Claude review's item editor swaps an item for his food, with Undo. */
@RunWith(AndroidJUnit4::class)
class F40ReviewSwapTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After fun close() {
        scope.cancel()
        t.close()
    }

    private val chicken =
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,\"slot\":\"lunch\"," +
            "\"items\":[{\"name\":\"עוף\",\"grams\":150,\"kcal\":300,\"proteinG\":40," +
            "\"carbsG\":0,\"fatG\":15,\"confidence\":0.8}," +
            "{\"name\":\"אורז\",\"grams\":100,\"kcal\":130,\"proteinG\":3," +
            "\"carbsG\":28,\"fatG\":0.3,\"confidence\":0.9}]}\n```"

    private fun vm(handle: SavedStateHandle = SavedStateHandle()): ClaudeMealViewModel {
        val settings = SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") },
        )
        val inbox = ClaudeMealInbox().apply { put(chicken) }
        return ClaudeMealViewModel(
            handle,
            inbox,
            food,
            settings,
            t.dayClock,
            UndoEvents(),
            app.kalil.claude.testSnapLoop(),
            library,
            TestBank.bank(),
        ).also { it.setHebrew(true) }
    }

    /** His roast chicken breast: per 100 g, 165 kcal. */
    private fun his() = runBlocking {
        library.saveFood(
            MyFoodDraft(FoodDefinition("חזה עוף צלוי", FoodBasis.PER_100G, 100.0, Nutrients(165.0, 31.0, 0.0, 3.6))),
        )!!
    }

    private var content = false

    private fun loaded(v: ClaudeMealViewModel) {
        if (!content) compose.setContent { KalilTheme { androidx.compose.foundation.layout.Box {} } }
        content = true
        compose.eventually { !v.state.value.loading && v.state.value.review.items.size == 2 }
    }

    @Test
    fun `F40_M1 swap Claude's chicken for his roast chicken - Undo restores Claude's, Confirm saves the swap`() {
        val mine = his()
        val v = vm()
        loaded(v)
        val s = runBlocking { v.suggestions("חזה עוף") }.first { it.entity.id == mine.id }
        val item = ItemPick.swapItem(s.entity, 150.0)!!
        assertThat(item.kcal).isWithin(0.01).of(247.5) // his values for Claude's 150 g
        v.swap(0, s, item)
        val swapped = v.state.value.review.items[0]
        assertThat(swapped.item.name).isEqualTo("חזה עוף צלוי")
        assertThat(swapped.matchedLibraryId).isEqualTo(mine.id)
        assertThat(swapped.orig!!.item.kcal).isEqualTo(300.0)
        v.unswap(0) // the editor's Undo
        assertThat(v.state.value.review.items[0].item.kcal).isEqualTo(300.0)
        assertThat(v.state.value.review.items[0].matchedLibraryId).isNull()
        assertThat(runBlocking { t.db.foodEntryDao().all() }).isEmpty() // nothing before Confirm
        v.swap(0, s, item)
        compose.runOnIdle { v.confirm("Oil") }
        compose.eventually { runBlocking { t.db.foodItemDao().all() }.size == 2 }
        val items = runBlocking { t.db.foodItemDao().all() }
        val c = items.single { it.name == "חזה עוף צלוי" }
        assertThat(c.kcal).isWithin(0.01).of(247.5)
        assertThat(c.libraryFoodId).isEqualTo(mine.id)
        // A-1 / A-6: his row is not rewritten by the swap (one use); the unswapped rice is learned as before
        val row = runBlocking { t.db.libraryFoodDao().get(mine.id)!! }
        assertThat(row.kcalPerServing).isEqualTo(165.0)
        assertThat(row.useCount).isEqualTo(1)
        assertThat(runBlocking { t.db.libraryFoodDao().all() }.map { it.name }).contains("אורז")
    }

    @Test
    fun `F40_R1 process death after a swap - the restored review keeps the swapped item and Claude's values`() {
        val mine = his()
        val handle = SavedStateHandle()
        val v = vm(handle)
        loaded(v)
        val s = runBlocking { v.suggestions("חזה עוף") }.first { it.entity.id == mine.id }
        v.swap(0, s, ItemPick.swapItem(s.entity, 150.0)!!)
        val back = vm(SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) }))
        loaded(back)
        val r = back.state.value.review.items[0]
        assertThat(r.item.name).isEqualTo("חזה עוף צלוי")
        assertThat(r.matchedLibraryId).isEqualTo(mine.id)
        assertThat(r.orig!!.item.name).isEqualTo("עוף")
        back.unswap(0)
        assertThat(back.state.value.review.items[0].item.kcal).isEqualTo(300.0)
    }

    @Test
    fun `A-18 a bank food swap is promoted on Confirm, linked and never learned`() {
        val v = vm()
        loaded(v)
        val s = runBlocking { v.suggestions("תפוח") }.first { it.bank?.id == "apple" }
        v.swap(1, s, ItemPick.swapItem(s.entity, 150.0)!!)
        compose.runOnIdle { v.confirm("Oil") }
        compose.eventually { runBlocking { t.db.foodItemDao().all() }.size == 2 }
        val row = runBlocking { t.db.libraryFoodDao().get(app.kalil.food.BankFoods.promotedId("apple"))!! }
        assertThat(row.useCount).isEqualTo(1)
        assertThat(row.kcalPerServing).isEqualTo(52.0)
        assertThat(
            runBlocking {
                t.db.foodItemDao().all()
            }.single { it.libraryFoodId == row.id }.kcal,
        ).isWithin(0.01).of(78.0)
    }

    @Test
    fun `F40_R2 Undo of a swap restores the whole item - amount, English name, confidence flag and match, saved state too`() {
        val claude = app.kalil.ui.add.ReviewItem(
            app.kalil.core.food.NutritionItem("עוף", 150.0, 300.0, 40.0, 0.0, 15.0, 0.4),
            lowConfidence = true,
            matchedLibraryId = "learned-chicken",
            amount = app.kalil.ui.add.ItemAmount(2.0, "piece"),
            nameEn = "Chicken",
        )
        val start = app.kalil.ui.add.ReviewUiState(items = listOf(claude))
        val his = app.kalil.core.food.NutritionItem("חזה עוף צלוי", 150.0, 247.5, 46.5, 0.0, 5.4, null)
        val swapped = start.withSwap(0, his, "his-chicken", null)
        assertThat(swapped.items[0].matchedLibraryId).isEqualTo("his-chicken")
        assertThat(swapped.withUnswap(0).items[0]).isEqualTo(claude)
        // process death between the swap and its Undo: the saved form brings the whole prior item back
        val restored = SavedItem.of(swapped.items[0]).toReview()
        assertThat(restored).isEqualTo(swapped.items[0])
        assertThat(start.copy(items = listOf(restored)).withUnswap(0).items[0]).isEqualTo(claude)
    }
}
