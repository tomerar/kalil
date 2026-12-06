package app.kalil.ui.changes

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.journal.JournalTables
import app.kalil.core.journal.Kind
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.Source
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.ChangeSource
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.repo.DrinkRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.WriteClock
import app.kalil.qa.journalGroups
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 011 T606 accept: a "changed since" row in the sheet says so, writes nothing, and „פתח“ opens the row. */
@RunWith(AndroidJUnit4::class)
class ChangesSheetUiTest {
    @get:Rule val compose = createComposeRule()

    private val t = TestDb()
    private val stamps = WriteClock.forDatabase(t.dayClock, t.db)
    private val changes = ChangeWriter(t.db, t.dayClock, stamps)
    private val journal = ChangeJournalRepository(t.db, changes)
    private val food = FoodRepository(t.db, t.dayClock, stamps, changes = changes)

    /** QA-23: every view model this test builds, stopped before the database closes (TestDbCloseTest). */
    private val made = mutableListOf<androidx.lifecycle.ViewModel>()

    @After fun close() {
        app.kalil.ui.today.stopViewModels(made)
        t.close()
    }

    @Test
    fun `F62_B1 T606 a changed-since row offers Open, which opens that row`() {
        val id = runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Bagel", 100.0, 250.0, 9.0, 48.0, 2.0, ItemOrigin.MANUAL)),
                    MealSlot.BREAKFAST,
                ),
            ).entryId
        }
        // Edited since, from the widget: the add can no longer be removed as it was.
        runBlocking { withContext(ChangeSource(Source.WIDGET)) { food.softDeleteMany(listOf(id)) } }
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        var opened: RowKey? = null
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}, onOpenRow = { k -> opened = k }) }
            }
        }
        compose.eventually { runCatching { compose.onNodeWithText("Remove").assertExists() }.isSuccess }
        val before = runBlocking { t.db.changeJournalDao().count() }
        // The add is the older row: its „הסר“ is refused, since the meal was deleted after it.
        val add = vm.state.value!!.rows.single { it.row.group.kind == app.kalil.core.journal.Kind.ADD }
        vm.revert(add.row.group.groupId)
        compose.eventually { runCatching { compose.onNodeWithText("Open").assertExists() }.isSuccess }
        assertThat(runBlocking { t.db.changeJournalDao().count() }).isEqualTo(before)
        compose.onNodeWithText("Open").performClick()
        assertThat(opened).isEqualTo(RowKey(JournalTables.FOOD_ENTRY, id))
    }

    /** What TalkBack says for a button: its content description, without the bidi marks (§11). */
    private fun spokenButton(vararg words: String) = SemanticsMatcher("button saying ${words.toList()}") { n ->
        n.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick) &&
            n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { d ->
                val plain = d.filterNot { c -> c in "\u2066\u2067\u2068\u2069\u200E\u200F" }
                words.all { plain.contains(it) }
            }
    }

    @Test
    fun `BUG-082 P5-11 each row's Remove names its subject for TalkBack, not a bare Remove`() {
        log("Toast", 160.0, MealSlot.BREAKFAST)
        log("Rice", 180.0)
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
            }
        }
        compose.eventually { compose.onAllNodes(hasText("Remove")).fetchSemanticsNodes().size == 2 }
        compose.onNode(spokenButton("Remove", "Toast")).assertExists()
        compose.onNode(spokenButton("Remove", "Rice")).assertExists()
    }

    /** On screen, without the bidi isolates around names and amounts (§11). */
    private fun shows(text: String) = SemanticsMatcher("shows \"$text\"") { n ->
        n.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .any { it.text.filterNot { c -> c in "\u2066\u2067\u2068\u2069\u200E\u200F" }.contains(text) }
    }

    private fun log(name: String, kcal: Double, slot: MealSlot = MealSlot.LUNCH) = runBlocking {
        food.log(
            LogRequest(FoodSource.MANUAL, listOf(NewItem(name, 100.0, kcal, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)), slot),
        ).entryId
    }

    /**
     * D10 (owner decision, D11-02): a change made today to yesterday's food is listed under Today with „מאתמול“ /
     * "from yesterday", and under Yesterday too (C1).
     */
    private fun d10(fromYesterday: String, yesterdayChip: String) {
        val soup = runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Old soup", 100.0, 300.0, 5.0, 5.0, 5.0, ItemOrigin.MANUAL)),
                    MealSlot.DINNER,
                    day = "2026-11-06",
                ),
            ).entryId
        }
        log("Toast", 160.0, MealSlot.BREAKFAST) // today's own change: no day named
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
            }
        }

        fun rows(text: String) = compose.onAllNodes(shows(text)).fetchSemanticsNodes()
        compose.eventually { rows("Old soup").isNotEmpty() && rows("Toast").isNotEmpty() }
        assertThat(rows(fromYesterday)).hasSize(1) // the soup's row only
        assertThat(rows("Old soup").single().config[SemanticsProperties.Text].joinToString()).contains(
            fromYesterday,
        )
        compose.onNodeWithText(yesterdayChip).performClick()
        compose.eventually { rows("Old soup").isNotEmpty() && rows("Toast").isEmpty() }
        assertThat(runBlocking { food.get(soup) }!!.entry.logicalDay).isEqualTo("2026-11-06")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `D10 a change to yesterday reads from yesterday under Today, and is listed under Yesterday too`() =
        d10("from yesterday", "Yesterday")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `D10 Hebrew - a change to yesterday reads מאתמול under Today, and is listed under Yesterday too`() =
        d10("מאתמול", "אתמול")

    private class Words(
        val edited: String,
        val restoreValue: String,
        val yesterday: String,
        val today: String,
        val moreDays: String,
        /** „Deleted only“ and „All“. */
        val filters: Pair<String, String>,
        val restore: String,
        val remove: String,
        val yesterdayDay: String,
    )

    /**
     * J9: yesterday a soup (made yesterday); today Toast and Rice, Rice changed 180 → 260 kcal, Toast deleted. The
     * list shows today with each row's verb and the (was X) line; the day chips, More days and Deleted only filter it;
     * Restore and Back-to write one REVERT each.
     */
    private fun j9(w: Words) {
        t.advance(-24 * 60 * 60_000L) // Fri 2026-11-06 13:00
        val soup = log("Old soup", 300.0)
        t.advance(24 * 60 * 60_000L)
        val toast = log("Toast", 160.0, MealSlot.BREAKFAST)
        val rice = log("Rice", 180.0)
        runBlocking {
            val e = food.get(rice)!!
            food.saveIfUnchanged(
                rice,
                e.entry.updatedAt,
                app.kalil.data.repo.EntryEdit(MealSlot.LUNCH, listOf(e.items.single().copy(kcal = 260.0))),
            )
            food.softDeleteMany(listOf(toast))
        }
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
            .also { it.tapWindowMs = 0 } // scripted taps (R11 aside)
        compose.setContent {
            KalilTheme {
                val ui by vm.state.collectAsState()
                ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
            }
        }

        fun visible(text: String) = compose.onAllNodes(shows(text)).fetchSemanticsNodes().isNotEmpty()
        compose.eventually { visible(w.edited) }
        compose.onNode(shows(w.restoreValue)).assertExists()
        compose.onNodeWithText(w.restore).assertExists()
        assertThat(compose.onAllNodes(hasText(w.remove)).fetchSemanticsNodes()).hasSize(2) // Toast's and Rice's adds
        assertThat(visible("Old soup")).isFalse()
        // Yesterday: only what was made yesterday
        compose.onNodeWithText(w.yesterday).performClick()
        compose.eventually { visible("Old soup") && !visible(w.edited) }
        assertThat(compose.onAllNodes(hasText(w.remove)).fetchSemanticsNodes()).hasSize(1)
        // More days: each day with its count; a day opens its list
        compose.onNodeWithText(w.moreDays).performClick()
        compose.eventually { visible(w.yesterdayDay) }
        compose.onNode(shows(w.yesterdayDay)).performClick()
        compose.eventually { visible("Old soup") && !visible(w.yesterdayDay) }
        compose.onNodeWithText(w.today).performClick()
        compose.eventually { visible(w.edited) }
        // Deleted only: the Toast row alone; its Restore
        compose.onNodeWithText(w.filters.first).performClick()
        compose.eventually { !visible(w.edited) && visible("Toast") }
        assertThat(compose.onAllNodes(hasText(w.remove)).fetchSemanticsNodes()).isEmpty()
        val before = runBlocking { t.db.changeJournalDao().all() }.map { it.groupId }.toSet()
        compose.onNodeWithText(w.restore).performClick()
        compose.eventually { runBlocking { food.get(toast) }!!.entry.deletedAt == null }
        // All again: the edit's Back to 180 kcal
        compose.onNodeWithText(w.filters.second).performClick()
        compose.eventually { visible(w.edited) }
        compose.onNode(shows(w.restoreValue)).performClick()
        compose.eventually { runBlocking { food.get(rice) }!!.items.single().kcal == 180.0 }
        val reverts = runBlocking { t.db.changeJournalDao().all() }.filter { it.groupId !in before }
            .groupBy { it.groupId }.values.map { it.first() }
        assertThat(reverts.map { it.kind }).containsExactly(Kind.REVERT, Kind.REVERT)
        assertThat(runBlocking { food.get(soup) }!!.entry.deletedAt).isNull()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `J9 the sheet - day chips, More days, Deleted only, Remove Restore Back-to and the (was) line`() = j9(
        Words(
            edited = "Changed: Rice · 260 kcal (was 180)",
            restoreValue = "Back to 180 kcal",
            yesterday = "Yesterday",
            today = "Today",
            moreDays = "More days",
            filters = "Deleted only" to "All",
            restore = "Restore",
            remove = "Remove",
            yesterdayDay = "6.11.2026 · Changes (1)",
        ),
    )

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `J9 Hebrew - the sheet's chips, filters and verbs, and the (היה) line`() = j9(
        Words(
            edited = "עודכן: Rice · 260 קק״ל (היה 180)",
            restoreValue = "החזר ל-180 קק״ל",
            yesterday = "אתמול",
            today = "היום",
            moreDays = "עוד ימים",
            filters = "רק מחיקות" to "הכל",
            restore = "החזר",
            remove = "הסר",
            yesterdayDay = "6.11.2026 · שינויים (1)",
        ),
    )

    private fun sheet(vm: ChangesViewModel) = compose.setContent {
        KalilTheme {
            val ui by vm.state.collectAsState()
            ui?.let { ChangesContent(it, vm, onOpenRecentlyDeleted = {}) }
        }
    }

    private fun visible(text: String) = compose.onAllNodes(shows(text)).fetchSemanticsNodes().isNotEmpty()

    /**
     * F04 R1 (added 1.9.1 finish): a food deleted three days ago — the bar has long moved on — comes back from
     * „שינויים“ › More days › that day › Restore: the same entry in its day and meal, that day's total back, today's
     * unchanged, one REVERT.
     */
    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F04_R1 a food deleted three days ago is restored from Changes - More days - that day - Restore`() {
        t.advance(-3 * DAY_MS) // Wed 2026-11-04 13:00
        val pasta = log("Pasta", 520.0, MealSlot.DINNER)
        runBlocking { food.softDeleteMany(listOf(pasta)) }
        t.advance(3 * DAY_MS)
        log("Toast", 160.0, MealSlot.BREAKFAST) // today's own change

        fun live(day: String) = runBlocking { t.db.foodEntryDao().all() }
            .filter { it.logicalDay == day && it.deletedAt == null }.size
        assertThat(live("2026-11-04")).isEqualTo(0)
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
            .also { it.tapWindowMs = 0 }
        sheet(vm)
        compose.eventually { visible("Toast") }
        compose.onNodeWithText("More days").performClick()
        compose.eventually { visible("4.11.2026") }
        compose.onNode(shows("4.11.2026")).performClick()
        compose.eventually { visible("Pasta") && !visible("Toast") }
        val before = runBlocking { t.db.journalGroups() }.map { it.groupId }.toSet()
        compose.onNodeWithText("Restore").performClick()
        compose.eventually { runBlocking { food.get(pasta) }!!.entry.deletedAt == null }
        val back = runBlocking { food.get(pasta) }!!
        assertThat(back.entry.logicalDay).isEqualTo("2026-11-04")
        assertThat(back.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(back.items.map { it.name to it.kcal }).containsExactly("Pasta" to 520.0)
        assertThat(live("2026-11-04")).isEqualTo(1)
        assertThat(live("2026-11-07")).isEqualTo(1) // today: Toast only, unchanged
        val added = runBlocking { t.db.journalGroups() }.filter { it.groupId !in before }
        assertThat(added.map { it.kind }).containsExactly(Kind.REVERT)
    }

    /**
     * F62 U1 (added 1.9.1 finish): the first look at „שינויים“ — the day chips, the 30-day line, every row's button in
     * words with the change named for TalkBack; this morning's breakfast among five changes goes in one tap.
     */
    private fun f62u1(w: Triple<List<String>, String, String>) {
        log("Toast", 160.0, MealSlot.BREAKFAST)
        val others = listOf("Rice", "Apple", "Soup", "Yogurt").map { log(it, 120.0) }
        val vm = ChangesViewModel(journal, t.dayClock).also { made += it }
            .also { it.tapWindowMs = 0 }
        sheet(vm)
        val (chips, kept, remove) = w
        compose.eventually { compose.onAllNodes(hasText(remove)).fetchSemanticsNodes().size == 5 }
        chips.forEach { compose.onNodeWithText(it).assertExists() }
        listOf("Toast", "Rice", "Apple", "Soup", "Yogurt").forEach {
            compose.onNode(spokenButton(remove, it)).assertExists()
        }
        val list = androidx.compose.ui.test.hasScrollToNodeAction() and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        compose.onNode(list).performScrollToNode(hasText(kept))
        compose.onNodeWithText(kept).assertExists()
        compose.onNode(spokenButton(remove, "Toast")).performScrollTo().performClick()
        compose.eventually {
            runBlocking { t.db.foodEntryDao().all() }.single { it.mealSlot == MealSlot.BREAKFAST }.deletedAt != null
        }
        others.forEach { assertThat(runBlocking { food.get(it) }!!.entry.deletedAt).isNull() }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F62_U1 first look at Changes - chips, the 30-day line, named buttons, breakfast removed in one tap`() = f62u1(
        Triple(listOf("Today", "Yesterday", "More days"), "Changes are kept for 30 days", "Remove"),
    )

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F62_U1 Hebrew - first look at the changes sheet, named buttons, breakfast removed in one tap`() = f62u1(
        Triple(listOf("היום", "אתמול", "עוד ימים"), "שינויים נשמרים 30 יום", "הסר"),
    )

    /** F64 U1 (added 1.9.1 finish): the first change made outside the app says where it came from. */
    private fun f64u1(fromNotification: String) {
        runBlocking {
            withContext(ChangeSource(Source.NOTIFICATION)) { food.logDrink(DrinkRequest("water", 250, "Water")) }
        }
        sheet(ChangesViewModel(journal, t.dayClock).also { made += it })
        compose.eventually { visible(fromNotification) }
        assertThat(compose.onAllNodes(shows(fromNotification)).fetchSemanticsNodes()).hasSize(1)
        assertThat(runBlocking { t.db.journalGroups() }.map { it.source }).containsExactly(Source.NOTIFICATION)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F64_U1 a cup from a notification reads From a notification in Changes`() =
        f64u1("From a notification")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F64_U1 Hebrew - a cup from a notification reads מהתראה in the changes sheet`() = f64u1("מהתראה")

    private companion object {
        const val DAY_MS = 24 * 60 * 60_000L
    }
}
