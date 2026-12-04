package app.kalil.qa

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.OpenFoodFacts
import app.kalil.ui.add.BarcodePhase
import app.kalil.ui.add.BarcodeScreen
import app.kalil.ui.add.BarcodeUiState
import app.kalil.ui.add.BarcodeViewModel
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ItemProblem
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 007 F40 G1/G2/B1/B2 — barcode found, already his, not found and offline (T528, FR-M24, FR-M25, A-2, A-3, A-19). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F40BarcodeTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun close() {
        Dispatchers.resetMain()
        t.close()
    }

    private fun barcode(off: OpenFoodFacts, handle: SavedStateHandle = SavedStateHandle()) =
        BarcodeViewModel(
            handle,
            PhotoStore(ctx, t.dayClock),
            BarcodeScanner(ctx),
            off,
            library,
            t.db.profileDao(),
            undo,
        )

    private val offline = OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/")

    private fun <T> await(block: suspend () -> T): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { block() } } }

    @Test
    fun `F40_G1 a barcode found in Open Food Facts - its source line, Log saves the product and the entry`() {
        // Open Food Facts answers with its recorded product (no network: an interceptor serves the fixture)
        val body = java.io.File("src/test/resources/fixtures/off/found.json").readText()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(
                chain.request(),
            ).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
                .body(okhttp3.ResponseBody.create(null, body)).build()
        }.build()
        val vm = barcode(OpenFoodFacts(http, "https://off.test/"))
        vm.codeScanned("7290000066318")
        val settled = await { vm.state.first { it.phase != BarcodePhase.SCANNING && it.phase != BarcodePhase.READY } }
        assertThat(settled.phase).isEqualTo(BarcodePhase.FOUND)
        val found = settled
        assertThat(found.fromOff).isTrue()
        assertThat(found.libraryId).isNull()
        compose.setContent { KalilTheme { BarcodeScreen(found, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Source: Open Food Facts").assertExists()
        vm.log()
        await { vm.state.first { it.done } }
        val row = runBlocking { library.byBarcode("7290000066318")!! }
        assertThat(row.kcalPerServing).isEqualTo(95.0)
        assertThat(runBlocking { t.db.foodItemDao().all() }.single().kcal).isEqualTo(47.5) // its 50 g serving
    }

    @Test
    fun `F40_G2 a barcode that is already his food - its own row and last amount, logged as that row`() {
        val mine = runBlocking {
            library.saveProduct("729111", "Cottage", LibraryComponent("Cottage", 100.0, 95.0, 11.0, 3.0, 5.0)).also {
                library.logAmount(it.id, 120.0)
            }
        }
        val before = runBlocking { t.db.libraryFoodDao().get(mine.id)!! }
        val vm = barcode(offline)
        vm.codeScanned("729111")
        val found = await { vm.state.first { it.phase == BarcodePhase.FOUND } }
        assertThat(found.libraryId).isEqualTo(mine.id)
        assertThat(found.grams).isEqualTo("120")
        compose.setContent { KalilTheme { BarcodeScreen(found, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Source: barcode").assertExists()
        vm.log()
        await { vm.state.first { it.done } }
        val after = runBlocking { t.db.libraryFoodDao().get(mine.id)!! }
        assertThat(after.kcalPerServing).isEqualTo(before.kcalPerServing)
        assertThat(after.useCount).isEqualTo(before.useCount + 1)
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).hasSize(1)
    }

    @Test
    fun `R7 a barcode log on a closed day - never stuck saving, Reopen and add logs it once and ends`() {
        val mine = runBlocking {
            library.saveProduct("729333", "Yogurt", LibraryComponent("Yogurt", 100.0, 60.0, 5.0, 4.0, 3.0))
        }
        val days = app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock, changes = food.changes)
        runBlocking { days.setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE) }
        val vm = barcode(offline)
        vm.codeScanned("729333")
        assertThat(await { vm.state.first { it.phase == BarcodePhase.FOUND } }.libraryId).isEqualTo(mine.id)
        vm.log()
        await { food.changes.dayLockAsks.ask.first { it != null } }
        await { vm.state.first { !it.saving } }
        assertThat(runBlocking { t.db.foodItemDao().all() }).isEmpty()
        runBlocking {
            val ask = food.changes.dayLockAsks.take()!!
            days.reopen(ask.day)
            ask.then()
        }
        await { vm.state.first { it.done } }
        assertThat(runBlocking { t.db.foodItemDao().all() }).hasSize(1)
        assertThat(runBlocking { t.db.libraryFoodDao().all() }).hasSize(1) // never a second product
    }

    @Test
    fun `F40_B3 scanning an archived product of his logs it and restores it, one Undo archives it again`() {
        val mine = runBlocking {
            library.saveProduct("729222", "Labane", LibraryComponent("Labane", 100.0, 160.0, 8.0, 4.0, 12.0)).also {
                library.setArchived(it.id, true)
            }
        }
        val vm = barcode(offline)
        vm.codeScanned("729222")
        assertThat(await { vm.state.first { it.phase == BarcodePhase.FOUND } }.libraryId).isEqualTo(mine.id)
        vm.log()
        await { vm.state.first { it.done } }
        val row = runBlocking { t.db.libraryFoodDao().get(mine.id)!! }
        assertThat(row.archivedAt).isNull() // 1.5.0: scanned and logged again = he uses it
        assertThat(row.useCount).isEqualTo(1)
        val event = await { undo.flow.first() }
        assertThat(runBlocking { food.undo(event) }).isTrue()
        assertThat(runBlocking { t.db.libraryFoodDao().get(mine.id)!! }.archivedAt).isNotNull()
    }

    private fun missScreen(state: BarcodeUiState, onManual: (String) -> Unit = {}, onClaude: () -> Unit = {}) =
        compose.setContent {
            KalilTheme {
                BarcodeScreen(state, {}, {}, {}, {}, {}, onManual = onManual, onSnapLabel = onClaude)
            }
        }

    @Test
    fun `F40_B1 not found - three ways - manual entry carries the barcode, saved with 30 g, a rescan finds it`() {
        var manual: String? = null
        var claude = false
        missScreen(BarcodeUiState(phase = BarcodePhase.NOT_FOUND, barcode = "7290005555"), { manual = it }, {
            claude =
                true
        })
        compose.onNodeWithTag("barcode-label").assertExists()
        compose.onNodeWithText("The barcode won’t be saved — to keep it: Create from the label").assertExists()
        compose.onNodeWithTag("barcode-claude").performClick()
        assertThat(claude).isTrue()
        compose.onNodeWithTag("barcode-manual").performClick() // 1 tap after the scan (A-15)
        assertThat(manual).isEqualTo("7290005555")

        // manual entry with the barcode carried: the save is on, grams are required (A-2)
        val m = ManualEntryViewModel(SavedStateHandle(mapOf("barcode" to manual)), food, library, undo)
        assertThat(m.state.value.saveToMyFoods).isTrue()
        m.onItem(0, ItemForm(name = "Energy bar", kcal = "120"))
        m.save()
        assertThat(m.state.value.invalid).containsExactly(0)
        assertThat(
            app.kalil.ui.add.itemProblem(m.state.value.items[0], gramsNeeded = true),
        ).isEqualTo(ItemProblem.GRAMS)
        assertThat(runBlocking { t.db.foodEntryDao().all() }).isEmpty()
        m.onItem(0, ItemForm(name = "Energy bar", kcal = "120", grams = "30", protein = "3"))
        m.save()
        await { m.state.first { it.done } }
        val row = runBlocking { library.byBarcode("7290005555")!! }
        assertThat(row.basis).isEqualTo("per100g")
        assertThat(row.kcalPerServing).isEqualTo(400.0) // 120 kcal in 30 g
        // a rescan finds it and logs per-100 g values for the amount
        val again = barcode(offline)
        again.codeScanned("7290005555")
        val found = await { again.state.first { it.phase == BarcodePhase.FOUND } }
        assertThat(found.libraryId).isEqualTo(row.id)
        assertThat(found.kcal100).isEqualTo("400")
        again.edit { copy(grams = "45") }
        again.log()
        await { again.state.first { it.done } }
        val items = runBlocking { t.db.foodItemDao().all() }
        assertThat(items.maxBy { it.kcal }.kcal).isEqualTo(180.0)
    }

    @Test
    fun `F40_B2 A-3 offline - message, Retry, three ways and the 1_5_0 form, which saves with the barcode`() {
        missScreen(
            BarcodeUiState(phase = BarcodePhase.OFFLINE, barcode = "7290006666", slot = MealSlot.LUNCH),
        )
        compose.onNodeWithText(
            "No connection to look the product up. Retry, or fill in the values below.",
        ).assertExists()
        listOf("barcode-retry", "barcode-label", "barcode-manual", "barcode-claude").forEach {
            compose.onNodeWithTag(it).performScrollTo().assertExists()
        }
        compose.onNodeWithText("Per 100 g (from the package)").performScrollTo().assertExists()
        val vm = barcode(offline)
        vm.edit {
            copy(phase = BarcodePhase.OFFLINE, barcode = "7290006666", name = "Pita", kcal100 = "250", grams = "60")
        }
        vm.log()
        await { vm.state.first { it.done } }
        assertThat(runBlocking { library.byBarcode("7290006666")!! }.name).isEqualTo("Pita")
    }
}
