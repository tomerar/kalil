package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.chart.DayMacros
import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.components.formatValue
import app.kalil.ui.navigation.ChartFullDest
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

/**
 * 014 T670 the chart full view (FR-G07, plan §3.4; A-3, A-15, A-32, A-36). SC-G2: the table equals the plotted
 * values — every row's number is its chart point's plotted value (weight: the trend), newest first, 31 rows and then
 * „עוד N“. Row taps by topic, week/month rows expand to their days, `section = TARGET` opens at „איך נקבע היעד“, the
 * macro split shows grams and shares only.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T670ChartFullTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val opened = mutableListOf<Pair<String, LocalDate>>()

    private val calories: Map<LocalDate, DayInput> = (0 until 400).associate { back ->
        val day = today.minusDays(back.toLong())
        val t = when {
            back == 0 -> DayTotals(day, 1100, 2, 2, false)
            back % 11 == 5 -> null
            back % 13 == 3 -> DayTotals(day, 0, 0, 0, false, state = DayStateKind.FASTED)
            back % 17 == 4 -> DayTotals(day, 900, 1, 1, false, state = DayStateKind.PARTIAL)
            else -> DayTotals(day, 1600 + (back * 137) % 800, 3, 3, false)
        }
        day to DayInput.calories(t, 1950.0)
    }
    private val macros = calories.keys.associateWith { DayMacros(100.0, 200.0, 60.0) }
    private val data = ChartFullData(loading = false, today = today, days = calories, macros = macros)

    private val weight = ProgressUiState(
        loading = false,
        trend = (0 until 200).map { 95.0 - it * 0.02 },
        weighIns = (0 until 200).filter { it % 3 == 0 }.map { it to 95.1 - it * 0.02 },
        firstDay = today.minusDays(199),
        today = today,
        targets = listOf(TargetRow("t1", "2026-11-30", 1950, "weekly_ok", emptyMap())),
    )
    private val weighInRow = WeightEntryEntity("w1", 0, 0, logicalDay = today.minusDays(3).toString(), kg = 91.2)

    private fun show(topic: ChartTopic, range: ChartRange, d: ChartFullData = data, section: String? = null) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        topic,
                        range,
                        section,
                        d,
                        weight,
                        listOf(weighInRow),
                        ChartFullActions(
                            onOpenFood = { opened.add("food" to it) },
                            onOpenWater = { opened.add("water" to it) },
                            onHowCalculated = {},
                        ),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun toTable() {
        compose.onNodeWithTag(FULL_TAG).performScrollToKey("table")
        compose.waitForIdle()
    }

    private fun rows(tag: String = TABLE_ROW_TAG): List<SemanticsNode> =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes()

    private fun SemanticsNode.value(): String =
        config.getOrNull(SemanticsProperties.Text).orEmpty().last().text.filterNot { it in BIDI }

    private fun expected(p: ChartPoint, topic: ChartTopic, unit: String): String {
        val v = if (topic == ChartTopic.WEIGHT) p.trend else p.value
        return v?.let { formatValue(it, topic, Locale.US).filterNot { c -> c in BIDI } + " $unit" } ?: "—"
    }

    @Test
    fun `F85 G1 the full view plot is 300 dp plus the label band, on every topic`() {
        var topic by mutableStateOf(ChartTopic.CALORIES)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(topic, ChartRange.MONTH, null, data, weight, emptyList(), ChartFullActions())
                }
            }
        }
        ChartTopic.entries.forEach { t ->
            topic = t
            compose.waitForIdle()
            compose.onNodeWithTag(app.kalil.ui.components.PLOT_TAG)
                .assertHeightIsEqualTo((FULL_PLOT_DP + LABEL_BAND_DP).dp)
        }
    }

    @Test
    fun `F81_G3 SC-G2 calories month - every row is its plotted day, newest first`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH)
        toTable()
        val points = fullPoints(ChartTopic.CALORIES, ChartRange.MONTH, data, weight)
        val shown = rows()
        assertThat(shown).hasSize(30)
        assertThat(shown.map { it.value() }).containsExactlyElementsIn(
            points.reversed().map { expected(it, ChartTopic.CALORIES, "kcal") },
        ).inOrder()
        // A missing day is „—“ in the table as it is a dot in the chart, never a 0.
        assertThat(shown.map { it.value() }).contains("—")
    }

    @Test
    fun `F81_G3 SC-G2 weight quarter - the trend, 31 rows then more days, and all rows after the tap`() {
        show(ChartTopic.WEIGHT, ChartRange.QUARTER)
        toTable()
        val points = fullPoints(ChartTopic.WEIGHT, ChartRange.QUARTER, data, weight)
        assertThat(points).hasSize(91)
        assertThat(rows().map { it.value() })
            .containsExactlyElementsIn(points.reversed().take(31).map { expected(it, ChartTopic.WEIGHT, "kg") })
            .inOrder()
        compose.onNodeWithText("60 more days").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(rows().map { it.value() })
            .containsExactlyElementsIn(points.reversed().map { expected(it, ChartTopic.WEIGHT, "kg") })
            .inOrder()
    }

    private fun tableIsPlot(range: ChartRange) {
        show(ChartTopic.CALORIES, range)
        toTable()
        val points = fullPoints(ChartTopic.CALORIES, range, data, weight).reversed().take(31)
        assertThat(rows().map { it.value() })
            .containsExactlyElementsIn(points.map { expected(it, ChartTopic.CALORIES, "kcal") }).inOrder()
    }

    @Test
    fun `F81_G3 SC-G2 week - the table is the plot`() = tableIsPlot(ChartRange.WEEK)

    @Test
    fun `F81_G3 SC-G2 quarter - one row per plotted week`() = tableIsPlot(ChartRange.QUARTER)

    @Test
    fun `F81_G3 SC-G2 year - one row per plotted month`() = tableIsPlot(ChartRange.YEAR)

    @Test
    fun `F81_G4 week rows expand to their days, and a day opens Food on that day`() {
        show(ChartTopic.CALORIES, ChartRange.QUARTER)
        toTable()
        assertThat(rows()).hasSize(13)
        assertThat(rows(TABLE_DAY_TAG)).isEmpty()
        compose.onAllNodesWithTag(TABLE_ROW_TAG)[0].performClick() // the newest week
        compose.waitForIdle()
        val days = rows(TABLE_DAY_TAG)
        assertThat(days).hasSize(7)
        compose.onAllNodesWithTag(TABLE_DAY_TAG)[1].performClick()
        assertThat(opened).containsExactly("food" to today.minusDays(1))
    }

    private val water = ChartFullData(
        loading = false,
        today = today,
        days = (0 until 10).associate { today.minusDays(it.toLong()) to DayInput.measured(1500.0, 2500.0) },
        goal = 2500.0,
    )

    @Test
    fun `F81_G4 a water row opens Water on that day`() {
        show(ChartTopic.WATER, ChartRange.WEEK, water)
        toTable()
        compose.onAllNodesWithTag(TABLE_ROW_TAG)[2].performClick()
        assertThat(opened).containsExactly("water" to today.minusDays(2))
    }

    @Test
    fun `a steps row opens nothing`() {
        show(ChartTopic.STEPS, ChartRange.WEEK, water.copy(goal = 8000.0))
        toTable()
        assertThat(rows()).hasSize(7)
        assertThat(rows().none { it.config.getOrNull(SemanticsActions.OnClick) != null }).isTrue()
    }

    @Test
    fun `A-15 section TARGET opens at how the target is set, with the target cards`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH, section = ChartFullDest.TARGET)
        compose.onNodeWithTag(HOW_TARGET_KEY).assertIsDisplayed()
        compose.onNodeWithText("How the target is set").assertIsDisplayed()
    }

    /** The NavHost reads the route as KalilApp's `composable<ChartFullDest>` does: `toRoute`, then names → enums. */
    @Test
    fun `F90 R1 old ChartFullDest links - section TARGET lands at how_target, TABLE at the table, by item key`() {
        lateinit var nav: androidx.navigation.NavHostController
        compose.setContent {
            nav = androidx.navigation.compose.rememberNavController()
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    androidx.navigation.compose.NavHost(nav, ChartFullDest("CALORIES", "MONTH", ChartFullDest.TARGET)) {
                        composable<ChartFullDest> { entry ->
                            val dest = entry.toRoute<ChartFullDest>()
                            ChartFullScreen(
                                ChartTopic.entries.first { it.name == dest.topic },
                                ChartRange.entries.first { it.name == dest.range },
                                dest.section,
                                data,
                                weight,
                                listOf(weighInRow),
                                ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(HOW_TARGET_KEY).assertIsDisplayed()
        compose.onNodeWithText("How the target is set").assertIsDisplayed()
        compose.runOnUiThread { nav.navigate(ChartFullDest("CALORIES", "MONTH", ChartFullDest.TABLE)) }
        compose.waitForIdle()
        compose.onNodeWithText("All the data").assertIsDisplayed()
        assertThat(compose.onAllNodesWithTag(app.kalil.ui.components.CHART_TAG).fetchSemanticsNodes()).isEmpty()
        compose.runOnUiThread { nav.navigate(ChartFullDest("WEIGHT", "MONTH")) } // no section: the top
        compose.waitForIdle()
        compose.onNodeWithTag(app.kalil.ui.components.CHART_TAG).assertIsDisplayed()
    }

    @Test
    fun `A-3 the split shows grams and shares of the calories, no target`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH)
        compose.onNodeWithTag(FULL_TAG).performScrollToKey("split")
        // 100 / 200 / 60 g → 400 + 800 + 540 kcal = 23 % / 46 % / 31 %
        compose.onNodeWithText("Average split").assertIsDisplayed()
        // Each share is on its bar and in its legend line.
        listOf("23%", "46%", "31%").forEach { pct ->
            assertThat(compose.onAllNodesWithText(pct, substring = true).fetchSemanticsNodes()).hasSize(2)
        }
        val legend = compose.onAllNodesWithTag(SPLIT_TAG, useUnmergedTree = true).fetchSemanticsNodes()
        assertThat(legend).isNotEmpty()
        compose.onNodeWithText("/", substring = true).assertDoesNotExist()
    }

    @Test
    fun `summary tiles - days near the target out of the counted days`() {
        show(ChartTopic.CALORIES, ChartRange.WEEK)
        compose.onNodeWithText("Days near the target").assertIsDisplayed()
        compose.onNodeWithText("Daily average").assertIsDisplayed()
    }

    @Test
    fun `BUG-170 FR-G03 the goal line on 3 months and a year is today's target, not the last bucket's average`() {
        // Review L6: the target moved to 1,850 today; the earlier days of this week and month were at 1,950.
        val moved = data.copy(
            days =
                calories + (today to DayInput.calories(DayTotals(today, 1100, 2, 2, false), 1850.0)),
        )
        for (range in ChartRange.entries) {
            val points = fullPoints(ChartTopic.CALORIES, range, moved, weight)
            assertThat(fullGoal(ChartTopic.CALORIES, points, moved, weight)).isEqualTo(1850.0)
        }
    }

    @Test
    fun `weight summary tiles - trend now and the lowest weigh-in`() {
        show(ChartTopic.WEIGHT, ChartRange.MONTH)
        compose.onNodeWithText("Trend now").assertIsDisplayed()
        compose.onNodeWithText("Lowest weigh-in").assertIsDisplayed()
    }

    @Test
    fun `Hebrew - the more line uses the Hebrew plural`() {
        RuntimeEnvironment.setQualifiers("+iw")
        show(ChartTopic.WEIGHT, ChartRange.QUARTER)
        toTable()
        compose.onNodeWithText("ועוד 60 ימים").assertExists()
    }

    /** BUG-141: the Hebrew day label read „יום יום ב׳“ — copy.md's „יום %1$s“ takes the day's letter. */
    @Test
    fun `BUG-141 Hebrew - a day row reads one day word`() {
        RuntimeEnvironment.setQualifiers("+iw")
        show(ChartTopic.WEIGHT, ChartRange.WEEK)
        toTable()
        val labels = rows().map {
            config(it).first().text.filterNot { c -> c in BIDI }
        }
        assertThat(labels.first()).isEqualTo("יום ב׳ · 7.12")
        assertThat(labels.none { "יום יום" in it }).isTrue()
    }

    private fun config(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty()

    @Test
    fun `A-36 Progress - the chart's open button and how the target is set open the full view in 1 tap`() {
        val dests = mutableListOf<ChartFullDest>()
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme { ProgressScreen(weight, {}, {}, onOpenChart = { dests.add(it) }) }
            }
        }
        compose.onNodeWithContentDescription("Open the chart full screen").performClick()
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText("How the target is set"))
        compose.onNodeWithText("How the target is set").performClick()
        assertThat(dests).containsExactly(
            ChartFullDest("WEIGHT", "MONTH"),
            ChartFullDest("CALORIES", "MONTH", ChartFullDest.TARGET),
        ).inOrder()
    }

    private companion object {
        const val FULL_PLOT_DP = 300
        const val LABEL_BAND_DP = 24
        val BIDI = setOf('‎', '‏', '‪', '‫', '‬', '‭', '‮', '⁦', '⁧', '⁨', '⁩')
    }
}
