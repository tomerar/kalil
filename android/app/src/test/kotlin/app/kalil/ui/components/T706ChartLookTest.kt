package app.kalil.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 015 T706 (FR-D01…D05, A-24, A-28): the taller plot, no guideline on the goal, the calorie band under the bars, the
 * crosshair on bar topics too, and where the band is named (the card's readout, the full view's legend row).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T706ChartLookTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)

    private fun cal(back: Long, kcal: Int) = today.minusDays(back) to
        DayInput.calories(DayTotals(today.minusDays(back), kcal, 3, 3, false), 1950.0)

    /** Day 3 (three days ago) has no entry: an empty column. */
    private val points = ChartSeries.series(
        mapOf(cal(6, 1900), cal(5, 1700), cal(4, 2100), cal(2, 2600), cal(1, 1700), cal(0, 900)),
        today,
        ChartRange.WEEK,
    )

    private var topic by mutableStateOf(ChartTopic.CALORIES)
    private var full by mutableStateOf(false)
    private var shown = false

    /** One composition per test (the rule allows one); later calls switch the topic or the view. */
    private fun show(t: ChartTopic = ChartTopic.CALORIES, fullView: Boolean = false) {
        topic = t
        full = fullView
        if (!shown) {
            shown = true
            compose.setContent {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    KalilTheme { KalilChart(topic, ChartRange.WEEK, points, 1950.0, false, {}, fullView = full) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun plot(): PixelMap = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()

    private fun emptyColumnX(img: PixelMap) = (img.width * PLOT_SHARE / 7 * 3.5f).toInt()

    @Test
    fun `FR-D02 no guideline within 8 dp of the goal - the others stay`() {
        // 0.1 px per kcal: 2000 is 5 px from the goal 1950, 1000 is 95 px.
        assertThat(clearOfGoal(listOf(0.0, 1000.0, 2000.0, 3000.0), 1950.0, 0.1f, 8f))
            .containsExactly(0.0, 1000.0, 3000.0).inOrder()
        assertThat(clearOfGoal(listOf(0.0, 1000.0, 2000.0), 1500.0, 0.1f, 8f)).containsExactly(0.0, 1000.0, 2000.0)
    }

    @Test
    fun `FR-D02 the full view allows 5 ticks, the card 4`() {
        assertThat(chartTicks(points, ChartTopic.CALORIES, 1950.0).size).isAtMost(4)
        assertThat(chartTicks(points, ChartTopic.CALORIES, 1950.0, maxTicks = 5).size).isAtMost(5)
    }

    @Test
    fun `A-6 the calorie axis reaches the band top - 1_1 x the goal - steps only the goal`() {
        val low = ChartSeries.series(mapOf(cal(0, 1000), cal(1, 1200)), today, ChartRange.WEEK)
        assertThat(chartTicks(low, ChartTopic.CALORIES, 1900.0).last()).isAtLeast(2090.0)
        assertThat(chartTicks(low, ChartTopic.STEPS, 1900.0).last()).isAtLeast(1900.0)
    }

    @Test
    fun `FR-D01 the card plot is 220 dp plus the label band`() {
        show()
        compose.onNodeWithTag(PLOT_TAG).assertHeightIsEqualTo(244.dp)
    }

    @Test
    fun `FR-D04 the calorie band fills the empty day's column around the goal - steps have none`() {
        show(ChartTopic.CALORIES)
        val calories = plot()
        show(ChartTopic.STEPS)
        val steps = plot()
        val x = emptyColumnX(calories)
        val differ = (0 until calories.height).filter { y -> calories[x, y] != steps[x, y] }
        // ±10 % of 1,950 on a 0–3,000 axis over ~190 dp of plot is about 25 dp; at xxhdpi far more than 30 px.
        assertThat(differ.size).isGreaterThan(BAND_MIN_PX)
        assertThat(differ.last() - differ.first()).isLessThan(differ.size + 8) // one stripe (the goal line inside)
    }

    @Test
    fun `FR-D05 a selected day draws the crosshair on a bar topic too`() {
        show(ChartTopic.STEPS)
        val before = plot()
        val node = compose.onNodeWithTag(PLOT_TAG)
        node.performTouchInput { down(androidx.compose.ui.geometry.Offset(width * PLOT_SHARE / 7 * 5.5f, height / 2f)) }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.waitForIdle()
        node.captureToImage()
        node.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.waitForIdle()
        compose.onAllNodesWithText("· 8.12", substring = true, useUnmergedTree = true).fetchSemanticsNodes().let {
            assertThat(it).isNotEmpty() // the day is selected
        }
        val after = plot()
        // Day 5 is a 1,700 bar: above it the plot is empty. The 1 dp line sits somewhere in the day's slot.
        val slot = after.width * PLOT_SHARE / 7
        val mid = after.height / 5
        val drawn = ((slot * 5).toInt() until (slot * 6).toInt()).maxOf { x ->
            (mid - 20..mid + 20).count { y -> after[x, y] != before[x, y] }
        }
        assertThat(drawn).isEqualTo(41) // a whole vertical line through the window
    }

    @Test
    fun `FR-D04 A-28 the card names the band in its readout, the full view in its legend, steps nowhere`() {
        show(ChartTopic.CALORIES)
        assertThat(compose.onAllNodesWithText("Target range ±10%").fetchSemanticsNodes()).hasSize(1)
        show(ChartTopic.CALORIES, fullView = true)
        assertThat(compose.onAllNodesWithText("Target range ±10%").fetchSemanticsNodes()).hasSize(1)
        assertThat(compose.onAllNodesWithText("Target").fetchSemanticsNodes()).hasSize(1) // the legend's goal line
        show(ChartTopic.STEPS)
        assertThat(compose.onAllNodesWithText("Target range ±10%").fetchSemanticsNodes()).isEmpty()
    }

    private companion object {
        const val PLOT_SHARE = 0.86f
        const val FRAME = 32L
        const val BAND_MIN_PX = 30
    }
}
