package app.kalil.ui.food

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.qa.journalGroups
import app.kalil.ui.SpatialFrames
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.BubbleClock
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleKindKey
import app.kalil.ui.components.LocalBubbleClock
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayEntryActions
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayUiState
import app.kalil.ui.today.scrollTo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 014 T680 (FR-V41, A-16, A-24, ux-flows §12, qa-flows F83): an empty Food day is never blank — the LARGE bubble of
 * the band, one sentence and two actions (existing doors only); it replaces 1.9.3's MEDIUM `empty_bubble` and the
 * header bubble is dropped while it shows.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T680EmptyStatesTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private var rigMade = false
    private val rig by lazy { TodayRig(tmp.newFolder()).also { rigMade = true } }

    @After fun close() {
        RuntimeEnvironment.setFontScale(1f)
        if (rigMade) rig.close()
    }

    private fun at(h: Int, m: Int = 0) = BubbleClock(h * 60 + m)

    private val captured = mutableListOf<CaptureMethod>()
    private var closeDay = 0
    private val snapped = mutableListOf<MealSlot>()
    private val likeYesterday = mutableListOf<MealSlot>()

    private fun show(
        clock: BubbleClock,
        state: TodayUiState = TodaySamples.emptyDay,
        content: @Composable () -> Unit = {
            FoodDayScreen(
                state,
                onCapture = { m, _ -> captured += m },
                onCloseDay = { closeDay++ },
                entryActions = TodayEntryActions(
                    onSnapNow = { snapped += it },
                    onSameAsYesterday = { likeYesterday += it },
                ),
            )
        },
    ) {
        compose.setContent {
            KalilTheme { CompositionLocalProvider(LocalBubbleClock provides clock) { content() } }
        }
        compose.waitForIdle()
    }

    private fun kinds() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(BubbleKindKey), true)
        .fetchSemanticsNodes().map { it.config[BubbleKindKey] }

    private fun scrollToPage(text: String) = compose.scrollTo(text)

    private fun button(text: String) = compose.onNode(hasText(text) and hasClickAction())

    @Test
    fun `F83_G1 F79_U1 08-00 - the morning page, MORNING bubble, snap and like yesterday`() {
        val withBreakfast = TodaySamples.emptyDay.copy(
            meals = TodaySamples.emptyDay.meals.map {
                if (it.slot == MealSlot.BREAKFAST) it.copy(yesterdayIds = listOf("y1")) else it
            },
        )
        show(at(8), withBreakfast)
        scrollToPage("A new day, a clean page")
        compose.onNodeWithText("What did you have this morning? Snap, search, or repeat yesterday.").assertExists()
        assertThat(kinds()).containsExactly(BubbleKind.MORNING) // one per screen: no header bubble
        scrollToPage("Snap a meal")
        button("Snap a meal").performClick()
        scrollToPage("Like yesterday morning")
        button("Like yesterday morning").performClick()
        compose.waitForIdle()
        assertThat(snapped).hasSize(1)
        assertThat(likeYesterday).containsExactly(MealSlot.BREAKFAST)
    }

    @Test
    fun `F83_E1 like yesterday morning is hidden when yesterday had no breakfast`() {
        show(at(8))
        scrollToPage("A new day, a clean page")
        compose.onNodeWithText("Like yesterday morning").assertDoesNotExist()
        compose.onNodeWithText("Snap a meal").assertExists()
    }

    @Test
    fun `F83_G1 13-00 - the noon page, the Food companion, snap and add`() {
        show(at(13))
        scrollToPage("What did you eat today?")
        compose.onNodeWithText("One photo is enough. The rest can wait.").assertExists()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
        scrollToPage("+ Add")
        compose.onNodeWithTag(EMPTY_DAY_TAG).assertExists()
        val add = compose.onNode(
            hasText("+ Add") and hasClickAction() and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag(EMPTY_DAY_TAG)),
        )
        add.performClick()
        compose.waitForIdle()
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE)
    }

    @Test
    fun `F83_G1 22-00 - the evening page, SLEEPY, rough guess opens the close-day sheet`() {
        show(at(22))
        scrollToPage("Nothing logged yet today. Rough is fine")
        compose.onNodeWithText("A rough guess beats an empty day.").assertExists()
        assertThat(kinds()).containsExactly(BubbleKind.SLEEPY)
        scrollToPage("Rough guess")
        button("Rough guess").performClick()
        compose.waitForIdle()
        assertThat(closeDay).isEqualTo(1)
        compose.onNodeWithText("Snap a meal").assertDoesNotExist()
    }

    @Test
    fun `F83_E2 a close-day time of 22-30 - noon at 22-29, evening at 22-30`() {
        show(BubbleClock(22 * 60 + 29, closeDayMinute = 22 * 60 + 30))
        scrollToPage("What did you eat today?")
        compose.onNodeWithText("Nothing logged yet today. Rough is fine").assertDoesNotExist()
    }

    @Test
    fun `F83_E2 a close-day time of 22-30 - the evening at 22-30`() {
        show(BubbleClock(22 * 60 + 30, closeDayMinute = 22 * 60 + 30))
        scrollToPage("Nothing logged yet today. Rough is fine")
    }

    @Test
    fun `FR-V41 an earlier empty day - the evening page at any hour`() {
        show(at(8), TodaySamples.emptyDay.copy(dayOffset = 2))
        scrollToPage("Nothing logged yet today. Rough is fine")
    }

    @Test
    fun `FR-V41 a day ahead - no empty page, the header bubble stays`() {
        show(at(13), TodaySamples.emptyDay.copy(dayOffset = -1))
        compose.onNodeWithTag(EMPTY_DAY_TAG).assertDoesNotExist()
        assertThat(kinds()).containsExactly(BubbleKind.FOOD)
    }

    @Test
    fun `FR-V41 a day with entries - no empty page, the header bubble`() {
        show(at(8), TodaySamples.lunchtime)
        compose.onNodeWithTag(EMPTY_DAY_TAG).assertDoesNotExist()
        assertThat(kinds()).containsExactly(BubbleKind.MORNING)
    }

    @Test
    fun `F83_E3 200 percent - every text and both actions, 48 dp each`() {
        RuntimeEnvironment.setFontScale(2f)
        show(at(13))
        listOf("What did you eat today?", "One photo is enough. The rest can wait.", "Snap a meal").forEach {
            scrollToPage(it)
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        scrollToPage("+ Add")
        val min = with(compose.density) { 48.dp.toPx() }
        listOf("Snap a meal", "+ Add").forEach { label ->
            compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().forEach {
                assertWithMessage(label).that(it.touchBoundsInRoot.height).isAtLeast(min - 0.5f)
            }
        }
    }

    @Test
    fun `F84 SC-V3 reduce motion - the empty page moves nothing and the bubble draws no frame`() {
        val frames = SpatialFrames(compose)
        var day by androidx.compose.runtime.mutableStateOf(TodaySamples.lunchtime)
        frames.show {
            CompositionLocalProvider(LocalBubbleClock provides at(8)) { FoodDayScreen(day) }
        }
        frames.assertNoSpatialFrames { day = TodaySamples.emptyDay }
    }

    @Test
    fun `A-24 F83_G1 like yesterday morning - one journaled COPY group, breakfast copied`() {
        rig.log("Oats", 300.0, MealSlot.BREAKFAST, day = "2026-11-06")
        show(at(8), content = { rig.Food(onCapture = { m, _ -> captured += m }) })
        compose.eventually { !rig.vm.state.value.loading }
        val before = runBlocking { rig.t.db.journalGroups().size }
        scrollToPage("Like yesterday morning")
        button("Like yesterday morning").performClick()
        compose.eventually { rig.live().any { e -> e.items.any { it.name == "Oats" } } }
        val groups = runBlocking { rig.t.db.journalGroups() }.drop(before)
        assertThat(groups).hasSize(1)
        // once copied, the day is no longer empty: the page leaves and the header bubble returns
        compose.eventually { runCatching { compose.onNodeWithTag(EMPTY_DAY_TAG).assertDoesNotExist() }.isSuccess }
    }
}
