package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSerializer
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.today.SlotState
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.PhotoStore
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.food.barcode.BarcodeScanner
import app.kalil.food.barcode.LookupResult
import app.kalil.food.barcode.OpenFoodFacts
import app.kalil.ui.add.BarcodePhase
import app.kalil.ui.add.BarcodeViewModel
import app.kalil.ui.add.ItemForm
import app.kalil.ui.add.ManualEntryViewModel
import app.kalil.ui.add.TextEntryScreen
import app.kalil.ui.components.EntryBadge
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.EntryUi
import app.kalil.ui.today.MealSectionUi
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * QA F04 (log food — favorites, text, manual, barcode), qa-flows.md. Clock: 2026-11-07 13:00 Bangkok.
 * Other F04 cases: LoggingFlowTest (G1 UI), LibraryRepositoryTest (G1, G3), AnalysisServiceTest (G2),
 * ManualEntryViewModelTest (B3), RepositoryTest (M2), LogicalDayTest (E1).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F04LoggingFlowTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }
    private val undo = UndoEvents()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun manual(
        entryId: String? = null,
        handle: SavedStateHandle = SavedStateHandle(
            mapOf("entryId" to entryId),
        ),
    ) =
        ManualEntryViewModel(handle, food, library, undo, t.dayClock)

    private fun barcode(off: OpenFoodFacts) = BarcodeViewModel(
        SavedStateHandle(),
        PhotoStore(ctx, t.dayClock),
        BarcodeScanner(ctx),
        off,
        library,
        t.db.profileDao(),
        undo,
    )

    private suspend fun <T> await(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }

    private suspend fun ManualEntryViewModel.awaitDone() = await { state.first { it.done } }

    private suspend fun BarcodeViewModel.awaitDone() = await { state.first { it.done } }

    @Test
    fun `F04_B1 barcode not found or offline - added manually, saved to the library, found next time`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse.Builder().code(404).build())
        server.start()
        val off = OpenFoodFacts(OkHttpClient(), server.url("/").toString())
        assertThat(off.lookup("7290011194246", hebrew = false)).isEqualTo(LookupResult.NotFound)
        server.close()
        assertThat(off.lookup("7290011194246", hebrew = false)).isEqualTo(LookupResult.Offline) // no connection

        // The not-found / offline screen offers the manual form for the same barcode.
        val vm = barcode(off)
        vm.edit {
            copy(
                phase = BarcodePhase.OFFLINE,
                barcode = "7290011194246",
                name = "Hummus",
                kcal100 = "250",
                protein100 = "7",
                carbs100 = "12",
                fat100 = "19,5",
                grams = "50",
            )
        }
        vm.log()
        vm.awaitDone()

        val product = library.byBarcode("7290011194246")!!
        assertThat(product.name).isEqualTo("Hummus")
        assertThat(product.kcalPerServing).isEqualTo(250.0) // stored per 100 g
        assertThat(product.fatG).isEqualTo(19.5)
        val day = food.observeDay(t.dayClock.today()).first()
        assertThat(day.single().kcal).isWithin(1e-9).of(125.0) // 50 g eaten
        assertThat(day.single().entry.source).isEqualTo(FoodSource.BARCODE)
        assertThat((undo.flow.first() as UndoEvent.Logged).entryId).isEqualTo(day.single().entry.id)
    }

    @Test
    fun `F04_G5 live scanner - a known code goes straight to the product, an empty read says so`() = runTest {
        // Saved once via the manual form (as in B1) → the live scanner's code finds it in the library.
        val vm = barcode(OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/"))
        vm.edit {
            copy(
                phase = BarcodePhase.OFFLINE,
                barcode = "7290000000001",
                name = "Tahini",
                kcal100 = "600",
                grams = "20",
            )
        }
        vm.log()
        vm.awaitDone()

        val live = barcode(OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/"))
        live.codeScanned("7290000000001")
        val found = await { live.state.first { it.phase == BarcodePhase.FOUND } }
        assertThat(found.name).isEqualTo("Tahini")
        live.codeScanned(null)
        await { live.state.first { it.phase == BarcodePhase.NO_BARCODE } }
    }

    @Test
    fun `F04_B3 negative and empty values are rejected inline, nothing is saved, fixed values save`() = runTest {
        val vm = manual()
        vm.onItem(0, ItemForm(name = "Toast", kcal = "", protein = "3")) // no calories
        vm.addItem()
        vm.onItem(1, ItemForm(name = "Butter", kcal = "100", fat = "-11")) // negative fat
        vm.addItem()
        vm.onItem(2, ItemForm(name = " ", kcal = "50")) // no name
        vm.addItem()
        vm.onItem(3, ItemForm(name = "Jam", kcal = "40", grams = "-20")) // negative grams
        vm.save()
        assertThat(vm.state.value.invalid).containsExactly(0, 1, 2, 3)
        assertThat(t.db.foodEntryDao().all()).isEmpty()
        assertThat(t.db.foodItemDao().all()).isEmpty()

        // Fixing a row clears its mark; the rest stay marked until fixed.
        vm.onItem(0, ItemForm(name = "Toast", kcal = "80", protein = "3"))
        assertThat(vm.state.value.invalid).containsExactly(1, 2, 3)
        vm.onItem(1, ItemForm(name = "Butter", kcal = "100", fat = "11"))
        vm.removeItem(3)
        vm.removeItem(2)
        vm.save()
        vm.awaitDone()
        assertThat(food.observeDay(t.dayClock.today()).first().single().kcal).isEqualTo(180.0)

        // Barcode form: same rule (negative or empty is refused, nothing saved).
        val b = barcode(OpenFoodFacts(OkHttpClient(), "http://127.0.0.1:9/"))
        b.edit { copy(phase = BarcodePhase.NOT_FOUND, barcode = "123", name = "Bar", kcal100 = "-5", grams = "") }
        b.log()
        assertThat(b.state.value.invalid).isTrue()
        assertThat(library.byBarcode("123")).isNull()
    }

    @Test
    fun `F04_M1 editing yesterday changes yesterday only, and the backup carries the edit`() = runTest {
        val yesterdayId = logMeal("Pasta", kcal = 600.0)
        hours(24) // 2026-11-08 13:00
        logMeal("Salad", kcal = 300.0)
        val today = t.dayClock.today()
        assertThat(today).isEqualTo("2026-11-08")

        val edit = manual(yesterdayId)
        await { edit.state.first { it.editing } }
        edit.onItem(0, edit.state.value.items[0].copy(kcal = "750"))
        edit.save()
        edit.awaitDone()

        val yesterday = food.observeDay("2026-11-07").first()
        assertThat(yesterday.single().entry.id).isEqualTo(yesterdayId)
        assertThat(yesterday.sumOf { it.kcal }).isEqualTo(750.0)
        assertThat(yesterday.single().entry.logicalDay).isEqualTo("2026-11-07") // the edit does not move it
        assertThat(food.observeDay(today).first().sumOf { it.kcal }).isEqualTo(300.0)

        val backup = BackupSerializer(t.db, t.clock, appVersion = "qa", deviceId = "qa").snapshot()
        val items = backup.foodItems.filter { it.entryId == yesterdayId }
        assertThat(items.filter { it.deletedAt == null }.map { it.kcal }).containsExactly(750.0)
        assertThat(backup.foodEntries.single { it.id == yesterdayId }.updatedAt).isEqualTo(t.clock.millis())
    }

    @Test
    fun `F04_M2 delete then undo restores the same entry id with its items and totals`() = runTest {
        logMeal("Toast", kcal = 200.0)
        val id = food.log(
            FoodSource.MANUAL,
            listOf(
                NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL),
                NewItem("Chicken", 150.0, 250.0, 45.0, 0.0, 6.0, ItemOrigin.MANUAL),
            ),
        )
        val day = t.dayClock.today()
        val del = manual(id)
        await { del.state.first { it.editing } }
        del.delete()
        del.awaitDone()
        assertThat(undo.flow.first()).isEqualTo(UndoEvent.Deleted(id))
        assertThat(food.observeDay(day).first().sumOf { it.kcal }).isEqualTo(200.0)

        food.restore(id) // the snackbar's Undo (TodayViewModel.undo)
        val restored = food.observeDay(day).first()
        assertThat(restored.map { it.entry.id }).contains(id)
        assertThat(restored.single { it.entry.id == id }.items.map { it.name }).containsExactly("Rice", "Chicken")
        assertThat(restored.sumOf { it.kcal }).isEqualTo(710.0)
        assertThat(t.db.foodEntryDao().all()).hasSize(2) // no copy was made
    }

    @Test
    fun `F04_E1 food at 03 59 counts to the previous day, at 04 00 to the new day`() = runTest {
        hours(14) // 03:00 on 2026-11-08
        t.advance(59 * 60_000L) // 03:59
        val late = logMeal("Late snack", kcal = 150.0)
        t.advance(60_000L) // 04:00
        val early = logMeal("Early coffee", kcal = 40.0)

        assertThat(food.get(late)!!.entry.logicalDay).isEqualTo("2026-11-07")
        assertThat(food.get(early)!!.entry.logicalDay).isEqualTo("2026-11-08")
        assertThat(food.observeDay("2026-11-07").first().map { it.entry.id }).containsExactly(late)
        assertThat(food.observeDay("2026-11-08").first().map { it.entry.id }).containsExactly(early)
        assertThat(t.dayClock.today()).isEqualTo("2026-11-08")
    }

    /**
     * The real budget (Today ready < 300 ms) is device timing (scripts/perf.sh on the OnePlus 10T).
     * Here: the day query for 30 entries meets the budget, and Today recomposes with 30 rows within a
     * generous JVM bound (Robolectric is several times slower than the phone).
     */
    @Test
    fun `F04_E2 thirty entries in a day - day query within 300 ms, Today shows all of them`() = runTest {
        repeat(30) { logMeal("Meal ${it + 1}", kcal = 100.0) }
        val start = System.nanoTime()
        val day = food.observeDay(t.dayClock.today()).first()
        val queryMs = (System.nanoTime() - start) / 1_000_000
        assertThat(day).hasSize(30)
        assertThat(day.sumOf { it.kcal }).isEqualTo(3000.0)
        assertThat(queryMs).isLessThan(300)

        val entries = day.map {
            EntryUi(it.entry.id, it.items.single().name, it.kcal.toInt(), 20, 0, 0, null, EntryBadge.NONE)
        }
        val big = TodaySamples.lunchtime.copy(
            meals = listOf(MealSectionUi(MealSlot.LUNCH, 750, 840, SlotState.LOGGED, 3000, entries)),
        )
        var state by mutableStateOf(TodaySamples.emptyDay)
        compose.setContent { KalilTheme { TodayScreen(state, {}) } }
        compose.waitForIdle() // warm-up: first composition loads classes and fonts
        val renderStart = System.nanoTime()
        state = big
        compose.waitForIdle()
        val renderMs = (System.nanoTime() - renderStart) / 1_000_000
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Meal 30"))
        compose.onNodeWithText("Meal 30").assertExists()
        assertThat(renderMs).isLessThan(RENDER_BOUND_MS)
    }

    @Test
    fun `F04_I1 text entry keeps what was typed across rotation and process death`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { TextEntryScreen(initialSlot = MealSlot.DINNER, onBack = {}) { _, _ -> } } }
        compose.onNode(hasSetTextAction()).performTextInput("2 eggs and a slice of bread")
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("2 eggs and a slice of bread").assertExists()
    }

    private companion object {
        const val RENDER_BOUND_MS = 2_000L
    }

    @Test
    fun `F04_I1 manual entry form survives process death (BUG-002)`() = runTest {
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        manual(handle = handle).onItem(0, ItemForm(name = "Omelette", kcal = "310", protein = "21"))
        // Process death: only what the SavedStateHandle holds comes back.
        val after = manual(handle = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) }))
        assertThat(after.state.value.items.single().name).isEqualTo("Omelette")
        assertThat(after.state.value.items.single().kcal).isEqualTo("310")
    }

    @Test
    fun `F04_B2 kcal far from the macros warns, saving still allowed (BUG-003)`() = runTest {
        val vm = manual()
        vm.onItem(0, ItemForm(name = "Sandwich", kcal = "500", protein = "10", carbs = "10", fat = "0"))
        assertThat(vm.state.value.mismatch).containsExactly(0)
        vm.onItem(0, ItemForm(name = "Sandwich", kcal = "500", protein = "30", carbs = "60", fat = "15"))
        assertThat(vm.state.value.mismatch).isEmpty()
        vm.onItem(0, ItemForm(name = "Sandwich", kcal = "500", protein = "10", carbs = "10", fat = "0"))
        vm.save()
        withContext(Dispatchers.Default) { withTimeout(10_000) { vm.state.first { it.done } } }
        assertThat(t.db.foodEntryDao().all()).hasSize(1)
    }
}
