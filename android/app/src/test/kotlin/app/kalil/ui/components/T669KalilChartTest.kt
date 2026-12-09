package app.kalil.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import app.kalil.ui.haptics.KalilHaptics
import app.kalil.ui.haptics.LocalKalilHaptics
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
 * 014 T669 `KalilChart` (FR-G01…G03, G05, G06, G08; A-12, A-31; SC-G2, SC-G3). The first cases are the Vico spike
 * (A-12): show-on-press with consumed moves and scrolling off selects a day on a tap, follows a sideways drag day by
 * day with one scrub tick per day, keeps the selection after the finger lifts, clears it on a second tap, and still
 * lets a vertical drag scroll the page.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T669KalilChartTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9) // Wednesday
    private val played = mutableListOf<Int>()
    private val haptics = KalilHaptics(sdk = 35) { played.add(it) }
    private var range by mutableStateOf(ChartRange.WEEK)

    private fun cal(back: Long, kcal: Int, state: DayStateKind? = null, entries: Int = 3) = today.minusDays(back) to
        DayInput.calories(DayTotals(today.minusDays(back), kcal, entries, entries, false, state = state), 1950.0)

    /** Logged, FASTED, PARTIAL, nothing, over target, logged, today. */
    private val week: Map<LocalDate, DayInput> = mapOf(
        cal(6, 1900),
        cal(5, 0, DayStateKind.FASTED, entries = 0),
        cal(4, 800, DayStateKind.PARTIAL),
        cal(2, 2600),
        cal(1, 1700),
        cal(0, 900),
    )

    private fun points(r: ChartRange = range) = ChartSeries.series(week, today, r)

    private fun show(
        topic: ChartTopic = ChartTopic.CALORIES,
        pts: () -> List<ChartPoint> = { points() },
        rtl: Boolean = false,
        reduce: Boolean = true,
        scroll: androidx.compose.foundation.ScrollState? = null,
        firstWeek: Boolean = false,
        restore: androidx.compose.ui.test.junit4.StateRestorationTester? = null,
    ) {
        val set: (@androidx.compose.runtime.Composable () -> Unit) -> Unit =
            restore?.let { r ->
                { content ->
                    // As on the screens (a LazyColumn item): the chart's saved state sits under a holder's key.
                    // A top-level saved MutableState trips Robolectric's Parcel shadow (BadParcelableException).
                    r.setContent {
                        androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                            .SaveableStateProvider("chart") { content() }
                    }
                }
            } ?: { content -> compose.setContent(content) }
        set {
            CompositionLocalProvider(
                LocalKalilHaptics provides haptics,
                LocalReduceMotion provides reduce,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                KalilTheme {
                    val chart = @androidx.compose.runtime.Composable {
                        KalilChart(
                            topic,
                            range,
                            pts(),
                            goal = if (topic ==
                                ChartTopic.WEIGHT
                            ) {
                                null
                            } else {
                                1950.0
                            },
                            firstWeek,
                            { range = it },
                        )
                    }
                    if (scroll != null) {
                        Column(Modifier.height(600.dp).verticalScroll(scroll)) {
                            chart()
                            Spacer(Modifier.height(1200.dp).width(10.dp))
                        }
                    } else {
                        chart()
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun ticks() = played.count { it == HapticFeedbackConstants.SEGMENT_FREQUENT_TICK }

    /** The x of day [i] of [n] inside the plot (the value axis takes the right edge). */
    private fun dayX(width: Float, i: Int, n: Int = 7): Float {
        val plot = width * PLOT_SHARE
        return plot / n * (i + 0.5f)
    }

    /**
     * One drawn frame. Robolectric draws a view only when asked; Vico finds its marker targets in the last drawn
     * frame and calls its visibility listener while drawing, as a phone does on every frame.
     */
    private fun frame() {
        compose.mainClock.advanceTimeBy(FRAME)
        compose.waitForIdle()
        compose.onNodeWithTag(PLOT_TAG).captureToImage()
    }

    /** A tap as a finger makes it: down, a frame or two, up (Vico shows its marker on a drawn frame). */
    private fun tap(i: Int, n: Int = 7) {
        val plot = compose.onNodeWithTag(PLOT_TAG)
        frame()
        plot.performTouchInput { down(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), i, n), height / 2f)) }
        frame()
        plot.performTouchInput { up() }
        frame()
    }

    private fun readout(text: String) = compose.onNodeWithText(text, substring = true, useUnmergedTree = true)

    // ---- the Vico spike (A-12) -------------------------------------------------------------------------------------

    @Test
    fun `spike - a tap selects a day and the readout shows it, the selection stays after the finger lifts`() {
        show()
        tap(0)
        readout("· 3.12").assertExists()
        assertThat(ticks()).isEqualTo(1)
    }

    @Test
    fun `spike F85 G3 - a sideways drag follows the finger day by day with one scrub tick per day`() {
        show()
        val plot = compose.onNodeWithTag(PLOT_TAG)
        frame()
        plot.performTouchInput { down(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), 1), height / 2f)) }
        frame()
        for (i in 2..5) {
            plot.performTouchInput {
                moveTo(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), i), height / 2f))
            }
            frame()
        }
        plot.performTouchInput { up() }
        frame()
        readout("· 8.12").assertExists() // day 5 = Tuesday 8.12, kept after the finger lifted
        assertThat(ticks()).isEqualTo(5) // days 1, 2, 3, 4, 5
    }

    @Test
    fun `spike - a tap on the selected day clears it, back to the summary`() {
        show()
        repeat(2) {
            tap(3)
        }
        readout("Daily average").assertExists()
    }

    @Test
    fun `spike - a vertical drag on the chart still scrolls the page`() {
        val scroll = androidx.compose.foundation.ScrollState(0)
        show(scroll = scroll)
        frame()
        compose.onNodeWithTag(PLOT_TAG).performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) }
        compose.waitForIdle()
        assertThat(scroll.value).isGreaterThan(0)
    }

    // ---- reading (FR-G05) ------------------------------------------------------------------------------------------

    @Test
    fun `G5 the readout says why a day is not in the average`() {
        show()
        val cases = mapOf(1 to "Fast", 2 to "Partial day", 3 to "Not logged", 6 to "Today, so far")
        cases.forEach { (i, words) ->
            tap(i)
            readout(words).assertExists()
        }
    }

    @Test
    fun `G5 changing the range clears the selection`() {
        show()
        tap(0)
        compose.onNodeWithText("Month").performClick()
        compose.waitForIdle()
        assertThat(range).isEqualTo(ChartRange.MONTH)
        readout("Daily average").assertExists()
    }

    @Test
    fun `BUG-168 G5 a new day shifts the window - the selection clears, it never jumps to another date`() {
        // Review L4: the selection was keyed by its index and the point count only; a day later (same 7 points) index 0
        // named 4.12 instead of 3.12 without a word.
        var day by mutableStateOf(today)
        show(pts = { ChartSeries.series(week, day, range) })
        tap(0)
        readout("· 3.12").assertExists()
        day = today.plusDays(1)
        compose.waitForIdle()
        readout("· 4.12").assertDoesNotExist()
        readout("Daily average").assertExists()
    }

    @Test
    fun `B3 no data at all - the first-week line and no plot`() {
        show(pts = { ChartSeries.series(emptyMap(), today, ChartRange.WEEK) })
        readout("After a week I'll show an average").assertExists()
        compose.onNodeWithTag(PLOT_TAG).assertDoesNotExist()
    }

    // ---- keyboard and TalkBack (FR-G06, A-31, SC-G2) ---------------------------------------------------------------

    @Test
    fun `F81_I1 keyboard in English - left is older and right newer, Home, End and Escape`() = keyboard(rtl = false)

    @Test
    fun `F81_I1 keyboard in Hebrew - left is still older (the chart is LTR)`() = keyboard(rtl = true)

    private fun keyboard(rtl: Boolean) {
        run {
            show(rtl = rtl)
            val chart = compose.onNodeWithTag(CHART_TAG)
            chart.requestFocus()
            chart.performKeyInput { pressKey(Key.DirectionLeft) } // nothing selected → the newest day
            compose.waitForIdle()
            assertThat(state()).contains("Today, so far")
            chart.performKeyInput { pressKey(Key.DirectionLeft) }
            compose.waitForIdle()
            assertThat(state()).contains("8.12")
            chart.performKeyInput { pressKey(Key.DirectionRight) }
            compose.waitForIdle()
            assertThat(state()).contains("Today, so far")
            chart.performKeyInput { pressKey(Key.MoveHome) }
            compose.waitForIdle()
            assertThat(state()).contains("3.12")
            chart.performKeyInput { pressKey(Key.MoveEnd) }
            compose.waitForIdle()
            assertThat(state()).contains("9.12")
            chart.performKeyInput { pressKey(Key.Escape) }
            compose.waitForIdle()
            assertThat(state()).isNull()
        }
    }

    private fun state(): String? =
        compose.onNodeWithTag(CHART_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun `F81_I1 SC-G2 TalkBack - a summary, and previous and next day actions`() {
        show()
        val node = compose.onNodeWithTag(CHART_TAG).fetchSemanticsNode()
        val description = node.config[SemanticsProperties.ContentDescription].single()
        assertThat(description).contains("Calories")
        assertThat(description).contains("the last 7 days")
        assertThat(description).contains("Target 1,950")
        val actions = node.config[SemanticsActions.CustomActions].map { it.label }
        assertThat(actions).containsExactly("Previous day", "Next day").inOrder()
        compose.runOnIdle { node.config[SemanticsActions.CustomActions].first().action() }
        compose.waitForIdle()
        assertThat(state()).contains("Today, so far")
    }

    // ---- marks (SC-G3) ---------------------------------------------------------------------------------------------

    @Test
    fun `F81_B1 SC-G3 no 0 bar for an unlogged day, FASTED is a 0 cap, over target is the same mark`() {
        val p = points()
        val marks = chartMarks(p, ChartTopic.CALORIES)
        assertThat(p[3].kind).isEqualTo(ChartDayKind.EMPTY)
        assertThat(marks[3]).isEqualTo(ChartMark.DOT)
        assertThat(p[1].value).isEqualTo(0.0)
        assertThat(marks[1]).isEqualTo(ChartMark.CAP)
        assertThat(p[4].value!!).isGreaterThan(p[4].target!!)
        assertThat(marks[4]).isEqualTo(marks[0]) // over and under target: one mark, one colour
        assertThat(marks[2]).isEqualTo(ChartMark.BAR_SOFT)
        assertThat(marks[6]).isEqualTo(ChartMark.BAR_SOFT)
    }

    @Test
    fun `F81_B1 SC-G3 pixels - the over-target bar is the same colour as the others, the unlogged day has no bar`() {
        show(reduce = true)
        val img = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()
        val n = 7

        fun columnColor(i: Int): Color? {
            val x = (img.width * PLOT_SHARE / n * (i + 0.5f)).toInt()
            // A bar's colour near the base (just above the axis band).
            return (img.height - 1 downTo 0).asSequence().map { img[x, it] }
                .firstOrNull { it.alpha > 0.9f && it.red > 0.55f && it.blue < 0.4f && it.green < 0.6f }
        }
        val under = columnColor(0)
        val over = columnColor(4)
        assertThat(under).isNotNull()
        assertThat(over).isEqualTo(under)
        assertThat(columnColor(3)).isNull()
    }

    @Test
    fun `F81_B2 R-02 a falling weight draws a falling line in Hebrew`() = fallingLine(rtl = true)

    @Test
    fun `F81_B2 R-02 a falling weight draws a falling line in English`() = fallingLine(rtl = false)

    private fun fallingLine(rtl: Boolean) {
        val trend = (0L..29L).associate { today.minusDays(it) to 90.0 + it * 0.1 }
        val pts = ChartSeries.weight(emptyMap(), trend, today, ChartRange.MONTH)
        run {
            range = ChartRange.MONTH
            show(topic = ChartTopic.WEIGHT, pts = { pts }, rtl = rtl)
            val img = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()

            fun lineY(xShare: Float): Int {
                val x = (img.width * PLOT_SHARE * xShare).toInt()
                return (0 until img.height).first { y ->
                    img[x, y].let { it.green > it.red + 0.15f && it.alpha > 0.9f }
                }
            }
            val left = lineY(0.08f)
            val right = lineY(0.92f)
            assertThat(right).isGreaterThan(left) // lower on screen = a smaller weight, on the right
        }
    }

    @Test
    fun `T703 FR-D07 a tap, a scrub and clearing the selection build no new model`() {
        show()
        frame()
        val built = modelBuilds
        tap(2)
        val plot = compose.onNodeWithTag(PLOT_TAG)
        plot.performTouchInput { down(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), 1), height / 2f)) }
        frame()
        for (i in 2..5) {
            plot.performTouchInput {
                moveTo(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), i), height / 2f))
            }
            frame()
        }
        plot.performTouchInput { up() }
        frame()
        tap(5) // clears it
        readout("Daily average").assertExists()
        assertThat(modelBuilds).isEqualTo(built)
    }

    @Test
    fun `F84_G1 G8 F85 R1 reduce motion - the plot is drawn whole on the first frame`() {
        compose.mainClock.autoAdvance = false
        show(reduce = true)
        val first = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()
        compose.mainClock.advanceTimeBy(1_000)
        val later = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()
        assertThat(
            (0 until first.width step 7).all { x ->
                (0 until first.height step 7).all { y ->
                    first[x, y] ==
                        later[x, y]
                }
            },
        )
            .isTrue()
    }

    @Test
    fun `BUG-162 FR-G08 a saved value does not re-grow the other bars from the base`() {
        // Review M2: a new value (a cup, a sync, a meal elsewhere) made a new list → the grow restarted at 0.
        var data by mutableStateOf(week)
        compose.mainClock.autoAdvance = false
        show(reduce = false, pts = { ChartSeries.series(data, today, range) })
        compose.mainClock.advanceTimeBy(2_000) // the entrance is over
        val before = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()
        val x = (before.width * PLOT_SHARE / 7 * 0.5f).toInt() // the first day's bar, untouched by the save
        val column = { img: androidx.compose.ui.graphics.PixelMap -> (0 until img.height).map { img[x, it] } }
        data = week + cal(0, 1200) // only today's bar changes
        // Every frame of the next 600 ms draws the first bar whole, as before the save.
        repeat(600 / FRAME.toInt()) { f ->
            compose.mainClock.advanceTimeBy(FRAME)
            val now = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()
            assertWithMessage("frame $f").that(column(now)).isEqualTo(column(before))
        }
    }

    private fun plotImage() = compose.onNodeWithTag(PLOT_TAG).captureToImage().toPixelMap()

    /** The rows of column [x] in [colour] (a bar, top to base). */
    private fun androidx.compose.ui.graphics.PixelMap.rowsOf(x: Int, colour: Color) =
        (0 until height).filter { this[x, it] == colour }

    /** The most frequent colour in column [x]: the bar's own, where a tall bar stands. */
    private fun androidx.compose.ui.graphics.PixelMap.modeAt(x: Int): Color =
        (0 until height).groupingBy { this[x, it] }.eachCount().maxBy { it.value }.key

    @Test
    fun `F90 I1 a configuration change mid-grow - the chart ends in its whole, grown state`() {
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        compose.mainClock.autoAdvance = false
        show(reduce = false, restore = restore)
        compose.mainClock.advanceTimeBy(FRAME * 3)
        val mid = plotImage()
        restore.emulateSavedInstanceStateRestore() // a rotation while the bars are still growing
        compose.mainClock.advanceTimeBy(2_000)
        val end = plotImage()
        val x0 = dayX(end.width.toFloat(), 0).toInt()
        val x5 = dayX(end.width.toFloat(), 5).toInt()
        val accent = end.modeAt(x0)
        assertThat(mid.rowsOf(x0, accent).size).isLessThan(end.rowsOf(x0, accent).size) // it was mid-grow
        // The end state: day 5 (1,700) against day 0 (1,900), as a chart that never rotated draws them.
        val ratio = end.rowsOf(x5, accent).size.toDouble() / end.rowsOf(x0, accent).size
        assertThat(ratio).isWithin(RATIO_TOLERANCE).of(1700.0 / 1900.0)
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(plotImage().rowsOf(x0, accent)).isEqualTo(end.rowsOf(x0, accent)) // and it stays there
    }

    @Test
    fun `F85 I1 a new value during the grow - the chart ends in the new state, then one model per change`() {
        var data by mutableStateOf(week)
        compose.mainClock.autoAdvance = false
        show(reduce = false, pts = { ChartSeries.series(data, today, range) })
        compose.mainClock.advanceTimeBy(FRAME * 3)
        val mid = plotImage()
        data = week + cal(1, 1200) // day 5: 1,700 → 1,200, while the bars are still growing
        compose.mainClock.advanceTimeBy(2_000)
        val end = plotImage()
        val x0 = dayX(end.width.toFloat(), 0).toInt()
        val x5 = dayX(end.width.toFloat(), 5).toInt()
        val accent = end.modeAt(x0)
        // The grow was under way when the value changed: the first bar was shorter then.
        assertThat(mid.rowsOf(x0, accent).size).isLessThan(end.rowsOf(x0, accent).size)
        // It ends in the new state: day 5 stands at 1,200 / 1,900 of day 0 (1,900 kcal).
        val ratio = end.rowsOf(x5, accent).size.toDouble() / end.rowsOf(x0, accent).size
        assertThat(ratio).isWithin(RATIO_TOLERANCE).of(1200.0 / 1900.0)
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(plotImage().rowsOf(x5, accent)).isEqualTo(end.rowsOf(x5, accent)) // and stays there
        // Grown, a change builds the model once — not once per frame.
        val built = modelBuilds
        data = week + cal(1, 1500)
        repeat(600 / FRAME.toInt()) {
            compose.mainClock.advanceTimeBy(FRAME)
            plotImage()
        }
        assertThat(modelBuilds - built).isEqualTo(1)
    }

    @Test
    fun `F85 G3 a tap on a bar draws the crosshair, dims the other bars to 30 percent and plays one tick`() {
        show()
        frame()
        val before = plotImage()
        tap(4) // 2,600 kcal
        val after = plotImage()
        assertThat(ticks()).isEqualTo(1)
        val x0 = dayX(before.width.toFloat(), 0).toInt()
        val accent = before.modeAt(x0)
        val bar0 = before.rowsOf(x0, accent)
        val y = bar0[bar0.size * 3 / 4] // low in day 0's bar, under the band
        val bg = before[x0, 2]
        val dimmed = after[x0, y]

        fun blend(c: Color.() -> Float) = bg.c() + (accent.c() - bg.c()) * DIM
        assertThat(dimmed.red).isWithin(COLOUR_TOLERANCE).of(blend { red })
        assertThat(dimmed.green).isWithin(COLOUR_TOLERANCE).of(blend { green })
        assertThat(dimmed.blue).isWithin(COLOUR_TOLERANCE).of(blend { blue })
        // The selected bar keeps its whole colour.
        val x4 = dayX(before.width.toFloat(), 4).toInt()
        assertThat(after[x4, y]).isEqualTo(before[x4, y])
        // The crosshair: a vertical line in day 4's slot, over the empty plot above its bar.
        val top4 = before.rowsOf(x4, before.modeAt(x4)).first()
        val above = (top4 - CROSSHAIR_ROWS - 4) until top4 - 4
        val slot = (before.width * PLOT_SHARE / 7).toInt()
        assertThat((slot * 4 until slot * 5).any { x -> above.all { after[x, it] != before[x, it] } }).isTrue()
    }

    @Test
    fun `F86 B1 on the card a pinch zooms nothing, a sideways drag still scrubs`() {
        show()
        frame()
        compose.onNodeWithTag(CHART_TAG).performTouchInput {
            val y = height / 2f
            pinch(
                androidx.compose.ui.geometry.Offset(width * 0.6f, y),
                androidx.compose.ui.geometry.Offset(width * 0.2f, y),
                androidx.compose.ui.geometry.Offset(width * 0.7f, y),
                androidx.compose.ui.geometry.Offset(width * 0.98f, y),
                400L,
            )
        }
        frame()
        val node = compose.onNodeWithTag(CHART_TAG).fetchSemanticsNode().config
        assertThat(node.getOrNull(SemanticsProperties.StateDescription).orEmpty()).doesNotContain("Zoomed in")
        assertThat(node[SemanticsActions.CustomActions].map { it.label }).doesNotContain("All")
        assertThat(compose.onAllNodesWithTag(ALL_TAG).fetchSemanticsNodes()).isEmpty()
        // The 1.9.5 scrub: day by day, one tick per new day.
        val plot = compose.onNodeWithTag(PLOT_TAG)
        plot.performTouchInput { down(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), 1), height / 2f)) }
        frame()
        val ticksAtStart = ticks()
        for (i in 2..5) {
            plot.performTouchInput {
                moveTo(androidx.compose.ui.geometry.Offset(dayX(width.toFloat(), i), height / 2f))
            }
            frame()
        }
        plot.performTouchInput { up() }
        frame()
        readout("· 8.12").assertExists()
        assertThat(ticks() - ticksAtStart).isEqualTo(4) // days 2, 3, 4, 5
    }

    @Test
    fun `BUG-163 FR-G02 weight on a year - one label on the 1st of every 2nd month, this month included`() {
        // Review M3: weight plots ~365 days; a label every 2nd day repeated „ינו׳ ינו׳ פבר׳…“ at arbitrary days.
        val trend = (0L..400L).associate { today.minusDays(it) to 90.0 }
        val pts = ChartSeries.weight(emptyMap(), trend, today, ChartRange.YEAR)
        val at = dailyLabelIndices(pts, ChartRange.YEAR)!!
        val days = at.map { pts[it].start }
        assertThat(days.all { it.dayOfMonth == 1 }).isTrue()
        assertThat(days.map { java.time.YearMonth.from(it) }).containsExactlyElementsIn(
            (10 downTo 0 step 2).map { java.time.YearMonth.from(today).minusMonths(it.toLong()) },
        ).inOrder()
    }

    @Test
    fun `BUG-163 FR-G02 weight on 3 months - the first day of every 3rd rolling week, as the bars are labelled`() {
        val trend = (0L..100L).associate { today.minusDays(it) to 90.0 }
        val pts = ChartSeries.weight(emptyMap(), trend, today, ChartRange.QUARTER)
        val bars = ChartSeries.series(emptyMap(), today, ChartRange.QUARTER)
        val at = dailyLabelIndices(pts, ChartRange.QUARTER)!!
        // The bars label buckets 3, 6, 9 and 12 (bucket 0 sits on the edge); the daily line labels their first days.
        assertThat(at.map { pts[it].start }).containsExactlyElementsIn(listOf(3, 6, 9, 12).map { bars[it].start })
            .inOrder()
        // Bars, weeks and months: the placer keeps its step (no daily labels).
        assertThat(dailyLabelIndices(bars, ChartRange.QUARTER)).isNull()
        assertThat(dailyLabelIndices(pts.takeLast(30), ChartRange.MONTH)).isNull()
    }

    @Test
    fun `G8 the stagger grows left to right and ends whole`() {
        assertThat(stagger(0.5f, 0, 7)).isGreaterThan(stagger(0.5f, 6, 7))
        assertThat((0 until 7).map { stagger(1f, it, 7) }.toSet()).containsExactly(1.0)
        assertThat(stagger(0f, 0, 7)).isEqualTo(0.0)
    }

    /** BUG-140: a 0.25 kg step drew 90.25 as „90.2“ and 90.75 as „90.8“ — an axis label never rounds its tick. */
    @Test
    fun `BUG-140 axis labels show every tick exactly`() {
        val ticks = listOf(90.0, 90.25, 90.5, 90.75)
        assertThat(ticks.map { axisNumber(it, ticks, java.util.Locale.US) })
            .containsExactly("90", "90.25", "90.5", "90.75").inOrder()
        val tenths = listOf(91.0, 91.5, 92.0)
        assertThat(
            tenths.map {
                axisNumber(it, tenths, java.util.Locale.US)
            },
        ).containsExactly("91", "91.5", "92").inOrder()
        val kcal = listOf(0.0, 1000.0, 2000.0, 3000.0)
        assertThat(axisNumber(2000.0, kcal, java.util.Locale.US)).isEqualTo("2,000")
    }

    private companion object {
        /** The plot's share of the host width (the value axis sits on the right). */
        const val PLOT_SHARE = 0.86f
        const val FRAME = 32L
        const val DIM = 0.3f
        const val COLOUR_TOLERANCE = 0.02f
        const val RATIO_TOLERANCE = 0.03
        const val CROSSHAIR_ROWS = 20
    }
}
