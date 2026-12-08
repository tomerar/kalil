package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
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
}
