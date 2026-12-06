package app.kalil.ui.changes

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.Area
import app.kalil.core.journal.BarAction
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.GroupMeta
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.qa.journalGroups
import app.kalil.ui.daylock.DayLockDialogHost
import app.kalil.ui.daylock.DayLockViewModel
import app.kalil.ui.edit.EditEntrySheet
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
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
 * 011 T605 (FR-H42, ux §6.2/§6.3, A-10): Today's delete offers its Undo in the change bar — no snackbar, no timeout —
 * then the effect verb „מחק שוב“; the bar is a polite live region with a pane title and a labelled ✕; at 200 % the
 * sentence wraps and is never cut.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChangeBarUiTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    @Test
    fun `F61_G1 T605 delete - the bar says what, Undo brings it back, Delete again removes it`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        compose.setContent { rig.Food() }
        compose.eventually {
            compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, CHANGE_BAR_TAG))
                .fetchSemanticsNodes().isNotEmpty()
        } // the log itself is a change
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        compose.eventually { rig.live().isEmpty() }
        compose.eventually { hasText("Deleted: Toast") }
        compose.mainClock.advanceTimeBy(NO_TIMEOUT_MS) // no timeout (ux §6.3)
        assertThat(hasText("Deleted: Toast")).isTrue()
        compose.onNodeWithText("Undo").assertExists().let { with(rig) { it.tap() } }
        compose.eventually { rig.live().size == 1 }
        compose.eventually { hasText("Back in Breakfast: Toast") }
        with(rig) { compose.onNodeWithText("Delete again").tap() }
        compose.eventually { rig.live().isEmpty() }
    }

    // J8 / J13: Food (its row opens the edit sheet, its header „שינויים“ opens the list), the changes list, and the
    // app's one day-lock dialog over both — as KalilApp hosts them.
    private var inChanges by mutableStateOf(false)
    private var editing by mutableStateOf<String?>(null)
    private val changes by lazy {
        // Scripted taps follow each other at once (R11's double-tap window has its own tests).
        ChangesViewModel(ChangeJournalRepository(rig.t.db, rig.food.changes), rig.t.dayClock).also {
            it.tapWindowMs = 0
            rig.made += it
        }
    }
    private val lock by lazy { DayLockViewModel(rig.food.changes.dayLockAsks, rig.days).also { rig.made += it } }

    private fun host() = compose.setContent {
        if (inChanges) {
            KalilTheme {
                val ui by changes.state.collectAsState()
                ui?.let {
                    ChangesContent(it, changes, onOpenRecentlyDeleted = {}, onOpenRow = { k ->
                        inChanges = false
                        editing = k.rowId
                    })
                }
            }
        } else {
            rig.Food(onOpenEntry = { editing = it.id }, onOpenChanges = { inChanges = true })
        }
        editing?.takeIf { !inChanges }?.let { id ->
            val vm = remember(id) {
                EditEntryViewModel(SavedStateHandle(mapOf("entryId" to id)), rig.food, rig.undo, rig.t.dayClock)
                    .also { rig.made += it }
            }
            KalilTheme { EditEntrySheet(vm, onClose = { editing = null }) }
        }
        KalilTheme { DayLockDialogHost(lock) }
    }

    /** On screen, without the bidi isolates around names and amounts (§11). */
    private fun shows(text: String) = androidx.compose.ui.test.SemanticsMatcher("shows \"$text\"") { n ->
        n.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .any { it.text.filterNot { c -> c in "\u2066\u2067\u2068\u2069\u200E\u200F" }.contains(text) }
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun groups() = rig.t.db.journalGroups()

    /**
     * J8 (F62_B1 on screen): the add of a meal later edited in its sheet can't be removed from „שינויים“ — the row says
     * „<name> נערך אחרי זה“, nothing is written, and „פתח“ opens that meal's editor.
     */
    @Test
    fun `J8 F62_B1 an add edited in its sheet - its Remove in Changes says edited after this, and Open opens it`() {
        val id = rig.log("Bagel", 250.0, MealSlot.BREAKFAST)
        host()
        until { rig.screenLoaded() }
        compose.scrollTo("Bagel")
        with(rig) { compose.onNode(androidx.compose.ui.test.hasText("Bagel") and hasClickAction()).tap() }
        val amount = compose.onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Amount of Bagel"))
        until { amount.fetchSemanticsNode().config[SemanticsProperties.EditableText].text == "100" }
        amount.performTextClearance()
        with(rig) { amount.type("150") }
        amount.performImeAction() // Done = Save
        until { runBlocking { rig.food.get(id) }!!.items.single().grams == 150.0 }
        until { editing == null }
        val edited = runBlocking { rig.food.get(id) }!!
        assertThat(groups().map { it.kind }).containsExactly(Kind.ADD, Kind.EDIT).inOrder()
        with(rig) { compose.onNodeWithContentDescription("Changes").tap() }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Remove"), 10_000)
        val before = runBlocking { rig.t.db.changeJournalDao().count() }
        with(rig) { compose.onNodeWithText("Remove").tap() } // the add's: the edit's verb is „Back to …“
        compose.waitUntilAtLeastOneExists(shows("Bagel was edited after this, so it can’t be undone here"), 10_000)
        assertThat(runBlocking { rig.t.db.changeJournalDao().count() }).isEqualTo(before)
        assertThat(runBlocking { rig.food.get(id) }).isEqualTo(edited) // nothing changed
        with(rig) { compose.onNodeWithText("Open").tap() }
        until { !inChanges && editing == id }
        val reopened = compose.onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Amount of Bagel"))
        until { reopened.fetchSemanticsNode().config[SemanticsProperties.EditableText].text == "150" }
    }

    /**
     * J13 (D11-03 on screen): after the day was closed, the Restore of an earlier delete asks „<day> סגור. לפתוח אותו
     * ולהוסיף?“ — Cancel writes nothing; the Undo of the close itself never asks and reopens the day.
     */
    @Test
    fun `J13 D11-03 Restore of a delete on a closed day asks - Cancel writes nothing, the close's Undo never asks`() {
        val toast = rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        rig.log("Tea", 2.0, MealSlot.BREAKFAST)
        host()
        until { rig.screenLoaded() }
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { runBlocking { rig.food.get(toast) }!!.entry.deletedAt != null }
        compose.eventually { hasText("Deleted: Toast") }
        runBlocking { rig.days.setState("2026-11-07", app.kalil.core.day.DayStateKind.COMPLETE) } // a newer change
        until { rig.vm.state.value.dayComplete }
        with(rig) { compose.onNodeWithContentDescription("Changes").tap() }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText("Restore"), 10_000)
        val before = groups()
        with(rig) { compose.onNodeWithText("Restore").tap() }
        val ask = "Saturday · 7.11 is closed. Reopen it and add?"
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText(ask), 10_000)
        compose.onNodeWithText("Cancel").performClick()
        compose.waitUntilDoesNotExist(androidx.compose.ui.test.hasText(ask), 10_000)
        compose.waitForIdle()
        assertThat(runBlocking { rig.food.get(toast) }!!.entry.deletedAt).isNotNull()
        assertThat(groups()).isEqualTo(before)
        assertThat(
            runBlocking {
                rig.days.get("2026-11-07")
            }?.state,
        ).isEqualTo(app.kalil.core.day.DayStateKind.COMPLETE)
        // The close's own row: its Undo passes without a question
        val close = changes.state.value!!.rows.single { it.row.group.kind == Kind.DAY }
        with(rig) { compose.onNodeWithText("Undo").tap() } // the close's row: its verb is Undo
        until { runBlocking { rig.days.get("2026-11-07") }?.state == null }
        compose.onNode(androidx.compose.ui.test.hasText(ask)).assertDoesNotExist()
        val g = groups().drop(before.size)
        assertThat(g.map { it.kind }).containsExactly(Kind.REVERT)
        assertThat(g.single().revertsGroupId).isEqualTo(close.row.group.groupId)
        assertThat(runBlocking { rig.food.get(toast) }!!.entry.deletedAt).isNotNull() // still deleted: not asked for
    }

    /**
     * D06 (owner decision, ux §6.3): each undo shows its effect verb — after an edit's Undo the bar offers „Change
     * again“, and it puts the edit back; after an add's Undo „Add again“ (J2 also on home).
     */
    @Test
    fun `D06 an edit's Undo offers Change again and an add's Undo offers Add again - each puts the change back`() {
        val id = rig.log("Bagel", 250.0, MealSlot.BREAKFAST)
        host()
        until { rig.screenLoaded() }
        compose.scrollTo("Bagel")
        with(rig) { compose.onNode(androidx.compose.ui.test.hasText("Bagel") and hasClickAction()).tap() }
        val amount = compose.onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Amount of Bagel"))
        until { amount.fetchSemanticsNode().config[SemanticsProperties.EditableText].text == "100" }
        amount.performTextClearance()
        with(rig) { amount.type("150") }
        amount.performImeAction()
        until { runBlocking { rig.food.get(id) }!!.items.single().grams == 150.0 }
        until { editing == null }
        until { groups().lastOrNull()?.kind == Kind.EDIT && rig.barOnNewest() }
        with(rig) { compose.onNode(barButton("Undo")).tap() }
        until { runBlocking { rig.food.get(id) }!!.items.single().grams == 100.0 }
        compose.waitUntilAtLeastOneExists(barButton("Change again"), 10_000)
        with(rig) { compose.onNode(barButton("Change again")).tap() }
        until { runBlocking { rig.food.get(id) }!!.items.single().grams == 150.0 }
        // An add: Undo removes it, „Add again“ brings the same row back
        val tea = rig.log("Tea", 2.0, MealSlot.BREAKFAST)
        until { rig.barOnNewest() && hasText("Added: Tea") }
        with(rig) { compose.onNode(barButton("Undo")).tap() }
        until { runBlocking { rig.food.get(tea) }!!.entry.deletedAt != null }
        compose.waitUntilAtLeastOneExists(barButton("Add again"), 10_000)
        with(rig) { compose.onNode(barButton("Add again")).tap() }
        until { runBlocking { rig.food.get(tea) }!!.entry.deletedAt == null }
        assertThat(groups().map { it.kind })
            .containsExactly(Kind.ADD, Kind.EDIT, Kind.REVERT, Kind.REVERT, Kind.ADD, Kind.REVERT, Kind.REVERT)
            .inOrder()
    }

    /** D06 in Hebrew: „מחק שוב“, „הוסף שוב“ and the edit's verb on the bar, each one button. */
    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `D06 Hebrew - the bar's effect verbs for a delete, an add and an edit`() {
        var action by mutableStateOf<BarAction>(BarAction.Redo(Kind.DELETE))
        compose.setContent { KalilTheme { ChangeBar(sample.copy(action = action), onAct = {}, onDismiss = {}) } }
        compose.onNode(barButton("מחק שוב")).assertExists()
        action = BarAction.Redo(Kind.ADD)
        compose.waitUntilAtLeastOneExists(barButton("הוסף שוב"), 5_000)
        action = BarAction.Redo(Kind.EDIT)
        compose.waitUntilAtLeastOneExists(barButton("החזר את השינוי"), 5_000)
        action = BarAction.Undo
        compose.waitUntilAtLeastOneExists(barButton("בטל"), 5_000)
    }

    /**
     * F12 M1 (added 1.9.1 finish): he switches English → עברית while the bar shows "Deleted: Toast" — the bar says
     * the same change in Hebrew („נמחק: Toast“) and its „בטל“ still brings Toast back.
     */
    @Test
    fun `F12_M1 language switched while the bar shows a delete - the same change in Hebrew, and its Undo works`() {
        rig.log("Toast", 160.0, MealSlot.BREAKFAST)
        var hebrew by mutableStateOf(false)
        compose.setContent {
            val base = androidx.compose.ui.platform.LocalContext.current
            val current = androidx.compose.ui.platform.LocalConfiguration.current
            val config = android.content.res.Configuration(current).apply {
                if (hebrew) setLocale(java.util.Locale.forLanguageTag("iw"))
            }
            // A wrapper of the activity (its result registry stays reachable) with the new locale, as a recreate gives.
            val ctx = remember(hebrew) {
                android.view.ContextThemeWrapper(base, base.theme).apply { applyOverrideConfiguration(config) }
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalContext provides ctx,
                androidx.compose.ui.platform.LocalConfiguration provides config,
            ) { rig.Food() }
        }
        compose.scrollTo("Toast")
        with(rig) {
            compose.onNodeWithContentDescription("More options: Toast").tap()
            compose.onNodeWithText("Delete").tap()
        }
        compose.eventually { rig.live().isEmpty() && hasText("Deleted: Toast") }
        val deleted = rig.bar.state.value!!.group.groupId
        hebrew = true
        compose.eventually { hasText("נמחק: Toast") }
        assertThat(hasText("Deleted: Toast")).isFalse()
        assertThat(rig.bar.state.value!!.group.groupId).isEqualTo(deleted)
        with(rig) { compose.onNode(barButton("בטל")).tap() }
        compose.eventually { rig.live().map { it.items.single().name } == listOf("Toast") }
        val last = runBlocking { rig.t.db.journalGroups() }.last()
        assertThat(last.kind).isEqualTo(Kind.REVERT)
        assertThat(last.revertsGroupId).isEqualTo(deleted)
    }

    private fun barButton(label: String) = androidx.compose.ui.test.hasText(label) and hasClickAction() and
        androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(CHANGE_BAR_TAG))

    @Test
    fun `T605 TalkBack - a polite live region, a pane title and a labelled close`() {
        compose.setContent { KalilTheme { ChangeBar(sample, onAct = {}, onDismiss = {}) } }
        val bar = compose.onNodeWithTag(CHANGE_BAR_TAG).fetchSemanticsNode()
        assertThat(bar.config[SemanticsProperties.PaneTitle]).contains("Deleted")
        assertThat(
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes(),
        ).hasSize(1)
        compose.onNodeWithContentDescription("Close message").assertExists()
    }

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `T605 at 200 percent in Hebrew the sentence wraps and is never cut`() {
        compose.setContent { KalilTheme { ChangeBar(sample, onAct = {}, onDismiss = {}, onOpenChanges = {}) } }
        val node = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertThat(layout.hasVisualOverflow).isFalse()
        assertThat(layout.isLineEllipsized(layout.lineCount - 1)).isFalse()
        assertThat(layout.getLineEnd(layout.lineCount - 1)).isEqualTo(layout.layoutInput.text.length) // nothing cut
    }

    /** The bar's sentence without its bidi isolates (names and amounts are wrapped in FSI…PDI). */
    private fun hasText(
        text: String,
    ) = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        .fetchSemanticsNodes().any { n ->
            n.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString()
                .filterNot { it in "\u2066\u2067\u2068\u2069" }.contains(text)
        }

    private val sample = BarUi(
        GroupMeta("g", 0, "2026-12-04", "2026-12-04", Area.FOOD, Kind.DELETE, Source.APP),
        ChangeSummary(
            area = Area.FOOD,
            kind = Kind.DELETE,
            names = listOf("Greek yogurt 3% with honey and granola"),
            kcal = 320,
            slot = MealSlot.SNACK,
        ),
        BarAction.Undo,
        count = 2,
    )
}

private const val NO_TIMEOUT_MS = 60_000L
