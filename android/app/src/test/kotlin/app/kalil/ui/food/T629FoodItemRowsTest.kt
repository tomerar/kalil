package app.kalil.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.journal.ChangeSummary
import app.kalil.core.journal.Kind
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.qa.journalGroups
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
 * 012 T629 (FR-W50…W55, SC-W5, A-9, A-19, A-20, D11-06; ux §13.5, 011 mockup 4): a multi-item meal in Food is one row
 * per item under a light group label; a tap opens that item's editor (with „כל הארוחה (N פריטים)“); ⋮ and selection
 * act on items, through the one food writer (one journal group each); a closed day's rows stay read-only.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T629FoodItemRowsTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    /** A-19: "fix one item of a 4-item Claude meal" on 1.9.1 — the meal row, the item's amount, typing, Save. */
    private object Pin191 {
        const val SC_W5 = 4 // measured on 1.9.1 before item rows (T629 build log)
    }

    private fun until(check: () -> Boolean) = compose.eventually { runCatching(check).getOrDefault(false) }

    private fun claudeLunch(vararg names: String = arrayOf("Hummus", "Pita", "Salad", "Falafel")): String =
        runBlocking {
            rig.food.log(
                LogRequest(
                    FoodSource.CLAUDE,
                    names.map { NewItem(it, 100.0, 150.0, 5.0, 10.0, 3.0, ItemOrigin.AI) },
                    MealSlot.LUNCH,
                    claudeRef = "m-1",
                ),
            ).entryId
        }

    private fun items(id: String) = runBlocking { rig.food.get(id) }?.items.orEmpty()

    private fun itemId(id: String, name: String) = items(id).single { it.name == name }.id

    private fun journalIds() = rig.t.db.journalGroups().map { it.groupId }.toSet()

    private fun summaryOf(groupId: String) = runBlocking { rig.t.db.changeJournalDao().all() }
        .first { it.groupId == groupId }.let { ChangeSummary.decode(it.summaryJson) }

    /** Food with the editor sheet as `FoodDayRoute` hosts it: a meal row → the meal, an item row → the item. */
    private fun showWithEditor() {
        compose.setContent {
            var editing by remember { mutableStateOf<Pair<String, String?>?>(null) }
            rig.Food(onOpenEntry = { editing = it.id to null }, onOpenItem = { e, item -> editing = e.id to item })
            editing?.let { (entry, item) ->
                val vm = remember(entry, item) {
                    app.kalil.ui.edit.EditEntryViewModel(SavedStateHandle(), rig.food, rig.undo, rig.t.dayClock)
                        .also { it.open(entry, item) }
                }
                KalilTheme { app.kalil.ui.edit.EditEntrySheet(vm, onClose = { editing = null }) }
            }
        }
        until { !rig.vm.state.value.loading }
    }

    @Test
    fun `FR-W50 A-20 a 4-item Claude meal - four item rows under one label From Claude and its time`() {
        claudeLunch()
        showWithEditor()
        compose.scrollTo("Falafel")
        compose.onNodeWithText("\u2068From Claude\u2069 · \u206813:00\u2069").assertExists()
        listOf("Hummus", "Pita", "Salad", "Falafel").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Hummus + Pita", substring = true).assertDoesNotExist()
        assertThat(compose.onAllNodesWithTag(ITEM_ROW_TAG).fetchSemanticsNodes()).hasSize(4)
        // Each item row is ≥ 48 dp and has its own ⋮.
        compose.onNodeWithContentDescription("More options: Salad").assertExists()
        compose.onAllNodesWithTag(ITEM_ROW_TAG).fetchSemanticsNodes().forEach {
            assertThat(it.size.height / it.layoutInfo.density.density).isAtLeast(48f)
        }
    }

    @Test
    fun `F69_E2 FR-W54 TalkBack - each item reads its name, calories and where it came from`() {
        claudeLunch()
        showWithEditor()
        compose.scrollTo("Falafel")
        compose.onNode(hasContentDescription("Salad, 150 calories, From Claude")).assertExists()
    }

    @Test
    fun `A-20 a copied meal is labelled Copied - a hand-typed one shows the time only`() {
        val id = claudeLunch()
        runBlocking {
            rig.food.copy(
                listOf(id),
                app.kalil.core.food.CopyPlan.Target(java.time.LocalDate.parse("2026-11-07"), MealSlot.DINNER),
            )
        }
        runBlocking {
            rig.food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf("Egg", "Toast").map { NewItem(it, 50.0, 80.0, 5.0, 5.0, 3.0, ItemOrigin.MANUAL) },
                    MealSlot.BREAKFAST,
                ),
            )
        }
        showWithEditor()
        // A-20 order: a copy of a Claude meal is still „מ-Claude“ (rule 1 before rule 2).
        compose.scrollTo("Toast")
        compose.onNode(hasText("\u206813:00\u2069")).assertExists()
        assertThat(rig.vm.state.value.meals.flatMap { it.entries }.map { it.group }.toSet())
            .containsExactly(app.kalil.ui.today.GroupKind.CLAUDE, app.kalil.ui.today.GroupKind.TIME)
        // A copy of a hand-typed meal: „הועתק“.
        val egg = rig.vm.state.value.meals.flatMap {
            it.entries
        }.single { it.group == app.kalil.ui.today.GroupKind.TIME }
        rig.vm.moveCopy(listOf(egg.id), copy = true, listOf(java.time.LocalDate.parse("2026-11-07")), MealSlot.SNACK)
        until {
            rig.vm.state.value.meals.flatMap { it.entries }.any { it.group == app.kalil.ui.today.GroupKind.COPIED }
        }
        compose.scrollTo("\u2068Copied\u2069 · \u206813:00\u2069")
    }

    @Test
    fun `F69_G1 F69_U1 SC-W5 A-19 fix one item of a 4-item Claude meal - item row, type, Save beats 1_9_1`() {
        val id = claudeLunch()
        showWithEditor()
        compose.scrollTo("Salad")
        val before = journalIds()
        rig.taps = 0
        with(rig) {
            compose.onNodeWithText("Salad").tap()
            compose.waitUntilAtLeastOneExists(hasText("Amount of Salad") and hasSetTextAction(), 10_000)
            compose.waitForIdle()
            // The item's amount opens focused and selected: typing replaces it (one keypad action).
            compose.onNode(hasText("Amount of Salad") and hasSetTextAction()).type("50")
            compose.onNodeWithText("Save").tap()
        }
        until { items(id).firstOrNull { it.name == "Salad" }?.grams == 50.0 }
        assertThat(rig.taps).isAtMost(Pin191.SC_W5 - 1)
        assertThat(rig.taps).isAtMost(3)
        assertThat(items(id)).hasSize(4)
        val groups = rig.t.db.journalGroups().filter { it.groupId !in before }
        assertThat(groups).hasSize(1) // FR-W51: one journal group
        assertThat(groups.single().kind).isEqualTo(Kind.EDIT)
    }

    @Test
    fun `FR-W51 the item editor - only that item, x half x1 x2, and Whole meal (4 items) opens the meal`() {
        val id = claudeLunch()
        showWithEditor()
        compose.scrollTo("Salad")
        with(rig) { compose.onNodeWithText("Salad").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Amount of Salad"), 10_000)
        compose.onNode(hasText("Amount of Hummus")).assertDoesNotExist()
        compose.onNodeWithContentDescription("Twice this item").assertExists()
        with(rig) { compose.onNodeWithContentDescription("Twice this item").tap() }
        until { compose.onAllNodes(hasText("Amount of Salad") and hasText("200")).fetchSemanticsNodes().isNotEmpty() }
        with(rig) { compose.onNodeWithText("Whole meal (4 items)").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Amount of Hummus"), 10_000)
        // The draft came along: Salad still doubled, nothing saved yet.
        compose.onNode(hasText("Amount of Salad") and hasText("200")).assertExists()
        assertThat(items(id).single { it.name == "Salad" }.grams).isEqualTo(100.0)
    }

    @Test
    fun `FR-W52 FR-W53 More, Delete on one item - the meal keeps three, the bar says Deleted - Salad, Undo re-adds`() {
        val id = claudeLunch()
        showWithEditor()
        compose.scrollTo("Salad")
        val before = journalIds()
        with(rig) {
            compose.onNodeWithContentDescription("More options: Salad").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { items(id).size == 3 }
        assertThat(items(id).map { it.name }).containsExactly("Hummus", "Pita", "Falafel")
        val group = rig.t.db.journalGroups().single { it.groupId !in before }
        assertThat(group.kind).isEqualTo(Kind.DELETE)
        assertThat(summaryOf(group.groupId)?.names).containsExactly("Salad")
        compose.waitUntilAtLeastOneExists(
            hasText("Deleted: ", substring = true) and hasText("Salad", substring = true),
            10_000,
        )
        compose.onNodeWithText("Undo").performClickOnScreen()
        until { items(id).size == 4 }
    }

    @Test
    fun `FR-W52 the item editor's Delete removes the item - its meal's last item deletes the meal`() {
        val id = claudeLunch("Hummus", "Pita")
        showWithEditor()
        compose.scrollTo("Pita")
        with(rig) { compose.onNodeWithText("Pita").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Amount of Pita"), 10_000)
        with(rig) { compose.onNodeWithText("Delete").tap() }
        until { items(id).map { it.name } == listOf("Hummus") }
        // One item left: a plain meal row again (no label); its ⋮ Delete deletes the meal. BUG-157: the database has
        // the one item before Food's flow re-emits — the label goes once the screen shows it (asserted, not assumed).
        compose.waitUntilDoesNotExist(hasText("\u2068From Claude\u2069 · \u206813:00\u2069"), 10_000)
        with(rig) {
            compose.onNodeWithContentDescription("More options: Hummus").tap()
            compose.onNodeWithText("Delete").tap()
        }
        until { rig.live().isEmpty() }
    }

    @Test
    fun `FR-W52 move one item to dinner - it splits into a dinner meal, one MOVE group, its revert re-joins`() {
        val id = claudeLunch()
        showWithEditor()
        compose.scrollTo("Salad")
        val salad = itemId(id, "Salad")
        val before = journalIds()
        with(rig) {
            compose.onNodeWithContentDescription("More options: Salad").tap()
            compose.onNodeWithText("Move").tap()
            compose.onNode(hasText("Dinner") and hasAnyAncestor(isDialog())).tap()
        }
        until { items(id).size == 3 }
        val split = rig.live().single { it.entry.id != id }
        assertThat(split.entry.mealSlot).isEqualTo(MealSlot.DINNER)
        assertThat(split.items.single().id).isEqualTo(salad)
        val group = rig.t.db.journalGroups().single { it.groupId !in before }
        assertThat(group.kind).isEqualTo(Kind.MOVE)
        runBlocking { rig.food.revertGroup(group.groupId) }
        until { items(id).size == 4 && rig.live().size == 1 }
    }

    @Test
    fun `FR-W52 FR-W53 two items selected and moved - one new meal, one group, Moved 2 items to Dinner`() {
        val id = claudeLunch()
        showWithEditor()
        compose.scrollTo("Salad")
        val before = journalIds()
        with(rig) {
            compose.onNodeWithText("Pita").hold()
            compose.onNodeWithText("Salad").tap()
        }
        compose.onNodeWithText("2 selected").assertExists()
        with(rig) {
            compose.onNode(hasText("Move") and !hasAnyAncestor(isDialog())).tap()
            compose.onNode(hasText("Dinner") and hasAnyAncestor(isDialog())).tap()
        }
        until { items(id).size == 2 }
        val split = rig.live().single { it.entry.id != id }
        assertThat(split.items.map { it.name }).containsExactly("Pita", "Salad")
        val groups = rig.t.db.journalGroups().filter { it.groupId !in before }
        assertThat(groups).hasSize(1)
        assertThat(summaryOf(groups.single().groupId)?.count).isEqualTo(2)
        compose.waitUntilAtLeastOneExists(
            hasText("Moved 2 items to", substring = true) and hasText("Dinner", substring = true),
            10_000,
        )
    }

    @Test
    fun `FR-W52 a selected item copied to tomorrow - only that item, the meal untouched`() {
        val id = claudeLunch()
        showWithEditor()
        rig.vm.select(itemId(id, "Pita"))
        until { rig.vm.selection.value.size == 1 }
        rig.vm.moveCopy(
            rig.vm.selection.value.toList(),
            copy = true,
            listOf(java.time.LocalDate.parse("2026-11-08")),
            null,
        )
        until { rig.live("2026-11-08").singleOrNull()?.items?.map { it.name } == listOf("Pita") }
        assertThat(items(id)).hasSize(4)
    }

    @Test
    fun `FR-W52 the meal checkbox selects each item row - the whole meal deleted as one`() {
        val id = claudeLunch("Hummus", "Pita")
        showWithEditor()
        compose.scrollTo("Pita")
        with(rig) {
            compose.onNodeWithText("Pita").hold()
            compose.onNodeWithContentDescription("Select Lunch").tap()
        }
        until { rig.vm.selection.value.size == 2 }
        with(rig) { compose.onNode(hasText("Delete") and !hasAnyAncestor(isDialog())).tap() }
        until { runBlocking { rig.food.get(id) }?.entry?.deletedAt != null }
    }

    @Test
    fun `F69_E1 D-94 FR-W54 a closed day's item rows open read-only - Reopen to edit, never the editor`() {
        claudeLunch()
        runBlocking {
            DayStatusRepository(rig.t.db.dayStatusDao(), rig.t.dayClock, changes = rig.food.changes)
                .setState("2026-11-07", DayStateKind.COMPLETE)
        }
        showWithEditor()
        compose.scrollTo("Salad")
        with(rig) { compose.onNodeWithText("Salad").tap() }
        compose.waitUntilAtLeastOneExists(hasText("Reopen to edit"), 10_000)
        compose.onNode(hasText("Amount of Salad")).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "iw-w360dp-h800dp-xxhdpi", fontScale = 2f)
    fun `F69_E2 FR-W54 Hebrew RTL at 200 percent - label and rows read in Hebrew, each row at least 48 dp`() {
        claudeLunch()
        showWithEditor()
        compose.scrollTo("\u2068מ-Claude\u2069 · \u206813:00\u2069")
        compose.onNodeWithText("\u2068מ-Claude\u2069 · \u206813:00\u2069").assertExists()
        compose.scrollTo("Falafel")
        // The number is bidi-isolated by formatNumber (P7).
        compose.onNode(
            hasContentDescription("Falafel, ", substring = true) and
                hasContentDescription("150", substring = true) and
                hasContentDescription(" קלוריות, מ-Claude", substring = true),
        ).assertExists()
            .assertHeightIsAtLeast(48.dp)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performClickOnScreen() = with(rig) { tap() }
}
