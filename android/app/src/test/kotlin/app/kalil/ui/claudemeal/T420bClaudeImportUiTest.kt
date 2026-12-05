package app.kalil.ui.claudemeal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.claude.ClaudeMealInbox
import app.kalil.core.journal.Kind
import app.kalil.core.journal.Source
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import app.kalil.data.SkillFixtures
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.qa.journalGroups
import app.kalil.ui.components.EntryBadge
import app.kalil.ui.edit.EditEntrySheet
import app.kalil.ui.edit.EditEntryViewModel
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T420b on screen (US-L10, F05, P10): a shared Claude meal is one tap to confirm, a correction one tap to update; the
 * diff, the choice and "לקשר?" in Hebrew RTL at 200 % and for TalkBack (radio rows); the imported row on Today (badge,
 * Claude's count) opens the same edit sheet, typed one character at a time; "כמו אתמול" repeats it with its drink.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T420bClaudeImportUiTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    @After fun close() = rig.close()

    private fun until(check: () -> Unit) = compose.eventually { runCatching(check).isSuccess }

    /** One performed action (P10). */
    private fun SemanticsNodeInteraction.tap() = also {
        rig.taps++
        performClick()
    }

    private fun vm(text: String) = ClaudeMealViewModel(
        SavedStateHandle(),
        ClaudeMealInbox().apply { put(text) },
        rig.food,
        rig.settings,
        rig.t.dayClock,
        rig.undo,
        app.kalil.claude.testSnapLoop(),
    )

    /** The review for [text] (or a screen that swaps to the next one): rendered from the real view model. */
    private fun review(first: String): (String) -> Unit {
        var current by mutableStateOf(vm(first))
        compose.setContent {
            KalilTheme {
                val s = current.state.collectAsStateWithLifecycle().value
                ClaudeMealScreen(
                    s,
                    ClaudeMealActions(
                        onConfirm = { current.confirm("Oil") },
                        onChoose = current::choose,
                        onLinkDrinks = current::linkDrinks,
                    ),
                )
            }
        }
        return { next -> compose.runOnIdle { current = vm(next) } }
    }

    /** Text as read on screen, without the bidi marks that isolate numbers inside Hebrew (formatNumber, §11). */
    private fun shows(text: String) = SemanticsMatcher("shows \"$text\"") { node ->
        val c = node.config
        val texts = c.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { it.text }
        val typed = listOfNotNull(c.getOrElseNullable(SemanticsProperties.EditableText) { null }?.text)
        (texts + typed).any { it.replace(bidi, "") == text }
    }

    private val bidi = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")

    /** The review is one scrolling column: bring [text] into view once it is there. */
    private fun scrollTo(text: String) = compose.eventually {
        runCatching { compose.onNode(shows(text)).performScrollTo() }.isSuccess
    }

    private fun entries() = runBlocking { rig.t.db.foodEntryDao().all().filter { it.deletedAt == null } }

    private val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun `F05_G5 T420b P10 F05 import is 1 tap and a correction updates in 1 tap - no duplicate`() {
        val next = review(SkillFixtures.answer(SkillFixtures.apples))
        until { compose.onNodeWithText("Confirm · 380 kcal").assertExists() }
        compose.onNodeWithText("Confirm · 380 kcal").tap()
        until { assertThat(entries()).hasSize(1) }

        next(SkillFixtures.answer(SkillFixtures.applesFixed))
        until { compose.onNodeWithText("Update · 190 kcal").assertExists() }
        compose.onNodeWithText("Was 380 → now 190 kcal").assertExists()
        compose.onNode(shows("Update the meal") and radio).assertIsSelected() // TalkBack: "selected"
        compose.onNode(shows("Add as a new meal") and radio).assertIsNotSelected()
        compose.onNodeWithText("Update · 190 kcal").tap()
        until { assertThat(runBlocking { rig.food.observeDay("2026-11-07").first() }.single().kcal).isEqualTo(190.0) }
        assertThat(entries()).hasSize(1)
        assertThat(rig.taps).isEqualTo(2) // 1 to import + 1 to update (Share → Kalil happens in Claude)
    }

    @Test
    fun `F05_U3 T420b G10 TalkBack - the other choice is one tap, and Confirm says what it does`() {
        runBlocking {
            val m = SkillFixtures.meal(SkillFixtures.apples)
            rig.food.log(
                LogRequest(FoodSource.CLAUDE, SkillFixtures.items(m), fingerprint = m.fingerprint, claudeRef = m.ref),
            )
        }
        review(SkillFixtures.answer(SkillFixtures.applesFixed))
        until { compose.onNodeWithText("Update · 190 kcal").assertExists() }
        scrollTo("Add as a new meal")
        compose.onNode(shows("Add as a new meal") and radio).performClick()
        compose.onNode(shows("Add as a new meal") and radio).assertIsSelected()
        until { compose.onNodeWithText("Confirm · 190 kcal").assertExists() }
        compose.onNodeWithText("Confirm · 190 kcal").performClick()
        until { assertThat(entries()).hasSize(2) }
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F05_U3 T420b F05_U2 Hebrew RTL at 200 percent - the diff, the choice and the drink link read in Hebrew`() {
        runBlocking {
            val m = SkillFixtures.meal(SkillFixtures.apples)
            rig.food.log(
                LogRequest(FoodSource.CLAUDE, SkillFixtures.items(m), fingerprint = m.fingerprint, claudeRef = m.ref),
            )
        }
        val next = review(SkillFixtures.answer(SkillFixtures.applesFixed))
        until { compose.onNode(shows("עדכן · 190 קק״ל")).assertExists() }
        // BUG-031: in Hebrew the arrow points from "was" (right) to "now" (left).
        scrollTo("היה 380 ← עכשיו 190 קק״ל")
        scrollTo("עדכן את הארוחה")
        compose.onNode(shows("עדכן את הארוחה") and radio).assertIsSelected()
        scrollTo("הוסף כארוחה חדשה")

        // A latte with a coffee he logged by hand a moment ago — FT-08: "זה אותו קפה עם חלב?", no jargon.
        runBlocking { rig.food.logDrink(app.kalil.data.repo.DrinkRequest("coffee_milk", 250, "קפה עם חלב")) }
        next(SkillFixtures.answer(SkillFixtures.latte, "latte-q8w2e1"))
        scrollTo("כבר רשמת קפה עם חלב. זה אותו קפה עם חלב?")
        scrollTo("כן, אותו קפה עם חלב")
        compose.onNode(shows("כן, אותו קפה עם חלב") and radio).assertIsSelected()
        scrollTo("לא, קפה עם חלב נוסף")
        compose.onNode(shows("לא, קפה עם חלב נוסף") and radio).assertIsNotSelected()
    }

    @Test
    fun `T420b C-13 DR-B01 Today shows the Claude badge and Claude's count, and the edit sheet edits it`() {
        val id = runBlocking {
            val m = SkillFixtures.meal(SkillFixtures.apples)
            val out = rig.food.log(
                LogRequest(
                    FoodSource.CLAUDE,
                    SkillFixtures.items(m),
                    MealSlot.LUNCH,
                    aiStatus = AiStatus.CONFIRMED,
                    fingerprint = m.fingerprint,
                    claudeRef = m.ref,
                ),
            )
            (out as LogOutcome.Logged).entryId
        }
        compose.setContent {
            KalilTheme {
                var open by remember { mutableStateOf<String?>(null) }
                rig.Food(onOpenEntry = { open = it.id })
                open?.let { entry ->
                    val vm = remember(entry) {
                        EditEntryViewModel(
                            SavedStateHandle(mapOf("entryId" to entry)),
                            rig.food,
                            rig.undo,
                            rig.t.dayClock,
                        )
                    }
                    EditEntrySheet(vm, onClose = { open = null })
                }
            }
        }
        compose.scrollTo("4 pieces · 720 g") // "4 תפוחים · 720 ג׳" in Hebrew: Claude's count with the grams
        until {
            val row = rig.vm.state.value.meals.flatMap { it.entries }.single()
            assertThat(row.badge).isEqualTo(EntryBadge.CLAUDE) // C-13: the "Claude" badge on the row
        }
        compose.onNodeWithText("תפוח Pink Lady").tap()
        val amount = compose.onNode(hasSetTextAction() and shows("Amount of תפוח Pink Lady"))
        until { amount.assertExists() }
        rig.taps++
        amount.performTextClearance()
        "3".forEach { amount.performTextInput(it.toString()) } // one character at a time
        amount.performImeAction()
        until { assertThat(runBlocking { rig.food.get(id) }!!.items.single().qty).isEqualTo(3.0) }
        val item = runBlocking { rig.food.get(id) }!!.items.single()
        assertThat(item.unit).isEqualTo("piece")
        assertThat(item.kcal).isEqualTo(285.0)
        assertThat(item.grams).isEqualTo(540.0)
        assertThat(rig.taps).isAtMost(3) // P10: change an item's amount ≤ 3
    }

    /**
     * J5: a shared two-item Claude meal (the skill's shakshuka) → one Claude row in Food („מ-Claude“) → an item's
     * amount edited in its sheet → „כל הארוחה“ ×2 scales both. One entry throughout; its Claude identity (source, ref,
     * fingerprint) kept; journal: the import (APP, D11-14), then one EDIT per save.
     */
    @Test
    fun `J5 a shared two-item Claude meal - one Claude row, an item edit, then Whole meal x2 scales both`() {
        val review = vm(SkillFixtures.answer(SkillFixtures.shakshuka, "shak-k7q2xz"))
        var inFood by mutableStateOf(false)
        var open by mutableStateOf<String?>(null)
        compose.setContent {
            if (!inFood) {
                KalilTheme {
                    val s = review.state.collectAsStateWithLifecycle().value
                    ClaudeMealScreen(
                        s,
                        ClaudeMealActions(onConfirm = {
                            review.confirm("Oil")
                            inFood = true // the review closes; he opens Food
                        }, onChoose = review::choose, onLinkDrinks = review::linkDrinks),
                    )
                }
            } else {
                rig.Food(onOpenEntry = { open = it.id })
                open?.let { entry ->
                    val vm = remember(entry) {
                        EditEntryViewModel(
                            SavedStateHandle(mapOf("entryId" to entry)),
                            rig.food,
                            rig.undo,
                            rig.t.dayClock,
                        )
                    }
                    KalilTheme { EditEntrySheet(vm, onClose = { open = null }) }
                }
            }
        }
        val confirm = androidx.compose.ui.test.hasText("Confirm · ", substring = true)
        compose.waitUntilAtLeastOneExists(confirm, 10_000)
        compose.onNode(confirm).tap()
        until { assertThat(entries()).hasSize(1) }
        val id = entries().single().id
        val imported = runBlocking { rig.food.get(id) }!!
        assertThat(imported.entry.source).isEqualTo(FoodSource.CLAUDE)
        assertThat(imported.entry.claudeRef).isEqualTo("shak-k7q2xz")
        assertThat(imported.items.map { it.name }).containsExactly("שקשוקה", "לחם")
        val baseKcal = imported.items.associate { it.name to it.kcal }
        // One row in Food, badged „מ-Claude“
        until { assertThat(rig.screenLoaded()).isTrue() }
        until {
            val row = rig.vm.state.value.meals.flatMap { it.entries }.single()
            assertThat(row.id).isEqualTo(id)
            assertThat(row.badge).isEqualTo(EntryBadge.CLAUDE)
        }
        // An item's amount: the shakshuka (a serving Claude weighed, 300 g) → 600 g, typed one character at a time;
        // Done saves. A weighed item is edited in grams (EditEntryViewModel.toEditItem).
        compose.scrollTo("שקשוקה", substring = true)
        compose.onNode(
            androidx.compose.ui.test.hasText("שקשוקה", substring = true) and
                androidx.compose.ui.test.hasClickAction(),
        ).tap()
        val amount = compose.onNode(hasSetTextAction() and shows("Amount of שקשוקה"))
        until { amount.assertExists() }
        until { assertThat(amount.fetchSemanticsNode().config[SemanticsProperties.EditableText].text).isEqualTo("300") }
        amount.performTextClearance()
        "600".forEach { amount.performTextInput(it.toString()) }
        amount.performImeAction()
        until {
            assertThat(runBlocking { rig.food.get(id) }!!.items.first { it.name == "שקשוקה" }.grams).isEqualTo(600.0)
        }
        until { assertThat(open).isNull() }
        // „כל הארוחה“ ×2: both items double, one save
        compose.onNode(
            androidx.compose.ui.test.hasText("שקשוקה", substring = true) and
                androidx.compose.ui.test.hasClickAction(),
        ).tap()
        val double = androidx.compose.ui.test.hasContentDescription("Double everything in this meal")
        compose.waitUntilAtLeastOneExists(double, 10_000)
        compose.onNodeWithText("Whole meal:").assertExists()
        compose.onNode(double).tap()
        compose.onNodeWithText("Save").tap()
        until { assertThat(runBlocking { rig.food.get(id) }!!.items.first { it.name == "לחם" }.qty).isEqualTo(4.0) }
        val after = runBlocking { rig.food.get(id) }!!
        val shak = after.items.single { it.name == "שקשוקה" }
        val bread = after.items.single { it.name == "לחם" }
        assertThat(shak.grams).isEqualTo(1200.0)
        assertThat(shak.kcal).isEqualTo(baseKcal.getValue("שקשוקה") * 4)
        assertThat(bread.kcal).isEqualTo(baseKcal.getValue("לחם") * 2)
        // Still one Claude meal
        assertThat(entries()).hasSize(1)
        assertThat(after.entry.source).isEqualTo(FoodSource.CLAUDE)
        assertThat(after.entry.claudeRef).isEqualTo(imported.entry.claudeRef)
        assertThat(after.entry.claudeFingerprint).isEqualTo(imported.entry.claudeFingerprint)
        val g = rig.t.db.journalGroups()
        assertThat(g.map { it.kind }).containsExactly(Kind.ADD, Kind.EDIT, Kind.EDIT).inOrder()
        assertThat(g.map { it.source }.toSet()).containsExactly(Source.APP)
        assertThat(g.all { id in it.rowIds }).isTrue()
    }

    @Test
    fun `T420b US-L10 same as yesterday repeats yesterday's Claude meal with its drink`() {
        runBlocking {
            val m = SkillFixtures.meal(SkillFixtures.latte, "latte-q8w2e1")
            rig.food.log(
                LogRequest(
                    FoodSource.CLAUDE,
                    SkillFixtures.items(m),
                    MealSlot.BREAKFAST,
                    day = "2026-11-06",
                    fingerprint = m.fingerprint,
                    claudeRef = m.ref,
                ),
            )
        }
        compose.setContent { rig.Food() }
        compose.scrollTo("Same as yesterday")
        compose.onNodeWithText("Same as yesterday").tap()
        until { assertThat(rig.live().single().entry.copiedFromId).isNotNull() }
        val copy = rig.live().single()
        assertThat(copy.entry.claudeRef).isNull() // G9: a copy never matches a re-share
        assertThat(copy.items.single().qty).isEqualTo(1.0)
        val drinks = runBlocking { rig.t.db.waterEntryDao().observeTotal("2026-11-07").first() }
        assertThat(drinks).isEqualTo(450) // the latte counts toward today's fluids too
        assertThat(rig.taps).isAtMost(2) // P10: repeat yesterday's meal ≤ 2
    }
}
