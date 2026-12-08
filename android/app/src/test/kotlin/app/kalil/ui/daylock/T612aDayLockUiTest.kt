package app.kalil.ui.daylock

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.day.DayStateKind
import app.kalil.core.journal.Area
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.DayClosedException
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.qa.journalGroups
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.changes.ChangesContent
import app.kalil.ui.changes.ChangesViewModel
import app.kalil.ui.clickOnScreen
import app.kalil.ui.eventually
import app.kalil.ui.food.DAY_LOCKED_TAG
import app.kalil.ui.food.gated
import app.kalil.ui.food.openCapture
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T612a (D-94, owner 2026-12-04): on a closed day the Food area and home show „היום סגור ✓ · פתח מחדש“ instead of
 * „+ הוסף“ (one tap reopens); every food capture asks „<day> סגור. לפתוח אותו ולהוסיף?“ first while water, weight and
 * movement don't; the app's one dialog reopens and then runs the same write — or cancels and writes nothing.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T612aDayLockUiTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val today = "2026-11-07"

    @After fun close() = rig.close()

    private fun days() = DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock, changes = rig.food.changes)

    private fun closeToday() = runBlocking { days().setState(today, DayStateKind.COMPLETE) }

    private fun state() = runBlocking { days().get(today)?.state }

    private val rice = NewItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, ItemOrigin.MANUAL)

    @Test
    fun `F79_R1 F-D94 the Food area of a closed day - the locked line, no per-meal add, no FAB - one tap reopens`() {
        rig.log("Toast", 250.0, MealSlot.BREAKFAST)
        closeToday()
        compose.setContent { rig.Food() }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertExists()
        val addToMeal = ctx.getString(R.string.add_to_meal_cd, ctx.getString(R.string.slot_lunch))
        compose.onAllNodesWithContentDescription(addToMeal).assertCountEquals(0)
        compose.onAllNodesWithContentDescription(ctx.getString(R.string.capture_camera)).assertCountEquals(0)
        // TalkBack reads one action that says what it does.
        compose.onNodeWithTag(DAY_LOCKED_TAG).assert(
            SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.ContentDescription,
                listOf(ctx.getString(R.string.day_locked_cd)),
            ),
        )
        compose.onNodeWithTag(DAY_LOCKED_TAG).performClick()
        compose.eventually { state() == null && !rig.vm.state.value.dayComplete }
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertDoesNotExist()
        compose.eventually {
            compose.onAllNodesWithContentDescription(addToMeal).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `F-D94 home's Food card on a closed day reads Day closed - Reopen, and reopens in one tap`() {
        closeToday()
        compose.setContent { rig.Today() }
        compose.eventually { !rig.vm.state.value.loading && rig.vm.state.value.dayComplete }
        val pill = ctx.getString(R.string.day_locked_pill)
        compose.eventually { runCatching { compose.onNodeWithText(pill).assertExists() }.isSuccess }
        compose.onNodeWithText(pill).performClick()
        compose.eventually { state() == null }
        val add = ctx.getString(R.string.area_quick_add)
        compose.eventually { runCatching { compose.onNodeWithText(add).assertExists() }.isSuccess }
    }

    @Test
    fun `F79_M1 F80_E2 F-D94 every food capture of a closed day asks first - water, weight and movement never do`() {
        val closed = TodaySamples.lunchtime.copy(dayState = DayStateKind.PARTIAL, day = today, dayOffset = 0)
        val opened = mutableListOf<CaptureMethod>()
        val asked = mutableListOf<String>()
        var pending: (() -> Unit)? = null
        // The rule under rememberDayCapture: open what was tapped, or (food on a closed day) ask first.
        val open = openCapture(closed, { m, _ -> opened += m }, { _, _, _ -> }, { _, _ -> }, {}, {
            opened += CaptureMethod.WATER
        })
        val capture = gated(closed, open) { m, slot ->
            asked += closed.day
            pending = { open(m, slot) }
        }
        listOf(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT).forEach { capture(it, null) }
        assertThat(opened).containsExactly(CaptureMethod.WATER, CaptureMethod.WEIGHT, CaptureMethod.WORKOUT)
        assertThat(asked).isEmpty()
        for (m in listOf(CaptureMethod.CLAUDE, CaptureMethod.FAVORITE, CaptureMethod.BARCODE, CaptureMethod.MANUAL)) {
            capture(m, MealSlot.LUNCH)
            assertThat(asked.last()).isEqualTo(today)
            assertThat(opened.last()).isNotEqualTo(m) // nothing opened yet
            pending!!.invoke() // „פתח והוסף“ → the same screen
            assertThat(opened.last()).isEqualTo(m)
        }
        // An open day never asks.
        val openDay = closed.copy(dayState = null)
        gated(openDay, openCapture(openDay, { m, _ -> opened += m }, { _, _, _ -> }, { _, _ -> }, {}, {})) { _, _ ->
            asked += "x"
        }(CaptureMethod.FAVORITE, null)
        assertThat(asked).doesNotContain("x")
    }

    /** F1-37 (H2-9): the question names its day — today here, Sat 7.11. */
    private val asked get() = ctx.getString(R.string.day_locked_ask, "Saturday · 7.11")

    private fun blockedLog() {
        try {
            runBlocking { rig.food.log(LogRequest(FoodSource.MANUAL, listOf(rice), slot = MealSlot.LUNCH)) }
        } catch (_: DayClosedException) {
            // the write path refused it; its ask waits
        }
    }

    @Test
    fun `F-D94 the dialog - Reopen and add reopens the day as its own change, then writes the same item once`() {
        closeToday()
        blockedLog()
        assertThat(rig.live()).isEmpty()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText(asked).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.day_locked_open_add)).performClick()
        compose.eventually { rig.live().size == 1 }
        assertThat(state()).isNull()
        compose.onNodeWithText(asked).assertDoesNotExist()
        val kinds = runBlocking { rig.t.db.changeJournalDao().all() }.groupBy { it.groupId }.values
            .map { rows -> rows.first().kind }
        // close, reopen, add: three groups — the reopen is undoable on its own in „שינויים“.
        assertThat(kinds).hasSize(3)
    }

    @Test
    fun `F-D94 the dialog - Cancel writes nothing and keeps the day closed`() {
        closeToday()
        blockedLog()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText(ctx.getString(R.string.day_locked_cancel)).performClick()
        compose.onNodeWithText(asked).assertDoesNotExist()
        compose.waitForIdle()
        assertThat(rig.live()).isEmpty()
        assertThat(state()).isEqualTo(DayStateKind.COMPLETE)
        assertThat(rig.food.changes.dayLockAsks.ask.value).isNull()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F-D94 Hebrew - the dialog and the line speak his language, masculine and calm`() {
        closeToday()
        blockedLog()
        val vm = DayLockViewModel(rig.food.changes.dayLockAsks, days())
        compose.setContent { KalilTheme { DayLockDialogHost(vm) } }
        compose.onNodeWithText("יום שבת · 7.11 סגור. לפתוח אותו ולהוסיף?").assertExists()
        compose.onNodeWithText("פתח והוסף").assertExists()
        compose.onNodeWithText("ביטול").assertExists()
        assertThat(ctx.getString(R.string.day_locked_cd)).isEqualTo("היום סגור. פתח מחדש כדי לשנות אוכל")
    }

    // J12: the app's places for one journey — Food (with its close-day footer and sheet), home, Add food and the
    // changes list — with the one day-lock dialog over all of them, as KalilApp hosts it.
    private enum class At { FOOD, HOME, ADD, CHANGES }

    private var at by mutableStateOf(At.FOOD)
    private val lock by lazy { DayLockViewModel(rig.food.changes.dayLockAsks, rig.days) }
    private val changes by lazy {
        ChangesViewModel(ChangeJournalRepository(rig.t.db, rig.food.changes), rig.t.dayClock)
    }
    private var addVm: app.kalil.ui.add.AddFoodViewModel? = null

    private fun journey() = compose.setContent {
        when (at) {
            At.FOOD -> rig.TodayWithCloseDay(food = true)
            At.HOME -> rig.Today()
            At.ADD -> KalilTheme {
                val vm = addVm ?: app.kalil.data.testAddFood(
                    SavedStateHandle(mapOf("slot" to MealSlot.LUNCH.name)),
                    rig.library,
                    rig.undo,
                    rig.food,
                    rig.t,
                    bank = emptyList(),
                ).also { addVm = it }
                app.kalil.ui.add.AddFoodRoute(onBack = {}, onLogged = {}, onMethod = { _, _ -> }, viewModel = vm) {}
            }
            At.CHANGES -> KalilTheme {
                val ui by changes.state.collectAsState()
                ui?.let { ChangesContent(it, changes, onOpenRecentlyDeleted = {}) }
            }
        }
        KalilTheme { DayLockDialogHost(lock) }
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun profile() = runBlocking {
        val now = rig.t.clock.millis()
        app.kalil.data.repo.ProfileRepository(rig.t.db.profileDao(), rig.t.dayClock).save(
            app.kalil.data.entity.ProfileEntity(
                createdAt = now,
                updatedAt = now,
                sex = app.kalil.core.target.Sex.MALE,
                birthYear = 1988,
                heightCm = 178.0,
                activityLevel = app.kalil.core.target.ActivityLevel.LIGHT,
                goalWeightKg = 80.0,
                paceKgPerWeek = 0.5,
                manualTargetKcal = 2000,
                proteinTargetG = 140,
            ),
        )
    }

    private val heading = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading)

    private fun closeButton(label: String) =
        hasText(label) and !heading and hasAnyAncestor(isDialog()) and hasClickAction()

    /** Food's „סגור את היום“, then the sheet's own button: [button] is „סגור כחלקי“ while a meal is still open. */
    private fun closeFromFood(button: String = "Close the day") {
        at = At.FOOD
        until { rig.screenLoaded() }
        compose.scrollTo("Close the day")
        compose.onNode(hasText("Close the day") and hasClickAction() and !hasAnyAncestor(isDialog())).clickOnScreen()
        val close = closeButton(button)
        compose.waitUntilAtLeastOneExists(close, 10_000)
        compose.onNode(close).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitUntilDoesNotExist(close, 10_000)
    }

    /** Add food's "+" on Rice (the search typed one character at a time). */
    private fun plusRice() {
        at = At.ADD
        val field = hasSetTextAction() and !hasAnyAncestor(isDialog())
        compose.waitUntilAtLeastOneExists(field, 10_000)
        if (compose.onAllNodes(hasContentDescription("Log Rice, the usual amount")).fetchSemanticsNodes().isEmpty()) {
            "Rice".forEach { compose.onNode(field).performTextInput(it.toString()) }
        }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Log Rice, the usual amount"), 10_000)
        compose.onNodeWithContentDescription("Log Rice, the usual amount").clickOnScreen()
    }

    private fun groups() = rig.t.db.journalGroups()

    private fun rice() = rig.live().filter { e -> e.items.any { it.name == "Rice" } }

    /**
     * J12: close the day as partial from Food's sheet; water and weight still log without a question; Add food's "+"
     * asks „<day> סגור. לפתוח אותו ולהוסיף?“ — Cancel keeps the day closed and writes nothing (the food is still there
     * to add), „פתח והוסף“ reopens as its own change and writes the item once; close again (all logged → complete);
     * the bar's Undo of that close, then the reopen undone from „שינויים“ closes the day as it was.
     */
    @Test
    fun `J12 F-D94 close partial - water and weight log, food asks, Cancel, Reopen and add, close, undo both`() {
        profile()
        rig.log("Eggs", 300.0, MealSlot.BREAKFAST)
        runBlocking {
            rig.library.saveFood(
                app.kalil.food.MyFoodDraft(
                    app.kalil.core.food.FoodDefinition(
                        "Rice",
                        app.kalil.core.food.FoodBasis.PER_100G,
                        100.0,
                        app.kalil.core.food.Nutrients(130.0, 3.0, 28.0, 0.3),
                    ),
                ),
            )
        }
        val start = groups().size
        journey()
        closeFromFood("Close as partial")
        until { state() == DayStateKind.PARTIAL } // lunch is still open
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertExists()
        // Water and weight never ask
        at = At.HOME
        until { rig.screenLoaded() }
        val cups = runBlocking { rig.t.db.waterEntryDao().all() }.size
        compose.onNode(hasContentDescription("Log again: Water", substring = true)).clickOnScreen()
        until { runBlocking { rig.t.db.waterEntryDao().all() }.size == cups + 1 }
        rig.vm.logWeight(81.0)
        until { runBlocking { rig.t.db.weightEntryDao().all() }.any { it.kg == 81.0 } }
        compose.onNode(hasText(asked)).assertDoesNotExist()
        assertThat(state()).isEqualTo(DayStateKind.PARTIAL)
        // Add food asks; Cancel writes nothing and keeps the day closed
        plusRice()
        compose.waitUntilAtLeastOneExists(hasText(asked), 10_000)
        val beforeCancel = groups()
        compose.onNodeWithText(ctx.getString(R.string.day_locked_cancel)).performClick()
        compose.waitUntilDoesNotExist(hasText(asked), 10_000)
        compose.waitForIdle()
        assertThat(rice()).isEmpty()
        assertThat(state()).isEqualTo(DayStateKind.PARTIAL)
        assertThat(groups()).isEqualTo(beforeCancel)
        compose.onNodeWithContentDescription("Log Rice, the usual amount").assertExists() // still there to add
        // „פתח והוסף“: the reopen is its own change, the item is written once
        plusRice()
        compose.waitUntilAtLeastOneExists(hasText(asked), 10_000)
        compose.onNodeWithText(ctx.getString(R.string.day_locked_open_add)).performClick()
        until { rice().size == 1 }
        assertThat(state()).isNull()
        compose.waitForIdle()
        assertThat(rice()).hasSize(1)
        // Close again: everything due is logged → complete
        closeFromFood()
        until { state() == DayStateKind.COMPLETE }
        // The bar's Undo of the close never asks
        until { rig.barOnNewest() }
        compose.onNode(hasText("Undo") and hasAnyAncestor(hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG)))
            .clickOnScreen()
        until { state() == null }
        compose.onNode(hasText(asked)).assertDoesNotExist()
        // The reopen undone from „שינויים“: the day is closed again as it was (partial)
        at = At.CHANGES
        compose.waitUntilAtLeastOneExists(hasText("Day reopened", substring = true), 10_000)
        // Two rows read „Day reopened“: the close's Undo (newest, on top) and the reopen (older, lower) — its row.
        val y = compose.onAllNodes(hasText("Day reopened", substring = true)).fetchSemanticsNodes()
            .maxOf { it.boundsInRoot.center.y }
        val verb = compose.onAllNodes(hasClickAction() and hasText("Undo")).fetchSemanticsNodes()
            .minBy { kotlin.math.abs(it.boundsInRoot.center.y - y) }
        compose.onNode(SemanticsMatcher("the reopen's Undo") { it.id == verb.id }).performClick()
        until { state() == DayStateKind.PARTIAL }
        assertThat(rice()).hasSize(1) // the food stays
        val g = groups().drop(start)
        val kinds = g.map { it.kind }
        // close · water · weight · reopen · Rice · close · undo close · undo reopen
        assertThat(kinds).containsExactly(
            Kind.DAY,
            Kind.ADD,
            Kind.ADD,
            Kind.DAY,
            Kind.ADD,
            Kind.DAY,
            Kind.REVERT,
            Kind.REVERT,
        ).inOrder()
        assertThat(g.map { it.area }.subList(1, 3)).containsExactly(Area.WATER, Area.WEIGHT).inOrder()
        assertThat(g[6].revertsGroupId).isEqualTo(g[5].groupId)
        assertThat(g[7].revertsGroupId).isEqualTo(g[3].groupId)
    }

    /** J12 (fasted): „לא אכלתי היום בכלל“ closes FASTED; Add food then asks too, and Cancel writes nothing. */
    @Test
    fun `J12 F-D94 close fasted - Add food asks, Cancel writes nothing, the close's Undo from the bar never asks`() {
        profile()
        runBlocking {
            rig.library.saveFood(
                app.kalil.food.MyFoodDraft(
                    app.kalil.core.food.FoodDefinition(
                        "Rice",
                        app.kalil.core.food.FoodBasis.PER_100G,
                        100.0,
                        app.kalil.core.food.Nutrients(130.0, 3.0, 28.0, 0.3),
                    ),
                ),
            )
        }
        journey()
        until { rig.screenLoaded() }
        compose.scrollTo("Close the day")
        compose.onNode(hasText("Close the day") and hasClickAction() and !hasAnyAncestor(isDialog())).clickOnScreen()
        compose.waitUntilAtLeastOneExists(hasText("I didn't eat at all today"), 10_000)
        compose.onNode(hasText("I didn't eat at all today"))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitUntilAtLeastOneExists(hasText("Yes, I didn't eat"), 10_000)
        compose.onNode(hasText("Yes, I didn't eat"))
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        until { state() == DayStateKind.FASTED }
        plusRice()
        compose.waitUntilAtLeastOneExists(hasText(asked), 10_000)
        val before = groups()
        compose.onNodeWithText(ctx.getString(R.string.day_locked_cancel)).performClick()
        compose.waitUntilDoesNotExist(hasText(asked), 10_000)
        compose.waitForIdle()
        assertThat(rice()).isEmpty()
        assertThat(groups()).isEqualTo(before)
        assertThat(state()).isEqualTo(DayStateKind.FASTED)
        at = At.FOOD
        until { rig.barOnNewest() }
        compose.onNode(hasText("Undo") and hasAnyAncestor(hasTestTag(app.kalil.ui.changes.CHANGE_BAR_TAG)))
            .clickOnScreen()
        until { state() == null }
        compose.onNode(hasText(asked)).assertDoesNotExist()
        assertThat(groups().drop(before.size).map { it.kind }).containsExactly(Kind.REVERT)
    }
}
