package app.kalil.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.model.MealSlot
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.food.gated
import app.kalil.ui.food.openCapture
import app.kalil.ui.food.todayState
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 014 T664 (FR-V10, FR-V11, D-105, D-109, A-18, A-22), qa-flows F77: the frame — the floating pill that never hides,
 * the „+“ on every tab that asks for it (and only there), the measured bottom stack.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F77FrameTest {
    @get:Rule val compose = createComposeRule()

    private val fab = hasContentDescription("Log something")
    private val tabs = listOf("Today", "Food", "Progress", "More")

    /** The frame on [selected]; each tab in [captures] registers its „+“ (null = hidden), a long list as content. */
    @Composable
    private fun Frame(
        selected: TopLevelDestination?,
        captures: Map<TopLevelDestination, Capture?>,
        bar: (@Composable () -> Unit)? = null,
    ) = KalilTheme {
        KalilScaffold(selected = selected, onSelect = {}, changeBar = bar) { padding ->
            captures.forEach { (tab, capture) -> FrameFab(tab, capture) }
            LazyColumn(Modifier.fillMaxSize().padding(padding).testTag(LIST)) {
                items(ROWS) { i -> BasicText("Row $i", Modifier.heightIn(min = 56.dp).testTag("row$i")) }
            }
        }
    }

    @Test
    fun `F77_G2 the plus sheet in the 1_9_3 order on every tab, long-press is Claude`() {
        val got = mutableListOf<CaptureMethod>()
        var tab by mutableStateOf(TopLevelDestination.TODAY)
        compose.setContent {
            Frame(tab, TopLevelDestination.entries.associateWith { { m: CaptureMethod, _: MealSlot? -> got += m } })
        }
        TopLevelDestination.entries.forEach { t ->
            tab = t
            compose.waitForIdle()
            compose.onAllNodes(fab).assertCountEquals(1)
            compose.onNode(fab).performTouchInput { longClick() }
            assertThat(got.last()).isEqualTo(CaptureMethod.CLAUDE)
        }
        compose.onNode(fab).performClick()
        compose.waitUntilAtLeastOneExists(hasText("What to log?"), 5_000)
        val order = listOf("Snap in Claude", "Add food", "Barcode", "Manual entry", "I want a snack") + LATER
        val tops = order.map { label ->
            compose.waitUntilAtLeastOneExists(hasText(label), 5_000)
            compose.onNode(hasText(label)).getUnclippedBoundsInRoot().top.value
        }
        assertThat(tops).isInOrder() // the 1.9.3 `captureActions` order (D-109: same sheet, same entries)
    }

    @Test
    fun `F77_G2 only the shown tab's FAB, with its own capture - none for a tab that asks for none`() {
        val got = mutableListOf<String>()
        var tab by mutableStateOf(TopLevelDestination.FOOD)
        compose.setContent {
            Frame(
                tab,
                mapOf(
                    TopLevelDestination.FOOD to { _, _ -> got += "food" },
                    TopLevelDestination.TODAY to { _, _ -> got += "today" },
                    TopLevelDestination.MORE to null,
                ),
            )
        }
        compose.onNode(fab).performTouchInput { longClick() }
        tab = TopLevelDestination.TODAY
        compose.waitForIdle()
        compose.onNode(fab).performTouchInput { longClick() }
        assertThat(got).containsExactly("food", "today").inOrder()
        tab = TopLevelDestination.MORE // a day ahead / closed day / selection: the tab registers none
        compose.waitForIdle()
        compose.onAllNodes(fab).assertCountEquals(0)
        tab = TopLevelDestination.PROGRESS // nothing registered at all
        compose.waitForIdle()
        compose.onAllNodes(fab).assertCountEquals(0)
        tabs.forEach { compose.onNode(hasText(it) and isSelectable()).assertExists() } // the nav never hides
    }

    @Test
    fun `F77_E5 F77_B1 off the tabs - the add flow, an area - no nav and no FAB`() {
        compose.setContent { Frame(null, mapOf(TopLevelDestination.FOOD to { _, _ -> })) }
        compose.onAllNodes(fab).assertCountEquals(0)
        tabs.forEach { compose.onAllNodes(hasText(it) and isSelectable()).assertCountEquals(0) }
    }

    @Test
    fun `F77_M1 F77_E3 a long scroll never hides the nav or the bar - the last row clears the stack`() {
        compose.setContent {
            Frame(TopLevelDestination.FOOD, mapOf(TopLevelDestination.FOOD to { _, _ -> }), bar = { Bar() })
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(ROWS - 1)
        compose.waitForIdle()
        compose.onNode(hasText("Food") and isSelected()).assertIsDisplayed()
        compose.onNode(fab).assertIsDisplayed()
        val last = compose.onNodeWithTag("row${ROWS - 1}").getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag(BAR).getUnclippedBoundsInRoot()
        val pill = compose.onNode(hasText("Food") and isSelectable()).getUnclippedBoundsInRoot()
        assertThat(last.bottom.value).isAtMost(bar.top.value)
        assertThat(bar.bottom.value).isAtMost(pill.top.value)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F77_E1 F77_E3 at 200 percent - unselected tabs are icon-only with their names in semantics, 48 dp`() {
        compose.setContent {
            Frame(TopLevelDestination.FOOD, mapOf(TopLevelDestination.FOOD to { _, _ -> }), bar = { Bar(lines = 2) })
        }
        tabs.forEach { label ->
            val node = compose.onNode(hasText(label) and isSelectable())
            val b = node.getUnclippedBoundsInRoot()
            // 48 dp = 144 px at xxhdpi; the dp read back from px may round to 47.99998.
            assertThat((b.bottom - b.top).value).isAtLeast(48f - DP_EPSILON)
            assertThat((b.right - b.left).value).isAtLeast(48f - DP_EPSILON)
        }
        // Unselected: the name lives on the tab itself (semantics), no label is drawn; the selected tab draws its name.
        val today = compose.onAllNodes(hasText("Today"), useUnmergedTree = true).fetchSemanticsNodes()
        assertThat(today.map { it.config.contains(SemanticsProperties.Selected) }).containsExactly(true)
        val food = compose.onAllNodes(hasText("Food"), useUnmergedTree = true).fetchSemanticsNodes()
        assertThat(food.count { !it.config.contains(SemanticsProperties.Selected) }).isEqualTo(1)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(ROWS - 1)
        compose.waitForIdle()
        val last = compose.onNodeWithTag("row${ROWS - 1}").getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag(BAR).getUnclippedBoundsInRoot()
        assertThat(last.bottom.value).isAtMost(bar.top.value) // the two-line bar at 200 % never covers the last row
    }

    /**
     * BUG-133 (T664 golden review): at 200 % the selected tab's name wrapped one letter per line („א/ו/כ/ל“) — the pill
     * beside the „+“ left it too little width. Every tab, selected, draws its name on one line, whole, in en and he.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // real text widths (the legacy mode measures a word a few px wide)
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F77_E1 BUG-133 at 200 percent the selected tab's name is one line, never cut - en`() = selectedNameOneLine()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // real text widths (the legacy mode measures a word a few px wide)
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F77_E1 BUG-133 at 200 percent the selected tab's name is one line, never cut - he`() = selectedNameOneLine()

    private fun selectedNameOneLine() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        var selected by mutableStateOf(TopLevelDestination.TODAY)
        compose.setContent { Frame(selected, TopLevelDestination.entries.associateWith { { _, _ -> } }) }
        TopLevelDestination.entries.forEach { top ->
            selected = top
            compose.waitForIdle()
            val label = context.getString(top.label)
            val node = compose.onAllNodes(hasText(label), useUnmergedTree = true).fetchSemanticsNodes()
                .single { n -> n.config.contains(SemanticsActions.GetTextLayoutResult) }
            // One line of labelLarge (20 sp line height, ×2 here): wrapped letter by letter it was four lines tall.
            val oneLine = with(compose.density) { 20.sp.toPx() } * 1.5f
            assertWithMessage(label).that(node.boundsInRoot.height).isLessThan(oneLine)
            assertWithMessage(label).that(node.boundsInRoot.width).isGreaterThan(node.boundsInRoot.height)
            val tab = compose.onNode(hasText(label) and isSelectable()).getUnclippedBoundsInRoot()
            val tabWidth = with(compose.density) { (tab.right - tab.left).toPx() }
            assertWithMessage(label).that(node.boundsInRoot.width).isAtMost(tabWidth)
        }
    }

    @Test
    fun `F77_E6 RTL and LTR - the nav order mirrors, the FAB sits at the end side`() {
        var dir by mutableStateOf(LayoutDirection.Ltr)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                Frame(TopLevelDestination.TODAY, mapOf(TopLevelDestination.TODAY to { _, _ -> }))
            }
        }

        fun x(label: String) = compose.onNode(hasText(label) and isSelectable()).getUnclippedBoundsInRoot().left.value
        val fabX = { compose.onNode(fab).getUnclippedBoundsInRoot().left.value }
        assertThat(x("Today")).isLessThan(x("More"))
        assertThat(fabX()).isGreaterThan(x("More"))
        dir = LayoutDirection.Rtl
        compose.waitForIdle()
        assertThat(x("Today")).isGreaterThan(x("More"))
        assertThat(fabX()).isLessThan(x("More"))
    }

    /** T687 F77 G1: the tab route table is 1.9.3's — the same four routes, labels and order (D-87, FR-V10). */
    @Test
    fun `F77_G1 the tab routes are 1_9_3's - Today, Food, Progress, More, same routes and labels, in that order`() {
        assertThat(TopLevelDestination.entries.map { it.route }).containsExactly(
            app.kalil.ui.navigation.TodayRoute,
            app.kalil.ui.navigation.FoodRoute,
            app.kalil.ui.navigation.ProgressRoute,
            app.kalil.ui.navigation.MoreRoute,
        ).inOrder()
        assertThat(TopLevelDestination.entries.map { it.label }).containsExactly(
            app.kalil.R.string.nav_today,
            app.kalil.R.string.nav_food,
            app.kalil.R.string.nav_progress,
            app.kalil.R.string.nav_more,
        ).inOrder()
    }

    @Test
    fun `F77_I1 a rotation keeps the plus sheet open`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { Frame(TopLevelDestination.FOOD, mapOf(TopLevelDestination.FOOD to { _, _ -> })) }
        compose.onNode(fab).performClick()
        compose.waitUntilAtLeastOneExists(hasText("What to log?"), 5_000)
        restore.emulateSavedInstanceStateRestore()
        compose.waitUntilAtLeastOneExists(hasText("What to log?"), 5_000)
    }

    @Test
    fun `F77_G3 A-18 Progress and More log for today - a closed today asks, another day shown never moves it`() {
        val day = "2026-11-07"
        val closedToday = TodaySamples.lunchtime.copy(day = day, dayOffset = 0, dayState = DayStateKind.COMPLETE)
        val opened = mutableListOf<Pair<CaptureMethod, String?>>()
        val asked = mutableListOf<CaptureMethod>()

        fun capture(state: app.kalil.ui.today.TodayUiState) = todayState(state).let { today ->
            gated(
                today,
                openCapture(
                    today,
                    onCapture = { m, _ -> opened += m to null },
                    onCaptureOnDay = { m, _, d -> opened += m to d },
                    onAddToDay = { _, _ -> },
                    onToday = {},
                    onOpenWater = { opened += CaptureMethod.WATER to null },
                ),
            ) { m, _ ->
                asked += m
            }
        }
        capture(closedToday)(CaptureMethod.FAVORITE, null) // today closed → D-94 asks first
        assertThat(asked).containsExactly(CaptureMethod.FAVORITE)
        assertThat(opened).isEmpty()
        capture(closedToday)(CaptureMethod.WATER, null) // water never asks
        // Yesterday on Today/Food (SelectedDay): Progress's „+“ still logs for today — no day, no question.
        val yesterday = closedToday.copy(day = "2026-11-06", dayOffset = 1)
        capture(yesterday)(CaptureMethod.FAVORITE, MealSlot.LUNCH)
        assertThat(opened).containsExactly(CaptureMethod.WATER to null, CaptureMethod.FAVORITE to null).inOrder()
        assertThat(asked).hasSize(1)
    }

    @Composable
    private fun Bar(lines: Int = 1) {
        Box(Modifier.testTag(BAR).heightIn(min = 56.dp)) {
            BasicText(List(lines) { "Deleted the toast · Undo" }.joinToString("\n"))
        }
    }

    private companion object {
        const val ROWS = 40
        const val LIST = "list"
        const val BAR = "bar"
        const val DP_EPSILON = 0.001f
        val LATER = listOf("Drinks", "Weight", "Workout")
    }
}
