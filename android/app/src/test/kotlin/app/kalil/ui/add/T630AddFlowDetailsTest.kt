package app.kalil.ui.add

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.MealTray
import app.kalil.core.food.Nutrients
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoodDraft
import app.kalil.food.UndoEvents
import app.kalil.qa.journalGroups
import app.kalil.ui.HIGHLIGHT_REQUEST
import app.kalil.ui.eventually
import app.kalil.ui.finishAdd
import app.kalil.ui.food.EntryFocus
import app.kalil.ui.food.highlighted
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.FoodRoute
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 012 T630 (FR-W60…W63, A-11, A-31, A-32; F63 re-run): Add food's details — a tray item opens the one editor and
 * returns to the tray, the scanner from the search field's end (the method button went), „סרוק עוד“ for 10 s after a
 * scan, and the rows just added tinted for 2 s back in Food (static with reduce motion).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class T630AddFlowDetailsTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val food = FoodRepository(t.db, t.dayClock)
    private val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    private val undo = UndoEvents()

    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /** As TodayRig closes: the view models' flows stop and Room settles before the database closes. */
    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        Thread.sleep(SETTLE_MS)
        t.close()
    }

    private var taps = 0
    private val methods = mutableListOf<CaptureMethod>()
    private var edited: MealTray.Item? = null

    private fun SemanticsNodeInteraction.tap() = also {
        taps++
        performClick()
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun live() = runBlocking { t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private fun vm(handle: SavedStateHandle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))) =
        app.kalil.data.testAddFood(
            handle,
            library,
            undo,
            food,
            t,
            bank = emptyList(),
        ).also { made += it }

    /** Add food as KalilApp hosts it; a tray item to edit opens [EditEntrySheet] as `EntryEditorHost` does. */
    private fun show(vm: AddFoodViewModel) = compose.setContent {
        run {
            var editing by remember { mutableStateOf<MealTray.Item?>(null) }
            KalilTheme {
                AddFoodRoute(
                    onBack = {},
                    onLogged = {},
                    onMethod = { m, _ -> methods += m },
                    viewModel = vm,
                    onEditItem = {
                        edited = it
                        editing = it
                    },
                )
                editing?.let { item ->
                    val sheet = remember(item) {
                        app.kalil.ui.edit.EditEntryViewModel(SavedStateHandle(), food, undo, t.dayClock)
                            .also { it.open(item.entryId, item.itemId) }
                            .also { made += it }
                    }
                    app.kalil.ui.edit.EditEntrySheet(sheet, onClose = { editing = null })
                }
            }
        }
    }

    private fun saveFood(name: String, kcal: Double) = runBlocking {
        library.saveFood(MyFoodDraft(FoodDefinition(name, FoodBasis.PER_100G, 100.0, Nutrients(kcal, 1.0, 1.0, 1.0))))
    }

    private fun addBySearch(name: String) {
        compose.onNode(hasSetTextAction()).performTextInput(name)
        compose.waitUntilAtLeastOneExists(hasTestTag("pick-add-$name"), 10_000)
        compose.onNodeWithContentDescription("Log $name, the usual amount").tap()
    }

    /** A step of the flow logged [names] (a scan when [source] is BARCODE) — as BarcodeViewModel emits it. */
    private fun stepLogs(source: FoodSource, vararg names: String): String {
        val outcome = runBlocking {
            food.log(
                LogRequest(
                    source,
                    names.map { NewItem(it, 100.0, 120.0, 5.0, 10.0, 3.0, ItemOrigin.BARCODE) },
                    MealSlot.LUNCH,
                ),
            )
        } as LogOutcome.Logged
        undo.emit(outcome)
        return outcome.entryId
    }

    private fun scanIcon() = compose.onNodeWithContentDescription("Scan a barcode")

    @Test
    fun `FR-W61 A-31 the scanner sits at the search field's end, 48 dp - one tap, and the method button is gone`() {
        show(vm())
        compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
        scanIcon().assertHasClickAction()
        val icon = compose.onNodeWithTag(SEARCH_SCAN_TAG).getUnclippedBoundsInRoot()
        val field = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        // The icon draws at 40 dp; its touch target is 48 dp (Material's minimum interactive size).
        val touch = compose.onNodeWithTag(SEARCH_SCAN_TAG).fetchSemanticsNode().touchBoundsInRoot
        val px48 = 48 * androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .resources.displayMetrics.density
        assertThat(touch.width).isAtLeast(px48 - 1f)
        assertThat(touch.height).isAtLeast(px48 - 1f)
        assertThat(icon.left).isGreaterThan((field.left + field.right) / 2) // English: the end is on the right
        // A-31: Food's "+" sheet keeps „ברקוד“; Add food's own method button went.
        compose.onNode(hasText("Barcode")).assertDoesNotExist()
        taps = 0
        scanIcon().tap()
        assertThat(methods).containsExactly(CaptureMethod.BARCODE)
        assertThat(taps).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `FR-W61 Hebrew RTL - the icon reads Scan a barcode in Hebrew and sits on the left`() {
        show(vm())
        compose.waitUntilAtLeastOneExists(hasContentDescription("סריקת ברקוד"), 10_000)
        val icon = compose.onNodeWithTag(SEARCH_SCAN_TAG).getUnclippedBoundsInRoot()
        val field = compose.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        assertThat(icon.right).isLessThan((field.left + field.right) / 2)
    }

    @Test
    fun `FR-W62 F63_G6 a scan adds to the tray - Scan another leads for 10 s and opens the scanner again`() {
        show(vm())
        compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
        scanIcon().tap() // the step opens (the camera itself is device-only)
        stepLogs(FoodSource.BARCODE, "Cornflakes")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added", substring = true), 10_000)
        compose.waitUntilAtLeastOneExists(hasText("Scan another"), 10_000)
        // First action: the tray's top line, above the meal's line and „סיום“.
        val more = compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).getUnclippedBoundsInRoot()
        val done = compose.onNodeWithText("Done").getUnclippedBoundsInRoot()
        assertThat(more.bottom).isAtMost(done.top)
        assertThat(more.height).isAtLeast(48.dp)
        methods.clear()
        compose.onNodeWithText("Scan another").tap()
        assertThat(methods).containsExactly(CaptureMethod.BARCODE)
        // The second scan lands in the same tray, „סרוק עוד“ again; after 10 s it steps aside.
        stepLogs(FoodSource.BARCODE, "Milk")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added", substring = true), 10_000)
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(SCAN_MORE_MILLIS - 1_000)
        compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).assertExists()
        compose.mainClock.advanceTimeBy(2_000)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).assertDoesNotExist()
        compose.onNodeWithText("Done").assertExists()
    }

    /** T687 F80 E3: long Hebrew/English names and 30 items at 200 % — the tray's line and „סרוק עוד“ stay reachable. */
    @Test
    fun `F80_E3 long names and 30 items at 200 percent - the tray line, Scan another and Done stay on screen`() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        try {
            show(vm())
            compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
            val long = "Greek yogurt 5% with honey and granola · יוגורט יווני עם דבש וגרנולה"
            scanIcon().tap()
            stepLogs(FoodSource.BARCODE, "$long 1")
            (2..30).forEach { n ->
                // scan after scan, as at the shelf: each lands in the same tray
                compose.waitUntilAtLeastOneExists(hasText("Lunch: ${n - 1} added", substring = true), 10_000)
                compose.waitUntilAtLeastOneExists(hasText("Scan another"), 10_000)
                compose.onNodeWithText("Scan another").tap()
                stepLogs(FoodSource.BARCODE, "$long $n")
            }
            compose.waitUntilAtLeastOneExists(hasText("Lunch: 30 added", substring = true), 10_000)
            compose.waitUntilAtLeastOneExists(hasText("Scan another"), 10_000)
            val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
            listOf(
                compose.onNodeWithTag(TRAY_SCAN_MORE_TAG),
                compose.onNodeWithText("Done"),
                compose.onNode(hasText("Lunch: 30 added", substring = true)),
            ).forEachIndexed { i, n ->
                n.assertIsDisplayed()
                val b = n.getUnclippedBoundsInRoot()
                assertThat(b.bottom.value).isAtMost(with(compose.density) { root.bottom.toDp().value } + 1f)
                if (i < 2) assertThat(b.height).isAtLeast(48.dp) // the two buttons; the line is words
            }
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
        }
    }

    @Test
    fun `R-9 WCAG 2_2_1 with TalkBack on Scan another never times out`() {
        val a11y = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        org.robolectric.Shadows.shadowOf(a11y).setTouchExplorationEnabled(true)
        try {
            show(vm())
            compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
            scanIcon().tap()
            stepLogs(FoodSource.BARCODE, "Cornflakes")
            compose.waitUntilAtLeastOneExists(hasText("Scan another"), 10_000)
            compose.mainClock.autoAdvance = false
            compose.mainClock.advanceTimeBy(SCAN_MORE_MILLIS * 3)
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).assertExists() // he reaches it at his own pace
        } finally {
            org.robolectric.Shadows.shadowOf(a11y).setTouchExplorationEnabled(false)
        }
    }

    @Test
    fun `F69_G3 scan, Scan another, scan, Scan another, scan - three items in one tray, 1 + 1 + 1 taps`() {
        show(vm())
        compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
        taps = 0
        scanIcon().tap()
        stepLogs(FoodSource.BARCODE, "Cornflakes")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added", substring = true), 10_000)
        listOf("Milk" to 2, "Banana" to 3).forEach { (name, n) ->
            compose.waitUntilAtLeastOneExists(hasText("Scan another"), 10_000)
            compose.onNodeWithText("Scan another").tap()
            stepLogs(FoodSource.BARCODE, name)
            compose.waitUntilAtLeastOneExists(hasText("Lunch: $n added", substring = true), 10_000)
        }
        assertThat(taps).isEqualTo(3) // P10: 1 + 1 + 1
        assertThat(methods).containsExactly(CaptureMethod.BARCODE, CaptureMethod.BARCODE, CaptureMethod.BARCODE)
        assertThat(live()).hasSize(3)
        assertThat(live().map { it.mealSlot }.toSet()).containsExactly(MealSlot.LUNCH)
    }

    /** F69 I1: the editor's draft is screen state — a process death drops it; the saved item and the tray stay. */
    @Test
    fun `F69_I1 process death with the tray editor open - the tray rebuilds, no half-saved item`() {
        saveFood("Apple", 52.0)
        val handle = SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name))
        var current by mutableStateOf(vm(handle))
        var editing by mutableStateOf<MealTray.Item?>(null)
        compose.setContent {
            KalilTheme {
                AddFoodRoute(
                    onBack = {},
                    onLogged = {},
                    onMethod = { _, _ -> },
                    viewModel = current,
                    onEditItem = { editing = it },
                )
                editing?.let { item ->
                    val sheet = remember(item) {
                        app.kalil.ui.edit.EditEntryViewModel(SavedStateHandle(), food, undo, t.dayClock)
                            .also { it.open(item.entryId, item.itemId) }
                            .also { made += it }
                    }
                    app.kalil.ui.edit.EditEntrySheet(sheet, onClose = { editing = null })
                }
            }
        }
        addBySearch("Apple")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added · 52 kcal"), 10_000)
        compose.onNodeWithText("Lunch: 1 added · 52 kcal").tap()
        compose.onNodeWithTag(TRAY_ITEM_TAG).tap()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Twice this item"), 10_000)
        compose.onNodeWithContentDescription("Twice this item").tap()
        until { compose.onAllNodes(hasText("Amount of Apple") and hasText("200")).fetchSemanticsNodes().isNotEmpty() }
        val groups = t.db.journalGroups()
        val entry = live().single()
        // The process dies: the screen state (the open editor and its draft) is gone, a new view model reads the
        // same saved state (A-17 of 011) — as T609's F63_I2 does.
        compose.runOnIdle {
            editing = null
            current = vm(SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) }))
        }
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added · 52 kcal"), 10_000)
        compose.onNode(hasText("Amount of Apple")).assertDoesNotExist()
        assertThat(runBlocking { food.get(entry.id) }!!.kcal).isEqualTo(52.0)
        assertThat(t.db.journalGroups()).isEqualTo(groups)
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `FR-W62 F63_B2 an item from the search never offers Scan another`() {
        saveFood("Apple", 52.0)
        show(vm())
        addBySearch("Apple")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added", substring = true), 10_000)
        compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).assertDoesNotExist()
        // A manual step (not a scan) neither.
        scanIcon().tap()
        stepLogs(FoodSource.MANUAL, "Soup")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 2 added", substring = true), 10_000)
        compose.onNodeWithTag(TRAY_SCAN_MORE_TAG).assertDoesNotExist()
    }

    @Test
    fun `F69_G2 FR-W60 A-32 A-19 a one-item tray row opens the item editor in 1 tap - x2, Save, back to the tray`() {
        saveFood("Apple", 52.0)
        show(vm())
        addBySearch("Apple")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added · 52 kcal"), 10_000)
        compose.onNodeWithText("Lunch: 1 added · 52 kcal").tap() // expands
        val before = t.db.journalGroups().size
        taps = 0
        compose.onNodeWithTag(TRAY_ITEM_TAG).tap()
        assertThat(taps).isEqualTo(1) // A-19: 1 tap from the expanded tray
        val entry = live().single()
        assertThat(edited?.entryId).isEqualTo(entry.id)
        assertThat(edited?.itemId).isEqualTo(runBlocking { food.get(entry.id) }!!.items.single().id)
        // The item editor: only the item, with ×½ ×1 ×2.
        compose.waitUntilAtLeastOneExists(hasContentDescription("Twice this item"), 10_000)
        compose.onNodeWithContentDescription("Twice this item").tap()
        until { compose.onAllNodes(hasText("Amount of Apple") and hasText("200")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save").tap()
        until { runBlocking { food.get(entry.id) }!!.kcal == 104.0 }
        // Back on the tray: the item edited, its total follows; one EDIT group, nothing else written.
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added · 104 kcal"), 10_000)
        compose.onNode(hasText("Save")).assertDoesNotExist()
        val groups = t.db.journalGroups().drop(before)
        assertThat(groups).hasSize(1)
        assertThat(groups.single().kind).isEqualTo(Kind.EDIT)
        assertThat(live()).hasSize(1)
    }

    @Test
    fun `A-32 a tray row of a several-item meal opens the meal editor (no item), the tray's x stays`() {
        show(vm())
        compose.waitUntilAtLeastOneExists(hasContentDescription("Scan a barcode"), 10_000)
        scanIcon().tap()
        val id = stepLogs(FoodSource.CLAUDE, "Hummus", "Pita")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added", substring = true), 10_000)
        compose.onNodeWithText("Lunch: 1 added", substring = true).tap()
        compose.onNodeWithContentDescription("Remove Hummus, Pita").assertExists() // ✕ stays
        compose.onNodeWithTag(TRAY_ITEM_TAG).tap()
        assertThat(edited?.entryId).isEqualTo(id)
        assertThat(edited?.itemId).isNull()
        compose.waitUntilAtLeastOneExists(hasText("Amount of Hummus"), 10_000)
        compose.onNode(hasText("Amount of Pita")).assertExists()
    }

    @Test
    fun `FR-W60 TalkBack - each tray item says it edits, every touch target is 48 dp`() {
        saveFood("Apple", 52.0)
        show(vm())
        addBySearch("Apple")
        compose.waitUntilAtLeastOneExists(hasText("Lunch: 1 added · 52 kcal"), 10_000)
        compose.onNodeWithText("Lunch: 1 added · 52 kcal").tap()
        val node = compose.onNodeWithTag(TRAY_ITEM_TAG).fetchSemanticsNode()
        assertThat(node.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].label).isEqualTo("Edit")
        // T634 R-10: TalkBack names the control type too ("Edit, button").
        assertThat(node.config[androidx.compose.ui.semantics.SemanticsProperties.Role])
            .isEqualTo(androidx.compose.ui.semantics.Role.Button)
        assertThat(compose.onNodeWithTag(TRAY_ITEM_TAG).getUnclippedBoundsInRoot().height).isAtLeast(48.dp)
        assertThat(compose.onAllNodesWithTag(TRAY_ITEM_TAG).fetchSemanticsNodes()).hasSize(1)
    }

    // --- FR-W63: „סיום“ back in Food tints the rows just added for 2 s ---

    private lateinit var nav: NavHostController

    private fun host() = compose.setContent {
        nav = rememberNavController()
        NavHost(nav, TodayRoute) {
            composable<TodayRoute> {}
            composable<FoodRoute> {}
            composable<AddFoodDest> {}
        }
    }

    @Test
    fun `FR-W63 A-11 Done from a flow begun in Food hands Food every entry the flow added`() {
        host()
        compose.runOnIdle { nav.navigate(FoodRoute) }
        compose.runOnIdle { nav.navigate(AddFoodDest(slot = "LUNCH")) }
        compose.runOnIdle { nav.finishAdd(setOf("e1", "e2")) }
        compose.runOnIdle {
            val top = nav.currentBackStackEntry!!
            assertThat(top.destination.hasRoute(FoodRoute::class)).isTrue()
            assertThat(top.savedStateHandle.get<ArrayList<String>>(HIGHLIGHT_REQUEST)).containsExactly("e1", "e2")
        }
    }

    @Test
    fun `FR-W63 F63_G5 Done from a flow begun on Today - back to Today, nothing to tint`() {
        host()
        compose.runOnIdle { nav.navigate(AddFoodDest()) }
        compose.runOnIdle { nav.finishAdd(setOf("e1")) }
        compose.runOnIdle {
            val top = nav.currentBackStackEntry!!
            assertThat(top.destination.hasRoute(TodayRoute::class)).isTrue()
            assertThat(top.savedStateHandle.get<ArrayList<String>>(HIGHLIGHT_REQUEST)).isNull()
        }
    }

    @Test
    fun `A-11 EntryFocus - a set of ids is tinted, the list scrolls to the latest, one id still works`() {
        val focus = EntryFocus()
        focus.show(linkedSetOf("e1", "e2", "e3"))
        assertThat(focus.highlight).containsExactly("e1", "e2", "e3")
        assertThat(focus.scrollTo).isEqualTo("e3")
        focus.show("e9")
        assertThat(focus.highlight).containsExactly("e9")
        assertThat(focus.scrollTo).isEqualTo("e9")
    }

    @Test
    fun `F69_E3 A-11 reduce motion - the tint is there at once, static (no fade)`() {
        var tint = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    tint = MaterialTheme.colorScheme.secondaryContainer.toArgb()
                    Box(Modifier.size(48.dp).testTag("tinted").highlighted(true))
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val bitmap = compose.onNodeWithTag("tinted").captureToImage().asAndroidBitmap()
        assertThat(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)).isEqualTo(tint)
        compose.mainClock.autoAdvance = true
    }
}

private const val SETTLE_MS = 300L
