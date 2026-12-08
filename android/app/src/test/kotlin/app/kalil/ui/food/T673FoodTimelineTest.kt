package app.kalil.ui.food

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.ItemUi
import app.kalil.ui.today.TodayEntryActions
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayUiState
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 014 T673 (FR-V21, ux §2, A-34, A-35): Food's day as a timeline — the now card's three buttons (A-34: its „צלם“ is
 * „צלם לאחר כך“), a later meal opens Add for it in one tap, every item row stays visible (no „עוד N“ fold), the day
 * summary keeps its words, and a closed day keeps its lock (D-94).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T673FoodTimelineTest {
    @get:Rule val compose = createComposeRule()

    private val captured = mutableListOf<Pair<CaptureMethod, MealSlot?>>()
    private val snapped = mutableListOf<MealSlot>()

    private fun show(state: TodayUiState) {
        compose.setContent {
            KalilTheme {
                FoodDayScreen(
                    state,
                    onCapture = { m, s -> captured += m to s },
                    entryActions = TodayEntryActions(onSnapNow = { snapped += it }),
                )
            }
        }
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
    }

    @Test
    fun `F84_G3 F-V21 A-34 the now card - Now chip, Snap for later and Add to Lunch, each one tap`() {
        show(TodaySamples.lunchtime)
        val inNow = hasAnyAncestor(hasTestTag(NOW_CARD_TAG))
        scrollTo(hasTestTag(NOW_CARD_TAG))
        compose.onNode(hasText("Now") and inNow, useUnmergedTree = true).assertExists()
        // A-34: the now card's „צלם“ is the D-71 capture, read as snap_later_cd.
        compose.onNode(hasContentDescription("Snap Lunch now, details later") and inNow).performClick()
        assertThat(snapped).containsExactly(MealSlot.LUNCH)
        // One „Add to Lunch“ on the meal (the header „+“ gave its place to „+ Add“).
        compose.onAllNodes(hasContentDescription("Add to Lunch")).assertCountEquals(1)
        compose.onNode(hasContentDescription("Add to Lunch") and inNow).performClick()
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE to MealSlot.LUNCH)
        // The now card has no not-logged line and no Claude snap (Claude stays on the FAB and in Add).
        compose.onAllNodesWithText("Not logged", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Snap in Claude").assertCountEquals(0)
        // The logged breakfast and the later meals are not now cards.
        compose.onAllNodesWithTag(NOW_CARD_TAG).assertCountEquals(1)
    }

    @Test
    fun `F-V21 a later meal - a tap on its card opens Add for it, and it reads Later today`() {
        show(TodaySamples.lunchtime)
        val dinner = hasTestTag(LATER_CARD_TAG) and hasAnyDescendant(hasText("Dinner", substring = true))
        scrollTo(dinner)
        compose.onNode(dinner and hasText("Later today", substring = true)).assertExists()
        compose.onNode(dinner).performSemanticsAction(SemanticsActions.OnClick)
        assertThat(captured).containsExactly(CaptureMethod.FAVORITE to MealSlot.DINNER)
        val label = compose.onNode(dinner).fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertThat(label).isEqualTo("Add to Dinner")
    }

    @Test
    fun `BUG-142 while selecting a later card keeps its height for the rail's dot and opens nothing`() {
        compose.setContent {
            KalilTheme {
                FoodDayScreen(
                    TodaySamples.lunchtime,
                    onCapture = { m, s -> captured += m to s },
                    selection = setOf("e1"),
                )
            }
        }
        val dinner = hasTestTag(LATER_CARD_TAG) and hasAnyDescendant(hasText("Dinner", substring = true))
        scrollTo(dinner)
        val card = compose.onNode(dinner).getUnclippedBoundsInRoot()
        // Without its „+“ (selection hides it) the one-row card was 38 dp and cut the rail's dot.
        assertThat((card.bottom - card.top).value).isAtLeast(56f)
        assertThat(compose.onNode(dinner).fetchSemanticsNode().config.contains(SemanticsActions.OnClick)).isFalse()
    }

    private fun lunchOf(n: Int, prefix: String, day: String = TodaySamples.itemRows.day) = TodaySamples.itemRows.copy(
        day = day,
        meals = TodaySamples.itemRows.meals.map { m ->
            if (m.slot != MealSlot.LUNCH) {
                m
            } else {
                val items = (1..n).map { ItemUi("$prefix$it", "$prefix $it", 100, 2, 10, 3, grams = 50.0) }
                m.copy(entries = listOf(m.entries.single().copy(items = items)))
            }
        },
    )

    /** T687 F79 E2: the case's „4 rows + עוד 8“ is amended by A-35 (Food shows every item row; no fold in Food). */
    @Test
    fun `F79_E2 A-35 12 items in one meal - all 12 rows in place, none folded away`() {
        show(lunchOf(12, "Dish"))
        (1..12).forEach { i ->
            scrollTo(hasText("Dish $i"))
            compose.onNodeWithText("Dish $i").assertExists()
        }
        compose.onAllNodesWithText("more", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun `F79_I1 swiping days while the next day loads - the right day ends on screen, no stale rows`() {
        var state by androidx.compose.runtime.mutableStateOf(lunchOf(2, "Oldday"))
        compose.setContent { KalilTheme { FoodDayScreen(state) } }
        scrollTo(hasText("Oldday 1"))
        // The swipe: the next day starts loading (the old rows must go), then a second swipe lands before it arrives.
        compose.runOnIdle { state = lunchOf(2, "Oldday").copy(day = "2026-12-09", loading = true, meals = emptyList()) }
        compose.runOnIdle { state = lunchOf(2, "Newday", day = "2026-12-10").copy(loading = true, meals = emptyList()) }
        compose.runOnIdle { state = lunchOf(2, "Newday", day = "2026-12-10") }
        compose.waitForIdle()
        scrollTo(hasText("Newday 1"))
        compose.onNodeWithText("Newday 1").assertExists()
        compose.onAllNodesWithText("Oldday", substring = true).assertCountEquals(0)
    }

    @Test
    fun `F84_G3 A-35 every item row of a six-item meal is visible - no more fold in Food`() {
        val six = (1..6).map { ItemUi("x$it", "Food $it", 100, 2, 10, 3, grams = 50.0) }
        val state = TodaySamples.itemRows.copy(
            meals = TodaySamples.itemRows.meals.map { m ->
                if (m.slot != MealSlot.LUNCH) m else m.copy(entries = listOf(m.entries.single().copy(items = six)))
            },
        )
        show(state)
        (1..6).forEach { i ->
            scrollTo(hasText("Food $i"))
            compose.onNodeWithText("Food $i").assertExists()
        }
        compose.onAllNodesWithText("more", substring = true, ignoreCase = true).assertCountEquals(0)
        assertThat(compose.onAllNodesWithTag(ITEM_ROW_TAG).fetchSemanticsNodes().size).isAtLeast(1)
    }

    @Test
    fun `F-V21 the day summary - the day's words, the target, the macro grams and both arrows`() {
        show(TodaySamples.lunchtime)
        val summary = compose.onNode(hasText("Today · 1,130 kcal"))
        summary.assertExists()
        val cd = summary.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertThat(cd).contains("of 1,950 kcal")
        val bar = compose.onNodeWithTag(MACRO_BAR_TAG).fetchSemanticsNode()
        assertThat(bar.config[SemanticsProperties.ContentDescription].single()).startsWith("1,130 kcal · protein")
        compose.onNode(hasContentDescription("Previous day")).assertExists()
        compose.onNode(hasContentDescription("Next day")).assertExists()
    }

    @Test
    fun `F79_M1 D-94 a closed day - no now card and no capture, the locked line stays`() {
        show(TodaySamples.lunchtime.copy(dayState = app.kalil.core.day.DayStateKind.COMPLETE))
        compose.onNodeWithTag(DAY_LOCKED_TAG).assertExists()
        compose.onAllNodesWithTag(NOW_CARD_TAG).assertCountEquals(0)
        compose.onAllNodesWithText("Snap for later").assertCountEquals(0)
        compose.onAllNodes(hasContentDescription("Add to Lunch")).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun `200 percent - the now buttons wrap whole, each at least 48 dp, inside the card`() {
        show(TodaySamples.lunchtime)
        scrollTo(hasTestTag(NOW_CARD_TAG))
        val card = compose.onNodeWithTag(NOW_CARD_TAG).getUnclippedBoundsInRoot()
        listOf("Snap Lunch now, details later", "Add to Lunch").forEach { name ->
            val b = compose.onNode(hasContentDescription(name)).getUnclippedBoundsInRoot()
            assertThat((b.bottom - b.top).value).isAtLeast(48f)
            assertThat(b.left.value).isAtLeast(card.left.value - 0.5f)
            assertThat(b.right.value).isAtMost(card.right.value + 0.5f)
        }
        val rail = compose.onAllNodesWithTag(RAIL_TAG, useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        assertThat((rail.right - rail.left)).isEqualTo(48.dp)
    }
}
