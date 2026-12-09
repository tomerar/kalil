package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.navigation.compose.composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.ui.components.KalilChartPair
import app.kalil.ui.components.PAIR_TAG
import app.kalil.ui.components.PLOT_TAG
import app.kalil.ui.components.hasTodayRing
import app.kalil.ui.components.hasWeighInDots
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 015 T714 (FR-D33; qa F89 G1, B1): „קלוריות ומשקל יחד“ in both full views — one readout for the range, one selection
 * for both plots (the day's calories and trend in one line), the section stays with no weigh-ins. BUG-206: an empty
 * weigh-in or today series draws no dot.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T714PairTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val calories = (0L until 60L).associate { b ->
        val d = today.minusDays(b)
        d to DayInput.calories(DayTotals(d, 1800 + (b % 3).toInt() * 20, 3, 3, false), 1950.0)
    }
    private val weight = ProgressUiState(
        loading = false,
        trend = (0 until 60).map { 92.0 - it * 0.04 },
        weighIns = (0 until 60 step 3).map { it to 92.1 - it * 0.04 },
        firstDay = today.minusDays(59),
        today = today,
    )

    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun texts(): List<String> = compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } }

    private fun pair(range: ChartRange, w: ProgressUiState = weight) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    val cal = ChartSeries.series(calories, today, range)
                    KalilChartPair(range, cal, ChartSeries.weightAt(cal, w.weightPoints(range)), 1950.0, null, {})
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `F89 G1 the range readout - average kcal and the trend change`() {
        pair(ChartRange.WEEK)
        assertThat(texts()).contains("Average 1,820 kcal · trend change −0.2 kg")
        assertThat(compose.onAllNodesWithTag(PLOT_TAG).fetchSemanticsNodes()).hasSize(2)
    }

    @Test
    fun `F89 G1 one selection for both plots - the day's calories and trend in one line`() {
        pair(ChartRange.WEEK)
        val prev = compose.onNodeWithTag(PAIR_TAG).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { prev.first().action() } // the newest day: today
        compose.waitForIdle()
        val line = texts().single { "kcal · trend" in it }
        assertThat(line).isEqualTo("Mon · 7.12 · 1,800 kcal · trend 89.6 kg")
        compose.runOnIdle { prev.first().action() } // the day before
        compose.waitForIdle()
        assertThat(texts().single { "kcal · trend" in it }).isEqualTo("Sun · 6.12 · 1,820 kcal · trend 89.7 kg")
    }

    @Test
    fun `F89 B1 no weigh-ins - the section stays, the trend reads a dash`() {
        pair(ChartRange.MONTH, ProgressUiState(loading = false, today = today))
        assertThat(texts().single { it.startsWith("Average") }).endsWith("kcal · trend change — kg")
        assertThat(compose.onAllNodesWithTag(PLOT_TAG).fetchSemanticsNodes()).hasSize(2)
    }

    @Test
    fun `FR-D33 the section in the Calories full view`() = inFullView(ChartTopic.CALORIES)

    @Test
    fun `FR-D33 the section in the Weight full view, from the pair's own calories`() = inFullView(ChartTopic.WEIGHT)

    private fun inFullView(topic: ChartTopic) {
        run {
            val data = ChartFullData(loading = false, today = today, days = calories, topic = ChartTopic.CALORIES)
            compose.setContent {
                KalilTheme {
                    ChartFullScreen(
                        topic,
                        ChartRange.MONTH,
                        null,
                        if (topic == ChartTopic.WEIGHT) ChartFullData(loading = false, today = today) else data,
                        weight,
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                        pairData = data.takeIf { topic == ChartTopic.WEIGHT },
                    )
                }
            }
            compose.waitForIdle()
            compose.onNodeWithTag(FULL_TAG).performScrollToKey(PAIR_KEY)
            compose.waitForIdle()
            assertThat(texts()).contains("Calories and weight together")
        }
    }

    @Test
    fun `F89 E1 a day with a weigh-in but no food - a dash for calories in the readout`() {
        val noFoodYesterday = calories - today.minusDays(1)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    val cal = ChartSeries.series(noFoodYesterday, today, ChartRange.WEEK)
                    val kg = ChartSeries.weightAt(cal, weight.weightPoints(ChartRange.WEEK))
                    KalilChartPair(ChartRange.WEEK, cal, kg, 1950.0, null, {})
                }
            }
        }
        compose.waitForIdle()
        val prev = compose.onNodeWithTag(PAIR_TAG).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        repeat(2) {
            // today, then yesterday
            compose.runOnIdle { prev.first().action() }
            compose.waitForIdle()
        }
        assertThat(texts().single { "kcal · trend" in it }).isEqualTo("Sun · 6.12 · — kcal · trend 89.7 kg")
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `F89 E2 Hebrew at 200 percent - the readout wraps, never splitting a number from its unit`() {
        pair(ChartRange.WEEK)

        fun readoutLines(): List<String> {
            val node = compose.onAllNodesWithText("קק״ל", substring = true).fetchSemanticsNodes()
                .first { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { "·" in it.text } }
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            val all = layout.layoutInput.text.text
            return (0 until layout.lineCount).map {
                plain(all.substring(layout.getLineStart(it), layout.getLineEnd(it))).trim()
            }
        }
        val prev = compose.onNodeWithTag(PAIR_TAG).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        // The range readout, then a selected day's.
        listOf(false, true).forEach { select ->
            if (select) {
                compose.runOnIdle { prev.first().action() }
                compose.waitForIdle()
            }
            val lines = readoutLines()
            assertWithMessage("$lines").that(lines.size).isAtLeast(2) // it does wrap at 200 %
            lines.forEach { line ->
                assertWithMessage("a line starts with a unit: $lines")
                    .that(line.startsWith("קק״ל") || line.startsWith("ק״ג")).isFalse()
                assertWithMessage("a line ends with a number: $lines")
                    .that(line.lastOrNull()?.isDigit() == true).isFalse()
            }
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun `F89 I1 a pinch on one plot zooms both to the same days, and a rotation keeps the zoom and the day`() {
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        val data = ChartFullData(loading = false, today = today, days = calories, topic = ChartTopic.CALORIES)
        restore.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        ChartRange.MONTH,
                        null,
                        data,
                        weight,
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToKey(PAIR_KEY)
        val pairNode = compose.onNodeWithTag(PAIR_TAG)
        pairNode.performScrollTo()
        drawn()

        fun tap(slot: Int, upper: Boolean) {
            pairNode.performTouchInput {
                click(Offset(width * PLOT_SHARE * (slot + 0.5f) / ZOOM_DAYS, height * if (upper) 0.3f else 0.8f))
            }
            drawn()
        }

        fun day() = pairNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        // Two fingers spread over the upper (calories) plot's right edge: the most zoom, 7 days ending today.
        pairNode.performTouchInput {
            val y = height * 0.3f
            pinch(
                Offset(width * 0.92f, y),
                Offset(width * 0.92f - SPREAD, y),
                Offset(width * 0.98f, y),
                Offset(width * 0.98f + SPREAD, y),
                PINCH_MS,
            )
        }
        drawn()
        tap(0, upper = false) // the weight plot's first slot …
        assertThat(day()).contains("1.12")
        tap(1, upper = true) // … and the calories plot's second: the same 7 days in both
        assertThat(day()).contains("2.12")
        assertThat(day()).contains("kcal")
        assertThat(day()).contains("trend")
        val before = day()

        restore.emulateSavedInstanceStateRestore()
        drawn()
        assertThat(day()).isEqualTo(before) // the selected day is kept
        tap(3, upper = false)
        assertThat(day()).contains("4.12") // still zoomed to 1.12–7.12 (at fit, slot 3 is in November)
    }

    /** Robolectric draws only for a capture; the zoom reads where the plots were last drawn (T707ZoomTest). */
    private fun drawn() {
        compose.waitForIdle()
        compose.onNodeWithTag(PAIR_TAG).captureToImage()
    }

    @Test
    fun `F89 R1 back from the pair to Progress - Progress's own topic, range and day are unchanged`() {
        val data = ChartFullData(loading = false, today = today, days = calories, topic = ChartTopic.CALORIES)
        lateinit var nav: androidx.navigation.NavHostController
        compose.setContent {
            nav = androidx.navigation.compose.rememberNavController()
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    androidx.navigation.compose.NavHost(nav, startDestination = "progress") {
                        composable("progress") {
                            ProgressScreen(weight, onLogWeight = {}, onMaintenance = {}, topicData = data)
                        }
                        composable("full") {
                            ChartFullScreen(
                                ChartTopic.CALORIES,
                                ChartRange.MONTH,
                                null,
                                data,
                                weight,
                                emptyList(),
                                ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Calories").performClick()
        compose.onNodeWithText("Month").performClick()
        compose.waitForIdle()
        val chart = compose.onNodeWithTag(app.kalil.ui.components.CHART_TAG)
        val older = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].first()
        repeat(3) {
            compose.runOnIdle { older.action() }
            compose.waitForIdle()
        }

        fun progressDay() = chart.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        val before = progressDay()
        assertThat(before).contains("5.12")

        compose.runOnIdle { nav.navigate("full") }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToKey(PAIR_KEY)
        val pairPrev = compose.onNodeWithTag(PAIR_TAG).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { pairPrev.first().action() } // a day picked in the pair
        compose.waitForIdle()
        assertThat(texts().single { "kcal · trend" in it }).contains("7.12")

        compose.runOnIdle { nav.popBackStack() }
        compose.waitForIdle()
        compose.onNodeWithText("Calories").assertIsSelected()
        compose.onNodeWithText("Month").assertIsSelected()
        assertThat(progressDay()).isEqualTo(before)
    }

    @Test
    fun `BUG-206 no weigh-in dot on YEAR or with no weigh-ins, no today ring without today's trend`() {
        val day = ChartPoint(today, today, 90.0, app.kalil.core.chart.ChartDayKind.LOGGED, null, 1, 1, trend = 90.1)
        val noValue = day.copy(value = null)
        assertThat(hasWeighInDots(listOf(day), ChartRange.MONTH)).isTrue()
        assertThat(hasWeighInDots(listOf(day), ChartRange.YEAR)).isFalse()
        assertThat(hasWeighInDots(listOf(noValue), ChartRange.QUARTER)).isFalse()
        assertThat(hasTodayRing(listOf(day), endsToday = true)).isTrue()
        assertThat(hasTodayRing(listOf(day), endsToday = false)).isFalse()
        assertThat(hasTodayRing(listOf(day.copy(trend = null)), endsToday = true)).isFalse()
    }

    private companion object {
        const val PLOT_SHARE = 0.86f
        const val ZOOM_DAYS = 7
        const val SPREAD = 400f
        const val PINCH_MS = 400L
    }
}
