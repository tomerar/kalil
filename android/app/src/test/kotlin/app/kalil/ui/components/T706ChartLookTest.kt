package app.kalil.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
import com.google.common.truth.Truth.assertWithMessage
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

    /** Weight plots its trend (a gentle fall) and two weigh-ins; the goal is far, so no goal line. */
    private val weightPoints = ChartSeries.weight(
        mapOf(today to 89.0, today.minusDays(3) to 89.6),
        (0L..6L).associate { today.minusDays(it) to 89.0 + it * 0.1 },
        today,
        ChartRange.WEEK,
    )

    private var topic by mutableStateOf(ChartTopic.CALORIES)
    private var full by mutableStateOf(false)
    private var goal by mutableStateOf<Double?>(1950.0)
    private var shown = false

    /** One composition per test (the rule allows one); later calls switch the topic or the view. */
    private fun show(t: ChartTopic = ChartTopic.CALORIES, fullView: Boolean = false) {
        topic = t
        full = fullView
        goal = 1950.0.takeUnless { t == ChartTopic.WEIGHT }
        if (!shown) {
            shown = true
            compose.setContent {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    KalilTheme {
                        val pts = if (topic == ChartTopic.WEIGHT) weightPoints else points
                        KalilChart(topic, ChartRange.WEEK, pts, goal, false, {}, fullView = full)
                    }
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
    fun `FR-D01 F85 G1 the card plot is 220 dp plus the label band, on every topic`() {
        // The full view's 300 dp: T670ChartFullTest `F85 G1 …` (ChartFullScreen passes its own plot height).
        ChartTopic.entries.forEach { t ->
            show(t)
            compose.onNodeWithTag(PLOT_TAG).assertHeightIsEqualTo(244.dp)
        }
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

    /** The most frequent colour in column [x] (a bar's own colour, where the bar is the tallest thing there). */
    private fun PixelMap.modeAt(x: Int): Color =
        (0 until height).groupingBy { this[x, it] }.eachCount().maxBy { it.value }.key

    private fun slotX(img: PixelMap, i: Int) = (img.width * PLOT_SHARE / 7 * (i + 0.5f)).toInt()

    private fun PixelMap.bg() = this[0, 0]

    @Test
    fun `F85 G2 the band spans 0_9 to 1_1 x the target, on CALORIES only, under the bars`() {
        show(ChartTopic.STEPS)
        val steps = plot()
        show(ChartTopic.CALORIES)
        val cal = plot()
        val ticks = chartTicks(points, ChartTopic.CALORIES, 1950.0)
        assertThat(ticks).isEqualTo(chartTicks(points, ChartTopic.STEPS, 1950.0))
        // The scale: day 5 (1,700 kcal, under the band) is a whole bar of the accent from the base.
        val x5 = slotX(cal, 5)
        val accent = cal.modeAt(x5)
        val bar = (0 until cal.height).filter { cal[x5, it] == accent }
        val base = bar.last() + 1
        val pxPerKcal = (base - bar.first()) / 1700.0
        // The band in the empty column (day 3): the rows that differ from the same column on steps.
        val x = emptyColumnX(cal)
        val band = (0 until cal.height).filter { y -> cal[x, y] != steps[x, y] }
        assertThat((base - band.last() - 1).toDouble()).isWithin(TOLERANCE_PX).of(1950.0 * 0.9 * pxPerKcal)
        assertThat((base - band.first()).toDouble()).isWithin(TOLERANCE_PX).of(1950.0 * 1.1 * pxPerKcal)
        val bandColour = cal[x, band.first() + 2]
        assertThat(bandColour).isNotEqualTo(cal.bg())
        // A-24: day 2 (2,100 kcal) crosses the band; inside the band its pixels are the bar's own colour.
        val inBand = base - Math.round(1850 * pxPerKcal).toInt()
        assertThat(inBand).isIn(band.first()..band.last())
        assertThat(cal[slotX(cal, 2), inBand]).isEqualTo(accent)
        // Every other topic: not one pixel of the band's colour.
        ChartTopic.entries.filter { it != ChartTopic.CALORIES }.forEach { t ->
            show(t)
            val img = plot()
            val hits = (0 until img.width).sumOf { px ->
                (0 until img.height).count { py -> img[px, py] == bandColour }
            }
            assertWithMessage("$t").that(hits).isEqualTo(0)
        }
    }

    @Test
    fun `F85 E1 the 2,000 guideline next to the goal is not drawn, its label is`() {
        show(ChartTopic.STEPS)
        val steps = plot()
        show(ChartTopic.CALORIES)
        val img = plot()
        val x = emptyColumnX(img)
        val band = (0 until img.height).filter { y -> img[x, y] != steps[x, y] }
        val bandColour = img[x, band.first() + 2]
        // Inside the band (1,755–2,145 kcal, the 2,000 tick among them) only the goal line breaks the band's colour.
        val other = (band.first() + EDGE_PX..band.last() - EDGE_PX).filter { img[x, it] != bandColour }
        assertThat(other).isNotEmpty()
        assertWithMessage("$other").that(other.last() - other.first()).isAtMost(GOAL_LINE_MAX_PX)
        val goalY = (other.first() + other.last()) / 2
        assertThat(goalY.toDouble()).isWithin(TOLERANCE_PX).of((band.first() + band.last()) / 2.0)
        // The axis keeps the 2,000 label: ink right of the plot, level with the goal line.
        val ink = (goalY - LABEL_REACH_PX..goalY + LABEL_REACH_PX).sumOf { y ->
            ((img.width * AXIS_SHARE).toInt() until img.width).count { px -> img[px, y] != img.bg() }
        }
        assertThat(ink).isGreaterThan(LABEL_MIN_INK)
    }

    @Test
    fun `F85 G4 the unit sits over the axis on every topic, a different word each`() = unitsOverAxis()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F85 G4 Hebrew - the unit sits over the axis on every topic, a different word each`() = unitsOverAxis()

    private fun unitsOverAxis() {
        val tops = ChartTopic.entries.associateWith { t ->
            show(t)
            val img = plot()
            val bg = img.bg()
            // The top guideline: the first whole row of one colour across the plot's left half.
            val grid = (0 until img.height).first { y ->
                img[0, y] != bg && (0 until img.width / 2).all { img[it, y] == img[0, y] }
            }
            // Above the top tick's label (centred on that line): the axis' unit, right of the plot, nothing else.
            val xs = (img.width * AXIS_SHARE).toInt() until img.width
            val ys = 0 until grid * 2 / 5
            val crop = ys.map { y -> xs.map { img[it, y] } }
            assertWithMessage("$t: a unit over the axis").that(crop.flatten().count { it != bg })
                .isGreaterThan(LABEL_MIN_INK)
            crop
        }
        assertThat(tops.values.toSet()).hasSize(ChartTopic.entries.size) // kcal, kg, steps, g, ml, times
    }

    private companion object {
        const val TOLERANCE_PX = 4.0
        const val EDGE_PX = 2 // the band's anti-aliased top and bottom rows
        const val GOAL_LINE_MAX_PX = 7 // 1.5 dp at xxhdpi, with its anti-aliased edges
        const val LABEL_REACH_PX = 24
        const val LABEL_MIN_INK = 40
        const val AXIS_SHARE = 0.9f
        const val PLOT_SHARE = 0.86f
        const val FRAME = 32L
        const val BAND_MIN_PX = 30
    }
}
