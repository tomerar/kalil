package app.kalil.ui.progress

import android.view.HapticFeedbackConstants
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.chart.DayMacros
import app.kalil.core.history.DayTotals
import app.kalil.ui.components.ALL_TAG
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.components.PLOT_TAG
import app.kalil.ui.components.modelBuilds
import app.kalil.ui.components.shortDate
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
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
 * 015 T707 (FR-D10, FR-D12, FR-D13, A-7, A-8, A-22, A-40, A-56): the full view's zoom. A pinch at the right edge
 * zooms to 7 days ending today (R-02); zoomed, a sideways drag pans by whole days (finger right = older, in both
 * languages), a long-press then drag scrubs, a tap selects, a vertical drag pans nothing. „All“, the TalkBack action
 * and a range change return to fit; WEEK never zooms; the readout keeps the whole range. No double-tap (A-56).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T707ZoomTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val calories: Map<LocalDate, DayInput> = (0 until 60).associate { back ->
        val day = today.minusDays(back.toLong())
        day to DayInput.calories(DayTotals(day, 1500 + (back * 137) % 900, 3, 3, false), 1950.0)
    }
    private val data = ChartFullData(
        loading = false,
        today = today,
        days = calories,
        macros = calories.keys.associateWith { DayMacros(100.0, 200.0, 60.0) },
    )
    private val played = mutableListOf<Int>()
    private val haptics = KalilHaptics(sdk = 35) { played.add(it) }
    private var dispatcher: OnBackPressedDispatcher? = null
    private var measurer: TextMeasurer? = null
    private var axisStyle: TextStyle? = null
    private var density: androidx.compose.ui.unit.Density? = null

    @Suppress("LongParameterList")
    private fun show(
        range: ChartRange = ChartRange.MONTH,
        section: String? = null,
        topic: ChartTopic = ChartTopic.CALORIES,
        d: ChartFullData = data,
        weight: ProgressUiState = ProgressUiState(loading = false, today = today),
        onBack: (suspend () -> Unit)? = null,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true, LocalKalilHaptics provides haptics) {
                KalilTheme {
                    dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                    measurer = rememberTextMeasurer()
                    axisStyle = KalilTheme.type.axis
                    density = LocalDensity.current
                    // The navigation's predictive back, as the NavHost hands it the gesture (F86 I2).
                    if (onBack != null) PredictiveBackHandler { progress -> progress.collect {}.also { onBack() } }
                    ChartFullScreen(
                        topic,
                        range,
                        section,
                        d,
                        weight,
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        drawn()
    }

    private val chart get() = compose.onNodeWithTag(CHART_TAG)

    /**
     * Robolectric draws only for a capture; a phone always draws before the next touch. The gestures read the slots
     * where Vico last drew them, so every change is drawn before the next gesture.
     */
    private fun drawn() {
        if (compose.onAllNodesWithTag(CHART_TAG).fetchSemanticsNodes().isNotEmpty()) chart.captureToImage()
    }

    private fun state(): String =
        chart.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun zoomed(): Boolean = compose.onAllNodesWithTag(ALL_TAG).fetchSemanticsNodes().isNotEmpty()

    private fun count(constant: Int) = played.count { it == constant }

    private fun panTicks() = count(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)

    private fun limitTicks() = count(HapticFeedbackConstants.SEGMENT_TICK)

    /** The plot is the left ~86 % of the node (the value axis on the right); slot [i] of [count]. */
    private fun TouchInjectionScope.slotX(i: Int, count: Int) = width * PLOT_SHARE * (i + HALF) / count

    /** Two fingers over the value axis (right of the last day) spread far apart: the most zoom, ending today. */
    private fun pinchIn() {
        chart.performTouchInput {
            val y = height / 2f
            pinch(
                Offset(width * 0.92f, y),
                Offset(width * 0.92f - SPREAD, y),
                Offset(width * 0.98f, y),
                Offset(width * 0.98f + SPREAD, y),
                PINCH_MS,
            )
        }
        compose.waitForIdle()
        drawn()
    }

    private fun tapSlot(i: Int) {
        chart.performTouchInput { click(Offset(slotX(i, MAX_DAYS), height / 2f)) }
        compose.waitForIdle()
    }

    /** At fit Vico takes the tap; it finds its targets in the last drawn frame (see T669KalilChartTest). */
    private fun tapAtFit(i: Float, count: Int) {
        chart.performTouchInput { down(Offset(width * PLOT_SHARE * i / count, height / 2f)) }
        compose.mainClock.advanceTimeBy(FRAME)
        drawn()
        chart.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(FRAME)
        compose.waitForIdle()
        drawn()
    }

    /** A one-finger sideways drag by [slots] slot widths (positive = to the right). */
    private fun drag(slots: Float) {
        chart.performTouchInput {
            val from = Offset(width * 0.4f, height / 2f)
            swipe(from, from + Offset(width * PLOT_SHARE / MAX_DAYS * slots, 0f), DRAG_MS)
        }
        compose.waitForIdle()
        drawn()
    }

    private fun plot(): PixelMap = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()

    private fun fitOpens(todayWord: String) {
        show()
        assertThat(zoomed()).isFalse()
        assertThat(state()).isEmpty() // no „zoomed in“, no day
        tapAtFit(MONTH_DAYS - LAST_SLOT_INSET, MONTH_DAYS)
        assertThat(state()).contains(todayWord) // R-02: today in the right-most slot
        tapAtFit(HALF, MONTH_DAYS)
        assertThat(state()).contains("8.11") // the month's first day in the left-most: every day fits
        assertThat(zoomed()).isFalse()
    }

    @Test
    fun `F86 G1 a full view opens at fit, today at the right edge`() = fitOpens("Today")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F86 G1 Hebrew - a full view opens at fit, today at the right edge`() = fitOpens("היום")

    @Test
    fun `F86 G2 a pinch shows „All“ and refits the axis to the visible days, „All“ returns to fit`() {
        // Steps: 20,000 a day until a week ago, 3,000 since — fit, the axis reaches 20,000; zoomed, only 3,000.
        val steps = (0 until 60).associate { back ->
            today.minusDays(back.toLong()) to DayInput.measured(if (back < MAX_DAYS) 3000.0 else 20_000.0, null)
        }
        show(topic = ChartTopic.STEPS, d = ChartFullData(loading = false, today = today, days = steps))
        val fit = plot()
        val fitRows = yesterdayBar(fit)
        assertThat(fitRows).isGreaterThan(0)
        pinchIn()
        assertThat(zoomed()).isTrue()
        compose.onNodeWithText("All").assertIsDisplayed()
        val zoomRows = yesterdayBar(plot())
        assertThat(zoomRows).isGreaterThan(fitRows * REFIT_GROWTH) // the axis now ends near 3,000, not 20,000
        compose.onNodeWithTag(ALL_TAG).performClick()
        compose.waitForIdle()
        drawn()
        assertThat(zoomed()).isFalse()
        assertThat(yesterdayBar(plot())).isEqualTo(fitRows)
    }

    /** The time axis' base line: from the bottom up, the first row of one colour across the plot's left half. */
    private fun PixelMap.baseLine(): Int = (height - 1 downTo 0).first { y ->
        this[0, y] != this[1, 1] && (0 until width / 2).all { this[it, y] == this[0, y] }
    }

    /**
     * The height in px of yesterday's bar: the bars stand on the base line, today's (softer, still counting) last.
     * Found from the pixels, as the value axis' width moves the slots.
     */
    private fun yesterdayBar(img: PixelMap): Int {
        val bg = img[1, 1]
        val base = img.baseLine()
        val y = base - 3
        val plotRight = (0 until img.width).first { img[it, base] != img[0, base] } // the value axis starts here
        val bars = mutableListOf<IntRange>()
        (0 until plotRight).filter { img[it, y] != bg }.forEach { x ->
            val last = bars.lastOrNull()
            if (last != null && x == last.last + 1) bars[bars.lastIndex] = last.first..x else bars.add(x..x)
        }
        val x = bars[bars.size - 2].let { (it.first + it.last) / 2 }
        val colour = img[x, y]
        return (0..y).count { img[x, it] == colour }
    }

    @Test
    fun `F86 E1 a pinch at the right edge - 7 days ending today, one tick at the limit, the readout keeps the month`() {
        show()
        assertThat(zoomed()).isFalse()
        val summary = chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        pinchIn()
        assertThat(zoomed()).isTrue()
        assertThat(state()).contains("Zoomed in")
        assertThat(limitTicks()).isEqualTo(1) // one SEGMENT_TICK at the 7-day limit
        pinchIn() // past the limit: no more zoom, no more ticks
        assertThat(limitTicks()).isEqualTo(1)
        // A-40: the summary (the month's average and target) is the whole range's, zoomed or not.
        assertThat(chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]).isEqualTo(summary)
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("Today") // R-02: today on the right
        tapSlot(0)
        assertThat(state()).contains("1.12") // 7 days on screen: 1.12 … 7.12
    }

    @Test
    fun `F86 G3 zoomed - a drag to the right goes back in time by whole days, a tick each, never past today`() {
        show()
        pinchIn()
        val before = panTicks()
        drag(3.4f)
        assertThat(panTicks() - before).isEqualTo(3) // one tick per day
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("4.12") // three days older
        val back = panTicks()
        drag(-20f)
        assertThat(panTicks() - back).isEqualTo(3) // the three days back to today, and no tick past it
        tapSlot(MAX_DAYS - 2)
        assertThat(state()).contains("6.12") // back at today, and no further
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F86 Hebrew - the same direction (time runs left to right), the chip and the state in Hebrew`() {
        show()
        pinchIn()
        assertThat(state()).contains("בתצוגה מוגדלת")
        compose.onNodeWithText("הכל").assertExists()
        drag(3.4f)
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("4.12")
    }

    @Test
    fun `F86 G3 zoomed - a vertical drag pans nothing, a long-press then drag scrubs with a tick per day`() {
        show()
        pinchIn()
        chart.performTouchInput {
            val from = Offset(slotX(3, MAX_DAYS), height * 0.3f)
            swipe(from, from + Offset(0f, height * 0.5f), DRAG_MS)
        }
        tapSlot(MAX_DAYS - 2)
        assertThat(state()).contains("6.12")
        val before = panTicks()
        chart.performTouchInput {
            down(Offset(slotX(1, MAX_DAYS), height / 2f))
            advanceEventTime(LONG_PRESS_MS)
            moveTo(Offset(slotX(2, MAX_DAYS), height / 2f))
            moveTo(Offset(slotX(3, MAX_DAYS), height / 2f))
            up()
        }
        compose.waitForIdle()
        assertThat(state()).contains("4.12") // slot 3 of 1.12…7.12
        assertThat(panTicks() - before).isEqualTo(3) // 2.12, 3.12, 4.12
    }

    @Test
    fun `F86 zoomed - a tap selects, a tap on the selected day clears it, a pan builds the model once per day`() {
        show()
        pinchIn()
        tapSlot(2)
        assertThat(state()).contains("3.12")
        tapSlot(2)
        assertThat(state()).doesNotContain("3.12")
        val before = modelBuilds
        drag(1.4f)
        assertThat(modelBuilds - before).isAtMost(1)
    }

    @Test
    fun `F86 M1 All, the TalkBack action and a range change return to fit`() {
        show()
        pinchIn()
        compose.onNodeWithTag(ALL_TAG).performClick()
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()

        pinchIn()
        val reset = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "All" }
        compose.runOnUiThread { reset.action() }
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()
        assertThat(state()).doesNotContain("Zoomed in")

        pinchIn()
        compose.onNodeWithText("3 months").performClick()
        compose.onNodeWithText("Month").performClick()
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()
    }

    @Test
    fun `F90 G2 A-14 section TABLE opens at „All the data“, found by its key`() {
        show(section = app.kalil.ui.navigation.ChartFullDest.TABLE)
        compose.onNodeWithText("All the data").assertIsDisplayed()
        assertThat(compose.onAllNodesWithTag(CHART_TAG).fetchSemanticsNodes()).isEmpty() // scrolled past the chart
    }

    @Test
    fun `F90 M1 TalkBack while zoomed - the day actions move the selection, the state still says zoomed`() {
        show()
        pinchIn()
        assertThat(zoomed()).isTrue()

        fun act(label: String) {
            val action = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
            compose.runOnUiThread { action.action() }
            compose.waitForIdle()
        }
        act("Previous day") // nothing selected: the newest day
        assertThat(state()).contains("Zoomed in")
        assertThat(state()).contains("Today")
        repeat(2) { act("Previous day") }
        assertThat(state()).contains("Zoomed in")
        assertThat(state()).contains("5.12")
        act("Next day")
        assertThat(state()).contains("Zoomed in")
        assertThat(state()).contains("6.12")
        assertThat(zoomed()).isTrue()
    }

    @Test
    fun `F86 A-7 a week never zooms`() {
        show(ChartRange.WEEK)
        pinchIn()
        assertThat(zoomed()).isFalse()
        assertThat(chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label })
            .doesNotContain("All")
    }

    @Test
    fun `F86 I2 predictive back half-way, then cancelled, while zoomed - the full view is intact`() {
        var left = false
        show(onBack = { left = true })
        pinchIn()
        tapSlot(2)
        val before = state()
        assertThat(before).contains("Zoomed in")
        assertThat(before).contains("3.12")
        val back = checkNotNull(dispatcher)
        compose.runOnUiThread {
            back.dispatchOnBackStarted(BackEventCompat(0f, EDGE_Y, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(HALF_WAY_X, EDGE_Y, HALF, BackEventCompat.EDGE_LEFT))
        }
        compose.waitForIdle()
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        compose.waitForIdle()
        drawn()
        assertThat(left).isFalse()
        assertThat(zoomed()).isTrue()
        assertThat(state()).isEqualTo(before) // the same zoom and the same day
        chart.assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F86 E2 weight YEAR zoomed to one week - the time labels do not overlap at 200 percent`() {
        val days = 400
        val weight = ProgressUiState(
            loading = false,
            trend = (0 until days).map { 95.0 - it * 0.01 },
            weighIns = (0 until days).filter { it % 3 == 0 }.map { it to 95.1 - it * 0.01 },
            firstDay = today.minusDays(days - 1L),
            today = today,
        )
        show(ChartRange.YEAR, topic = ChartTopic.WEIGHT, weight = weight)
        pinchIn()
        assertThat(zoomed()).isTrue()
        val img = plot()
        val bg = img[1, 1]
        val baseY = img.baseLine()
        val plotRight = (0 until img.width).first { img[it, baseY] != img[0, baseY] }
        // Ink columns under the base line, left of the value axis, merged across glyph gaps into labels.
        val inkCols = (0 until plotRight).filter { x -> (baseY + 2 until img.height).any { img[x, it] != bg } }
        val labels = mutableListOf<IntRange>()
        inkCols.forEach { x ->
            val last = labels.lastOrNull()
            if (last != null && x - last.last <= GLYPH_GAP_PX) {
                labels[labels.lastIndex] = last.first..x
            } else {
                labels.add(x..x)
            }
        }
        // The widest label this window can draw, measured at this font scale.
        val week = (0L until MAX_DAYS).map { shortDate(today.minusDays(it)) } + "Today"
        val style = checkNotNull(axisStyle)
        val m = checkNotNull(measurer)
        val d = checkNotNull(density)
        val widest = week.maxOf { m.measure(it, style, density = d).size.width }
        // Whole labels (not cut by the plot's edges): each one alone, never two run together.
        val whole = labels.filter { it.first > 0 && it.last < plotRight - 1 }
        assertThat(whole.size).isAtLeast(2)
        whole.forEach { assertThat(it.last - it.first + 1).isAtMost(widest + WIDTH_SLACK_PX) }
    }

    private companion object {
        const val PLOT_SHARE = 0.86f
        const val HALF = 0.5f
        const val MAX_DAYS = 7
        const val MONTH_DAYS = 30
        const val SPREAD = 400f
        const val PINCH_MS = 400L
        const val DRAG_MS = 400L
        const val LONG_PRESS_MS = 800L
        const val LAST_SLOT_INSET = 0.2f // well inside the last slot, whatever the value axis' width
        const val FRAME = 32L
        const val REFIT_GROWTH = 4
        const val EDGE_Y = 800f
        const val HALF_WAY_X = 200f
        const val GLYPH_GAP_PX = 20 // wider than a gap inside a label at 200 % (~14 px), under LABEL_GAP (24 px)
        const val WIDTH_SLACK_PX = 6
    }
}
