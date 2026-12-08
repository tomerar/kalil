package app.kalil.ui.today

import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.repo.DrinkRequest
import app.kalil.food.MyFoodDraft
import app.kalil.qa.journalGroups
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.components.WeightDialog
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 011 QA F65 / SC-H3 (spec › Tap budgets, P10): each budgeted job, driven from home on the 1.9 path with real taps,
 * written to the database and counted. Typing a search is not a tap (004 P10). The host switches places the way the
 * app's navigation does: the Food card opens Food, its „+ הוסף“ opens Add food, „שינויים“ on the bar opens the
 * changes list, „שקילה“ opens the weigh-in dialog (as `TodayRoute` does). Sat 2026-11-07 13:00: lunch is due.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F65HomeBudgetTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private enum class At { HOME, FOOD, ADD, CHANGES, WEIGH, WORKOUT, DELETED, BARCODE }

    /** J4: the barcode step of the same Add food flow (`onMethod(BARCODE)`), back to Add food when it logged. */
    private var barcodeVm: app.kalil.ui.add.BarcodeViewModel? = null

    /** J4: Add food's view model lives across its steps (the app keeps it on its back stack entry). */
    private var addVm: app.kalil.ui.add.AddFoodViewModel? = null

    /** J4: the edit sheet opened from a Food row (as `FoodDayRoute` does). */
    private var editing by mutableStateOf<String?>(null)

    private var at by mutableStateOf(At.HOME)
    private var addSlot: MealSlot? = null
    private val changes by lazy {
        ChangesViewModel(ChangeJournalRepository(rig.t.db, rig.food.changes), rig.t.dayClock)
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun app() {
        compose.setContent { Place() }
        until { !rig.vm.state.value.loading }
        rig.taps = 0
    }

    @Composable
    private fun Place() {
        when (at) {
            At.HOME -> {
                rig.Today(
                    onCapture = { method, slot ->
                        if (method == CaptureMethod.WEIGHT) {
                            at = At.WEIGH
                        } else if (method == CaptureMethod.WORKOUT) {
                            at = At.WORKOUT // `TodayRoute` opens the workout dialog
                        } else {
                            addSlot = slot
                            at = At.ADD
                        }
                    },
                    onOpenFood = { at = At.FOOD },
                    onOpenChanges = { at = At.CHANGES },
                )
            }
            At.FOOD -> {
                rig.Food(onOpenEntry = { editing = it.id })
                editing?.let { id ->
                    val vm = remember(id) {
                        app.kalil.ui.edit.EditEntryViewModel(
                            SavedStateHandle(mapOf("entryId" to id)),
                            rig.food,
                            rig.undo,
                            rig.t.dayClock,
                        )
                    }
                    KalilTheme { app.kalil.ui.edit.EditEntrySheet(vm, onClose = { editing = null }) }
                }
            }
            At.BARCODE -> KalilTheme {
                val vm = barcodeVm!!
                val st by vm.state.collectAsState()
                app.kalil.ui.add.BarcodeScreen(st, { at = At.ADD }, {}, vm::edit, vm::retry, vm::log, { at = At.ADD })
            }
            // As `TodayRoute` answers CaptureMethod.WEIGHT: the weight dialog over home.
            At.WEIGH -> {
                rig.Today()
                KalilTheme {
                    WeightDialog(initial = null, referenceKg = null, onDismiss = { at = At.HOME }) {
                        rig.vm.logWeight(it)
                        at = At.HOME
                    }
                }
            }
            At.ADD -> {
                val vm = addVm ?: app.kalil.data.testAddFood(
                    SavedStateHandle(mapOf("slot" to (addSlot ?: MealSlot.LUNCH).name)),
                    rig.library,
                    rig.undo,
                    rig.food,
                    rig.t,
                    bank = emptyList(),
                ).also { addVm = it }
                KalilTheme {
                    AddFoodRoute(onBack = { at = At.HOME }, onLogged = {}, onMethod = { m, slot ->
                        if (m == CaptureMethod.BARCODE && barcodeVm != null) {
                            barcodeVm = newBarcode(slot)
                            at = At.BARCODE
                        }
                    }, viewModel = vm) {
                        addVm = null // „סיום“ ends the flow: its entry leaves the back stack
                        at = At.HOME
                    }
                }
            }
            At.CHANGES -> KalilTheme {
                val ui by changes.state.collectAsState()
                ui?.let { ChangesContent(it, changes, onOpenRecentlyDeleted = { at = At.DELETED }) }
            }
            At.WORKOUT, At.DELETED -> {}
        }
    }

    /** J4: Open Food Facts answers with its recorded product (no network: an interceptor serves the fixture). */
    private fun newBarcode(slot: MealSlot?): app.kalil.ui.add.BarcodeViewModel {
        val body = java.io.File("src/test/resources/fixtures/off/found.json").readText()
        val http = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1).code(200)
                .message("OK").body(okhttp3.ResponseBody.create(null, body)).build()
        }.build()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        return app.kalil.ui.add.BarcodeViewModel(
            SavedStateHandle(mapOf("slot" to (slot ?: MealSlot.LUNCH).name)),
            app.kalil.food.PhotoStore(ctx, rig.t.dayClock),
            app.kalil.food.barcode.BarcodeScanner(ctx),
            app.kalil.food.barcode.OpenFoodFacts(http, "https://off.test/"),
            rig.library,
            rig.t.db.profileDao(),
            rig.undo,
        )
    }

    private fun saveFoods(vararg names: Pair<String, Double>) = runBlocking {
        names.forEach { (n, kcal) ->
            rig.library.saveFood(
                MyFoodDraft(FoodDefinition(n, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))),
            )
        }
    }

    private fun named(name: String) = rig.live().filter { e -> e.items.any { it.name == name } }

    /** Search typed one character at a time (not a tap), then the row's "+" (one tap). */
    private fun addBySearch(name: String) {
        compose.onNode(hasSetTextAction()).let { field -> name.forEach { field.performTextInput(it.toString()) } }
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-$name"), 10_000)
        with(rig) { compose.onNodeWithContentDescription("Log $name, the usual amount").tap() }
        until { named(name).isNotEmpty() }
    }

    private fun foodCard() = compose.onNode(hasContentDescription("Opens Food", substring = true))

    @Test
    fun `F65_G3 SC-H3 usual food for the current meal from home - 1 tap on the next-step card`() {
        rig.withUsualNow = true
        app()
        rig.vm.refreshUsualChips()
        compose.waitUntilAtLeastOneExists(hasText("Usual:", substring = true), 10_000)
        with(rig) { compose.onNode(hasContentDescription("Log ", substring = true) and hasText("Usual:", true)).tap() }
        until { rig.live().isNotEmpty() }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F65_G3 F78_G6 F80_U1 SC-H3 a known food by search from home - Food card + Add, then its plus = 2 taps`() {
        saveFoods("Rice" to 130.0)
        app()
        with(rig) { compose.onNodeWithContentDescription("Add food").tap() }
        addBySearch("Rice")
        assertThat(named("Rice").single().entry.mealSlot).isEqualTo(MealSlot.LUNCH)
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `F63_U1 F65_G3 SC-H3 a 4-item meal from home - + Add, four plus, Done = 6 taps (budget 9), back home`() {
        saveFoods("Apple" to 52.0, "Rice" to 130.0, "Yogurt" to 60.0, "Bread" to 250.0)
        app()
        with(rig) { compose.onNodeWithContentDescription("Add food").tap() }
        listOf("Apple", "Rice", "Yogurt", "Bread").forEach { addBySearch(it) }
        with(rig) { compose.onNodeWithText("Done").tap() }
        until { at == At.HOME }
        assertThat(rig.live()).hasSize(4)
        assertThat(rig.live().map { it.entry.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
        assertThat(rig.taps).isAtMost(9)
        assertThat(rig.taps).isEqualTo(6)
    }

    @Test
    fun `F65_G3 F78_G6 SC-H3 a cup of water from home - 1 tap on the Water card pill`() {
        app()
        val before = runBlocking { rig.t.db.waterEntryDao().all().count { it.deletedAt == null } }
        with(rig) { compose.onNode(hasContentDescription("Log again", substring = true)).tap() }
        until { runBlocking { rig.t.db.waterEntryDao().all().count { it.deletedAt == null } } == before + 1 }
        assertThat(rig.taps).isEqualTo(1)
    }

    /**
     * Robolectric's own limit: this AlertDialog never settles on a 411 dp xxhdpi test screen (any composition, even
     * alone), so this one job runs on the default test screen; the phone check is in ops/manual-tests.md (F65 G3).
     */
    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi")
    fun `F65_G3 SC-H3 a weigh-in from home - Weigh in, type, Save = 2 taps`() {
        app()
        compose.scrollTo("Weigh in") // below the fold: scrolling is not a tap
        with(rig) { compose.onNodeWithText("Weigh in").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
        compose.onNodeWithText("Weight").let { f -> "81.4".forEach { f.performTextInput(it.toString()) } }
        with(rig) { compose.onNodeWithText("Save").tap() }
        until { runBlocking { rig.t.db.weightEntryDao().all() }.any { it.kg == 81.4 && it.deletedAt == null } }
        assertThat(rig.taps).isEqualTo(2)
    }

    /** J2: the morning weigh-in from the Weight card, its bar sentence, Undo, and the effect verb that redoes it. */
    @Test
    @Config(qualifiers = "w320dp-h470dp-mdpi") // the AlertDialog limit above
    fun `J2 F82_R1 weigh in from the Weight card - bar names it, Undo removes it, Add again brings it back`() {
        app()
        compose.scrollTo("Weigh in")
        with(rig) { compose.onNodeWithText("Weigh in").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Save"), 10_000)
        compose.onNodeWithText("Weight").let { f -> "81.4".forEach { f.performTextInput(it.toString()) } }
        with(rig) { compose.onNodeWithText("Save").tap() }

        fun weights() = runBlocking { rig.t.db.weightEntryDao().all() }.filter { it.kg == 81.4 }
        until { weights().any { it.deletedAt == null } }
        val id = weights().single().id
        compose.waitUntilAtLeastOneExists(hasText("Weight: \u206881.4 kg\u2069", substring = true), 10_000)
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { weights().single().deletedAt != null }
        compose.waitUntilAtLeastOneExists(hasText("Add again"), 10_000)
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Add again").tap() }
        until { weights().single().deletedAt == null }
        assertThat(weights().single().id).isEqualTo(id) // the same row back, not a new one
        val g = rig.t.db.journalGroups()
        assertThat(g.map { it.kind }).containsExactly(Kind.ADD, Kind.REVERT, Kind.REVERT).inOrder()
        assertThat(g[0].area).isEqualTo(Area.WEIGHT)
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.APP)
        assertThat(g[1].revertsGroupId).isEqualTo(g[0].groupId)
        assertThat(g[2].revertsGroupId).isEqualTo(g[1].groupId)
        assertThat(rig.taps).isEqualTo(4)
    }

    /** J3: breakfast time, his usual on the next-step card — one tap, the bar names what was logged, one group. */
    @Test
    fun `J3 breakfast usual from home at 08-30 - one tap, the bar names it, one journaled add`() {
        rig.t.advance(-(4 * 60 + 30) * 60_000L) // Sat 2026-11-07 08:30 Bangkok: breakfast is due
        rig.withUsualNow = true
        saveFoods("Oatmeal" to 150.0)
        listOf("2026-11-06", "2026-11-05", "2026-11-04").forEach { rig.log("Oatmeal", 150.0, MealSlot.BREAKFAST, it) }
        val before = rig.t.db.journalGroups().size
        app()
        rig.vm.refreshUsualChips()
        val usual = hasContentDescription("Log Oatmeal,", substring = true) and
            hasText("Usual: \u2068Oatmeal\u2069", substring = true)
        compose.waitUntilAtLeastOneExists(usual, 10_000)
        until { rig.screenLoaded() }
        with(rig) { compose.onNode(usual).tap() }
        until { rig.live().isNotEmpty() }
        assertThat(rig.live().single().entry.mealSlot).isEqualTo(MealSlot.BREAKFAST)
        assertThat(rig.live().single().items.single().name).isEqualTo("Oatmeal")
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Oatmeal\u2069", substring = true), 10_000)
        val g = rig.t.db.journalGroups().drop(before)
        assertThat(g).hasSize(1)
        assertThat(g.single().kind).isEqualTo(Kind.ADD)
        assertThat(g.single().area).isEqualTo(Area.FOOD)
        assertThat(g.single().source).isEqualTo(Source.APP)
        assertThat(rig.taps).isAtMost(2)
        assertThat(rig.taps).isEqualTo(1)
    }

    /** The ring's sentence matches the state: „N kilocalories left of T“, or „… over the target of T“ past it. */
    private fun ringSaysLeft(): Boolean {
        val e = rig.vm.state.value.energy
        val n = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US)
        val cd = if (e.overKcal > 0) {
            "${n.format(e.overKcal)} kilocalories over the target of ${n.format(e.targetKcal)}"
        } else {
            "${n.format(e.remainingKcal)} kilocalories left of ${n.format(e.targetKcal)}"
        }
        return compose.onAllNodes(hasContentDescription(cd, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    /** T687 F78 R1 / F80 R1: each item undone from the change bar takes its calories off the ring, step by step. */
    @Test
    fun `F78_R1 F80_R1 undo each item from the bar - the ring and its numbers go back step by step`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        app()
        until { rig.vm.state.value.energy.eatenKcal == 160 && ringSaysLeft() }
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { named("Toast").isEmpty() }
        until { rig.vm.state.value.energy.eatenKcal == 0 && ringSaysLeft() }
        rig.log("Rice", 130.0, MealSlot.LUNCH)
        until { rig.vm.state.value.energy.eatenKcal == 130 && ringSaysLeft() }
        until { rig.barOnNewest() }
        compose.waitUntilAtLeastOneExists(hasText("Undo"), 10_000)
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { named("Rice").isEmpty() }
        until { rig.vm.state.value.energy.eatenKcal == 0 && ringSaysLeft() }
        assertThat(rig.taps).isEqualTo(2)
    }

    /** T687 F82 R1: a water add undone from the bar — the day's ml and the week's last bar go back. */
    @Test
    fun `F82_R1 undo a water add from the bar - the glass and the chart's day go back`() {
        runBlocking { rig.food.logDrink(DrinkRequest("water", 330, "Water")) }
        app()
        val pill = hasContentDescription("Log again: Water · 330 ml")
        compose.waitUntilAtLeastOneExists(pill, 10_000)
        until { rig.screenLoaded() && rig.vm.state.value.waterMl == 330 }
        val weekBefore = rig.vm.state.value.fluidWeek
        with(rig) { compose.onNode(pill).tap() }
        until { rig.vm.state.value.waterMl == 660 }
        until { rig.barOnNewest() }
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { rig.vm.state.value.waterMl == 330 }
        until { rig.vm.state.value.fluidWeek == weekBefore }
        assertThat(runBlocking { rig.t.db.waterEntryDao().all() }.count { it.deletedAt == null }).isEqualTo(1)
    }

    /** J16 (home half): the Water card's pill repeats his last amount, journaled as an app change. */
    @Test
    fun `J16 the home Water pill repeats the last amount - +330 in 1 tap, journaled with source APP`() {
        runBlocking { rig.food.logDrink(DrinkRequest("water", 330, "Water")) }
        app()
        val pill = hasContentDescription("Log again: Water · 330 ml")
        compose.waitUntilAtLeastOneExists(pill, 10_000)
        until { rig.screenLoaded() }
        val before = rig.t.db.journalGroups().size
        with(rig) { compose.onNode(pill).tap() }

        fun cups() = runBlocking { rig.t.db.waterEntryDao().all() }.filter { it.deletedAt == null }
        until { cups().size == 2 }
        assertThat(cups().map { it.ml }).containsExactly(330, 330)
        val g = rig.t.db.journalGroups().drop(before)
        assertThat(g).hasSize(1)
        assertThat(g.single().kind).isEqualTo(Kind.ADD)
        assertThat(g.single().area).isEqualTo(Area.WATER)
        assertThat(g.single().source).isEqualTo(Source.APP)
        assertThat(rig.taps).isEqualTo(1)
    }

    /** The view model's minute tick (Today's one ticker) — Robolectric's main looper runs its `delay`. */
    private fun minuteTick() {
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(61))
        compose.waitForIdle()
    }

    /** J11: the craving chip comes with the 14:00 minute tick on home and opens the craving sheet; nothing written. */
    @Test
    fun `J11 F65_G4 the craving chip appears at 14-00 on home and opens the craving sheet - nothing written`() {
        rig.t.advance(59 * 60_000L) // 13:59
        rig.log("Eggs", 300.0, MealSlot.BREAKFAST)
        rig.log("Soup", 400.0, MealSlot.LUNCH) // breakfast and lunch logged: no meal is due
        var sheet by mutableStateOf(false)
        compose.setContent {
            rig.Today(onCraving = { sheet = true })
            if (sheet) {
                KalilTheme {
                    app.kalil.ui.food.CravingSheet(rig.vm, 1200, emptyList(), { sheet = false }, {}, {})
                }
            }
        }
        until { rig.screenLoaded() }
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Soup\u2069", substring = true), 10_000)
        compose.onNodeWithText("I want a snack").assertDoesNotExist()
        val entries = rig.live().size
        val groups = rig.t.db.journalGroups().size
        rig.t.advance(60_000) // 14:00
        minuteTick()
        compose.waitUntilAtLeastOneExists(hasText("I want a snack"), 10_000)
        with(rig) { compose.onNodeWithText("I want a snack").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Wait 10 min with water"), 10_000)
        assertThat(sheet).isTrue()
        assertThat(rig.live()).hasSize(entries)
        assertThat(rig.t.db.journalGroups()).hasSize(groups)
    }

    /** J19: home stays open across 04:00 — the bar leaves, the next step is the new day's, nothing is written twice. */
    @Test
    fun `J19 BUG-074 04-00 with home open - the bar leaves, the day and next step move on, nothing written twice`() {
        rig.t.advance((14 * 60 + 50) * 60_000L) // Sun 03:50: still Saturday's logical day
        rig.withUsualNow = true
        rig.log("Biscuit", 90.0, MealSlot.SNACK)
        rig.bar.dayTickMs = 50 // the bar's minute tick, shortened (BUG-074)
        app()
        rig.vm.refreshUsualChips()
        compose.waitUntilAtLeastOneExists(hasText("Added: \u2068Biscuit\u2069", substring = true), 10_000)
        compose.onNodeWithText("Nov 7, 2026").assertExists()
        val entries = runBlocking { rig.t.db.foodEntryDao().all() }.size
        val groups = rig.t.db.journalGroups().size
        rig.t.advance(15 * 60_000L) // 04:05: Sunday's logical day
        minuteTick()
        compose.waitUntilAtLeastOneExists(hasText("Nov 8, 2026"), 10_000)
        until { compose.onAllNodesWithText("Biscuit", substring = true).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Undo").assertDoesNotExist()
        compose.onNode(hasContentDescription("Food, Nothing logged yet", substring = true)).assertExists()
        minuteTick() // another minute: still nothing re-fires
        assertThat(runBlocking { rig.t.db.foodEntryDao().all() }).hasSize(entries)
        assertThat(rig.t.db.journalGroups()).hasSize(groups)
        assertThat(rig.live("2026-11-08")).isEmpty()
        assertThat(rig.live("2026-11-07")).hasSize(1)
    }

    /**
     * J4: lunch from home — „+ הוסף“, Rice ×2 by search, quick calories, a barcode on its own step back into the same
     * tray, ✕ on one, „סיום“ home; one Rice edited from Food (the tray has no edit: questions.md v1.9.1 #3). The tray,
     * home's Food card and the database agree, and each action is one journaled group.
     */
    @Test
    fun `J4 F63_U1 BUG-075 lunch - search x2, quick kcal, a barcode, remove one, Done, edit in Food - totals match`() {
        saveFoods("Rice" to 130.0)
        barcodeVm = newBarcode(MealSlot.LUNCH) // a placeholder: the Barcode method makes the step's own
        app()
        val before = rig.t.db.journalGroups().size
        with(rig) { compose.onNodeWithContentDescription("Add food").tap() }
        addBySearch("Rice")
        addBySearch("Rice")
        until { named("Rice").size == 2 }
        compose.onNode(hasSetTextAction()).let { f -> "350".forEach { f.performTextInput(it.toString()) } }
        compose.waitUntilAtLeastOneExists(hasTestTag("add-quick"), 10_000)
        with(rig) { compose.onNode(hasTestTag("add-quick")).tap() }
        until { rig.live().size == 3 }
        compose.waitUntilAtLeastOneExists(hasText("Logged 350 kcal"), 10_000)
        // The barcode step (the scan itself is the camera: device-only, ops/manual-tests.md J4)
        // 012 A-31 (FR-W61): the scanner is the search field's icon (Add food's „ברקוד“ button went).
        with(rig) { compose.onNodeWithContentDescription("Scan a barcode").tap() }
        until { at == At.BARCODE }
        barcodeVm!!.codeScanned("7290000066318")
        compose.waitUntilAtLeastOneExists(hasText("Log it"), 10_000)
        with(rig) { compose.onNodeWithText("Log it").tap() }
        until { at == At.ADD && rig.live().size == 4 }
        // F1-13: the barcode's item is in the same tray
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 4 added", substring = true), 10_000)
        with(rig) { compose.onNode(hasText("Lunch: 4 added", substring = true)).tap() } // expands
        val quick = rig.live().single { e -> e.items.none { it.name == "Rice" } && e.kcal == 350.0 }
        with(rig) { compose.onNodeWithContentDescription("Remove ${quick.items.single().name}").tap() }
        until { rig.live().size == 3 }
        // The totals agree (BUG-075): the tray, home's Food card, Food and the database (130 + 130 + 47.5 kcal)
        val sum = rig.live().sumOf { it.kcal }
        assertThat(sum).isEqualTo(307.5)
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 3 added · 308 kcal"), 10_000)
        // The meal's whole total is a second emission (the day's rows, read after the tray's own): wait for it too.
        val mealLine = "Lunch now 308 kcal"
        until { compose.onAllNodesWithText(mealLine, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(mealLine, useUnmergedTree = true).assertExists()
        with(rig) { compose.onNodeWithText("Done").tap() }
        until { at == At.HOME }
        foodCard().assert(hasContentDescription("Lunch 308", substring = true))
        // Edit one Rice from Food (questions.md v1.9.1 #3): 100 g → 150 g
        with(rig) { foodCard().tap() }
        until { at == At.FOOD }
        compose.waitUntilAtLeastOneExists(hasText("Today · 308 kcal"), 10_000)
        with(rig) { compose.onAllNodes(hasText("Rice", substring = true) and hasClickAction())[0].tap() }
        val amount = compose.onNode(hasSetTextAction() and hasText("Amount of Rice"))
        compose.waitUntilAtLeastOneExists(hasSetTextAction() and hasText("Amount of Rice"), 10_000)
        until { amount.fetchSemanticsNode().config[SemanticsProperties.EditableText].text == "100" } // form loaded
        val edited = editing!!
        amount.performTextClearance()
        with(rig) { amount.type("150") }
        with(rig) { compose.onNodeWithText("Save").tap() }
        until { editing == null }
        until { runBlocking { rig.food.get(edited) }!!.items.single().grams == 150.0 }
        assertThat(runBlocking { rig.food.get(edited) }!!.items.single().kcal).isEqualTo(195.0)
        compose.waitUntilAtLeastOneExists(hasText("Today · 373 kcal"), 10_000)
        assertThat(rig.live()).hasSize(3)
        // One group per change, all his own (APP), nothing reverted: Rice, Rice, quick calories, the new product
        // saved to My foods (FR-007; its own change — questions.md v1.9.1 #5), its log, the ✕, the edit.
        val g = rig.t.db.journalGroups().drop(before).filter { it.area == Area.FOOD }
        assertThat(g.map { it.kind }).containsExactly(
            Kind.ADD,
            Kind.ADD,
            Kind.ADD,
            Kind.ADD,
            Kind.ADD,
            Kind.DELETE,
            Kind.EDIT,
        ).inOrder()
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.APP)
        val product = runBlocking { rig.library.byBarcode("7290000066318") }!!
        assertThat(g[3].rowIds).containsExactly(product.id)
        val cottage = rig.live().single { e -> e.items.any { it.name == product.name } }
        assertThat(g[4].rowIds).contains(cottage.entry.id)
        assertThat(g[5].rowIds).contains(quick.entry.id)
        assertThat(g[6].rowIds).contains(edited)
    }

    @Test
    fun `F65_G3 F78_G6 SC-H3 see what I ate today - 1 tap from home, and the Food card says it at a glance`() {
        rig.log("Shakshuka", 520.0, MealSlot.BREAKFAST)
        app()
        foodCard().assert(hasContentDescription("Breakfast 520", substring = true))
        with(rig) { foodCard().tap() }
        compose.waitUntilAtLeastOneExists(hasText("Shakshuka"), 10_000)
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F61_G3 F65_G3 SC-H3 undo the last change - 1 tap on the bar, a minute later too`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        app()
        compose.waitUntilAtLeastOneExists(hasText("Added:", substring = true), 10_000)
        rig.t.advance(60_000)
        with(rig) { compose.onNodeWithText("Undo").tap() }
        until { named("Toast").isEmpty() }
        assertThat(rig.taps).isEqualTo(1)
    }

    @Test
    fun `F62_G1 F61_U2 F65_G3 SC-H3 five changes - the 2nd is undone from the bar's Changes in 2 taps, only it`() {
        val names = listOf("Alpha", "Bravo", "Charlie", "Delta", "Echo")
        names.forEach { rig.log(it, 100.0, MealSlot.LUNCH) }
        app()
        with(rig) { compose.onNode(hasText("Changes (", substring = true)).tap() }
        compose.waitUntilAtLeastOneExists(hasText("Bravo", substring = true), 10_000)
        // The row of the 2nd change: its „הסר“ is the button level with its sentence.
        val sentence = compose.onNode(hasText("Bravo", substring = true)).fetchSemanticsNode().boundsInRoot.center.y
        val remove = compose.onAllNodesWithText("Remove").fetchSemanticsNodes()
            .minBy { kotlin.math.abs(it.boundsInRoot.center.y - sentence) }
        with(rig) { compose.onNode(androidx.compose.ui.test.SemanticsMatcher("that row") { it.id == remove.id }).tap() }
        until { named("Bravo").isEmpty() }
        assertThat(rig.live().flatMap { e -> e.items.map { it.name } }).containsExactlyElementsIn(names - "Bravo")
        assertThat(rig.taps).isEqualTo(2)
    }

    @Test
    fun `F61_U2 F65_G4 SC-H4 a deleted item back from home - the bar's Changes, its Restore = 2 taps (1_8 3)`() {
        val id = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        runBlocking { rig.food.softDeleteMany(listOf(id)) }
        rig.log("Tea", 2.0, MealSlot.BREAKFAST) // a newer change: the bar no longer names the delete
        app()
        with(rig) { compose.onNode(hasText("Changes (", substring = true)).tap() }
        compose.waitUntilAtLeastOneExists(hasText("Restore"), 10_000)
        with(rig) { compose.onNodeWithText("Restore").tap() }
        until { named("Toast").isNotEmpty() }
        assertThat(rig.taps).isEqualTo(2) // 1.8: ⋮ › Recently deleted › Restore = 3
    }

    @Test
    fun `F65_G4 SC-H4 a workout from home - + Workout opens the workout log in 1 tap (1_8 2)`() {
        app()
        compose.scrollTo("+ Workout")
        with(rig) { compose.onNodeWithText("+ Workout").tap() }
        assertThat(at).isEqualTo(At.WORKOUT)
        assertThat(rig.taps).isEqualTo(1)
    }
}
