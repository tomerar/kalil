package app.kalil.ui.today

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
import app.kalil.ui.add.AddFoodSamples
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.eventually
import app.kalil.ui.navigation.SettingsSection
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 011 T611 (FR-H01…H06, ux §2, A-14, A-15): home summarizes, areas edit. Home holds no entry row and no delete; the
 * next step offers the usual by name; the cards' pills are separate buttons; the 1.8 banners wait in the status sheet
 * with their own copy and action; backup-broken stays inline.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T611HomeTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private val rig by lazy { TodayRig(tmp.newFolder()) }

    private var rigUsed = false

    @After fun close() {
        if (rigUsed) rig.close()
    }

    private val captured = mutableListOf<Pair<CaptureMethod, MealSlot?>>()

    private fun home(
        state: TodayUiState = TodaySamples.lunchtime,
        usual: UsualChipsActions = UsualChipsActions(),
        claude: Boolean = true,
        status: StatusSpy = StatusSpy(),
        onOpenFood: () -> Unit = {},
        onCraving: () -> Unit = {},
        onAddToDay: (String, MealSlot?) -> Unit = { _, _ -> },
        onAddWater: (Int) -> Unit = {},
    ) = compose.setContent {
        KalilTheme {
            TodayScreen(
                state,
                {},
                onOpenSection = { status.sections += it },
                onCapture = { m, s -> captured += m to s },
                usual = usual,
                claudeInstalled = claude,
                onOpenFood = onOpenFood,
                onCraving = onCraving,
                onAddToDay = onAddToDay,
                onAddWater = onAddWater,
                remindersBlocked = status.blocked,
                restoreHeld = status.restore,
                newStory = status.story,
                onOpenStory = { status.stories += it },
                onKeysPrompt = { status.keys++ },
            )
        }
    }

    class StatusSpy(val blocked: Boolean = false, val restore: Boolean = false, val story: String? = null) {
        val sections = mutableListOf<SettingsSection>()
        val stories = mutableListOf<String>()
        var keys = 0
    }

    private fun scrollTo(text: String) =
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))

    @Test
    fun `F60_U1 F65_E2 FR-H04 home has no entry row, no delete and no row menu - a semantics scan`() {
        rigUsed = true
        rig.log("Shakshuka", 520.0, MealSlot.BREAKFAST)
        rig.log("Soup", 220.0, MealSlot.LUNCH)
        compose.setContent { rig.Today() }
        compose.eventually { rig.vm.state.value.meals.any { m -> m.entries.isNotEmpty() } }
        // The change bar (app-wide, not home) names the last change; close it so the scan reads home alone.
        compose.waitUntilAtLeastOneExists(hasText("Added:", substring = true), 10_000)
        compose.runOnIdle { rig.bar.dismiss() }
        compose.waitUntilDoesNotExist(hasText("Added:", substring = true), 10_000)
        val nodes = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            generateSequence(listOf(root)) { level -> level.flatMap { it.children }.takeIf { it.isNotEmpty() } }
                .flatten().toList()
        }
        val texts = nodes.flatMap { n ->
            n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }
        assertThat(texts.filter { it.contains("Shakshuka") || it.contains("Soup") }).isEmpty()
        assertThat(texts.filter { it.startsWith("More options") }).isEmpty()
        val actions = nodes.flatMap { n ->
            n.config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        }
        assertThat(actions.filter { it.contains("Delete", ignoreCase = true) }).isEmpty()
        assertThat(texts.filter { it == "Delete" }).isEmpty()
        // …but the summary is there: Food's card counts what was logged.
        compose.onNodeWithContentDescription("Food, Breakfast 520", substring = true).assertExists()
    }

    @Test
    fun `F65_G4 A-14 a meal is due with his usual - one tap logs it, Something else opens Add food for that meal`() {
        val logged = mutableListOf<UsualChip>()
        home(usual = UsualChipsActions(AddFoodSamples.todayChips(false), { logged += it }))
        compose.onNodeWithContentDescription("Log Cooked white rice, 234 calories").performClick()
        assertThat(logged.map { it.name }).containsExactly("Cooked white rice")
        compose.onNodeWithText("Something else").performClick()
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE to MealSlot.LUNCH)
    }

    @Test
    fun `F65_G4 A-14 no usual - Log Lunch opens Add food, and Snap in Claude only when Claude is installed`() {
        home(claude = false)
        compose.onNodeWithText("Log Lunch").performClick()
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE to MealSlot.LUNCH)
        compose.onAllNodesWithText("Snap in Claude").assertCountEquals(0)
    }

    @Test
    fun `A-14 no usual with Claude installed - the small Snap in Claude is there too`() {
        home(claude = true)
        compose.onNodeWithText("Snap in Claude").performClick()
        assertThat(captured).containsExactly(CaptureMethod.CLAUDE to MealSlot.LUNCH)
    }

    @Test
    fun `F65_G4 FR-H03 from 14_00 with no meal due - I want a snack opens the craving flow`() {
        var craving = 0
        home(TodaySamples.lunchtime.copy(nextAction = NextAction.None, cravingChip = true), onCraving = { craving++ })
        compose.onNodeWithText("I want a snack").performClick()
        assertThat(craving).isEqualTo(1)
    }

    @Test
    fun `F65_G1 ux 2_2 the cards - Food summary and + Add, water +last drink, card tap opens the area`() {
        var food = 0
        val drank = mutableListOf<Int>()
        home(onOpenFood = { food++ }, onAddWater = { drank += it })
        compose.onNodeWithContentDescription("Add food").performClick()
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE to MealSlot.LUNCH)
        // Lunch is due now: the line counts what was logged, never the meal still open.
        compose.onNodeWithContentDescription("Food, Breakfast 520. Opens Food").performClick()
        assertThat(food).isEqualTo(1)
        compose.onNodeWithContentDescription("Water, 1.3 of 2.5 L. Opens Water").assertExists()
        compose.onNodeWithContentDescription("Log again", substring = true).performClick()
        assertThat(drank).hasSize(1)
    }

    @Test
    fun `F65_E1 ux 2_3 an earlier day - the pills are hidden except Food, which adds to that day`() {
        val added = mutableListOf<Pair<String, MealSlot?>>()
        val past = TodaySamples.lunchtime.copy(
            day = "2026-11-06",
            dayOffset = 1,
            meals = TodaySamples.lunchtime.meals.map { it.copy(state = SlotState.MISSED) },
        )
        home(past, onAddToDay = { d, s -> added += d to s })
        compose.onAllNodesWithText("Weigh in").assertCountEquals(0)
        compose.onAllNodesWithText("+ Workout").assertCountEquals(0)
        assertThat(compose.onAllNodesWithContentDescriptionSubstring("Log again")).isEqualTo(0)
        compose.onNodeWithContentDescription("Add food").performClick()
        assertThat(added.map { it.first }).containsExactly("2026-11-06")
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionSubstring(
        text: String,
    ) = onAllNodes(androidx.compose.ui.test.hasContentDescription(text, substring = true))
        .fetchSemanticsNodes().size

    @Test
    fun `F65_G4 ux 2_4 the status line counts the banners, and each row keeps its 1_8 copy and action`() {
        val spy = StatusSpy(blocked = true, restore = true, story = "w1")
        home(status = spy)

        fun open() {
            scrollTo("3 things to look at")
            compose.onNodeWithTag(STATUS_LINE_TAG).performClick()
            compose.onNodeWithText("Things to look at").assertExists()
        }
        open()
        compose.onNodeWithText("Reminders can't reach you: notifications are off for Kalil.").assertExists()
        compose.onNodeWithText("Fix").performClick()
        assertThat(spy.sections).containsExactly(SettingsSection.REMINDERS)
        compose.onAllNodesWithText("Things to look at").assertCountEquals(0) // the action closed the sheet
        open()
        compose.onNodeWithText("A restore didn’t finish", substring = true).assertExists()
        compose.onNodeWithText("Choose").performClick()
        assertThat(spy.sections).containsExactly(SettingsSection.REMINDERS, SettingsSection.BACKUP).inOrder()
        open()
        compose.onNodeWithText("Your week's story is ready").assertExists()
        compose.onNodeWithText("See your week").performClick()
        assertThat(spy.stories).containsExactly("w1")
    }

    @Test
    @Config(qualifiers = "w360dp-h760dp-xxhdpi")
    fun `T611 accept - at 360 dp the first viewport shows the hero, the next step and at least 3 cards`() {
        home()
        compose.onNodeWithTag(NEXT_STEP_TAG).assertIsDisplayed()
        // 014 T667 (FR-V20, screen-map R1): "3 cards" = the hero's Food part + the first row of tiles (Water ·
        // Movement); Weight sits in the second row of the 2×2 grid.
        listOf("Food", "Water", "Movement").forEach { area ->
            compose.onNode(androidx.compose.ui.test.hasContentDescription("$area, ", substring = true))
                .assertIsDisplayed()
        }
    }

    /**
     * D15 (owner decision, P6): a broken backup is the first thing on home — shown without scrolling, above the hero
     * and the next step.
     */
    @Test
    fun `D15 a broken backup is at the top of home - above the next step, no scrolling`() {
        home(TodaySamples.lunchtime.copy(backupBroken = true))
        val banner = compose.onNode(hasText("Backup paused", substring = true))
        banner.assertIsDisplayed()
        val top = banner.fetchSemanticsNode().boundsInRoot.top
        val next = compose.onNodeWithTag(NEXT_STEP_TAG).fetchSemanticsNode().boundsInRoot.top
        assertThat(top).isLessThan(next)
        listOf("Food", "Water", "Weight").forEach { area ->
            val card = compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("$area, ", substring = true))
                .fetchSemanticsNodes()
            card.forEach { assertThat(top).isLessThan(it.boundsInRoot.top) }
        }
    }

    @Test
    fun `F65_G4 P6 backup-broken stays an inline banner on home, never in the sheet`() {
        home(TodaySamples.lunchtime.copy(backupBroken = true))
        scrollTo("Backup paused")
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag(STATUS_LINE_TAG)).assertCountEquals(0)
    }
}
