package app.kalil.ui.movement

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.habits.Adherence
import app.kalil.core.habits.DayMovement
import app.kalil.movement.MovementSummary
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.components.KalilChart
import app.kalil.ui.navigation.ChartFullDest
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

private val today = LocalDate.of(2026, 11, 7)
private val summary = MovementSummary(Adherence(1, 3), 0, null, false, 0, null)

private fun days(micro: (Int) -> Int) = (29 downTo 0).map { DayMovement(today.minusDays(it.toLong()), null, micro(it)) }

private fun ui(history: List<DayMovement>) = MovementUi(summary = summary, history = history, today = today)

private fun SemanticsNodeInteraction.description() =
    fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

private fun SemanticsNodeInteraction.action(label: String) =
    fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == label }

/**
 * 015 T715 (FR-D40, FR-D14, SC-D7): micro-workouts are `KalilChart(MICRO)` in the Workouts card — replaces DR-B03's
 * `MovementHistoryCardTest` (the 7/30-day bars are gone; steps have their own chart in the Movement area).
 */
@RunWith(AndroidJUnit4::class)
class T715MicroCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `T715 none done - one line says what fills it, no chart`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(days { 0 })) } }
        compose.onNodeWithText("Quick exercises per day").assertExists()
        compose.onNodeWithText("No quick exercises done in these days yet", substring = true).assertExists()
        compose.onNodeWithTag(MICRO_CHART_TAG).assertDoesNotExist()
    }

    @Test
    fun `T715 micro chart - spoken without a target, open the table goes to MICRO's table`() {
        var opened: ChartFullDest? = null
        compose.setContent {
            KalilTheme { WorkoutsCard(ui(days { if (it < 2) 2 else 0 }), onOpenChart = { opened = it }) }
        }
        compose.onNodeWithTag(MICRO_CHART_TAG).assertExists()
        val chart = compose.onNodeWithTag(CHART_TAG, useUnmergedTree = true)
        val said = chart.description()
        assertThat(said).contains("Quick exercises")
        assertThat(said).doesNotContain("Target")
        val table = chart.action("Open the table")
        assertThat(table).isNotNull()
        compose.runOnIdle { table!!.action() }
        assertThat(opened).isEqualTo(ChartFullDest(ChartTopic.MICRO.name, ChartRange.WEEK.name, ChartFullDest.TABLE))
    }

    @Test
    fun `R-3 the rig's days before the first micro workout are unknown, not 0 (A-43)`() {
        val data = microOf(ui(days { if (it < 2) 2 else 0 })) // done on the last two days only
        assertThat(data.days.keys).containsExactly(today.minusDays(1), today)
        assertThat(data.days.getValue(today.minusDays(1)).value).isEqualTo(2.0)
        val points = ChartSeries.series(data.days, today, ChartRange.WEEK)
        assertThat(points.take(5).map { it.kind }).containsExactlyElementsIn(List(5) { ChartDayKind.EMPTY })
        // From the first one on, a day with none is a real 0.
        val gap = microOf(ui(days { if (it == 3 || it == 0) 1 else 0 }))
        assertThat(gap.days.getValue(today.minusDays(2)).value).isEqualTo(0.0)
    }

    @Test
    fun `T715 SC-D7 a chart with a goal says average, lowest, highest, latest and the target`() {
        val days = (6 downTo 0).associate { today.minusDays(it.toLong()) to DayInput.measured(5000.0 + it, 8000.0) }
        compose.setContent {
            KalilTheme {
                KalilChart(
                    topic = ChartTopic.STEPS,
                    range = ChartRange.WEEK,
                    points = ChartSeries.series(days, today, ChartRange.WEEK),
                    goal = 8000.0,
                    firstWeek = false,
                    onRangeChange = {},
                )
            }
        }
        val said = compose.onNodeWithTag(CHART_TAG, useUnmergedTree = true).description()
        assertThat(said).contains("Average")
        assertThat(said).contains("lowest 5,001") // today is still going: not in the range's lowest
        assertThat(said).contains("highest 5,006")
        assertThat(said).contains("latest 5,000")
        assertThat(said).contains("Target 8,000")
        // No table to open from here: no action is offered.
        assertThat(compose.onNodeWithTag(CHART_TAG, useUnmergedTree = true).action("Open the table")).isNull()
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw")
class T715MicroCardHebrewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `T715 Hebrew - the title, the empty line and the table action in Hebrew`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(days { 0 })) } }
        compose.onNodeWithText("תרגילים קצרים ביום").assertExists()
        compose.onNodeWithText("עוד לא עשית תרגילים קצרים", substring = true).assertExists()
    }

    @Test
    fun `T715 Hebrew - open the table is spoken in Hebrew`() {
        compose.setContent { KalilTheme { WorkoutsCard(ui(days { 1 }), onOpenChart = {}) } }
        assertThat(compose.onNodeWithTag(CHART_TAG, useUnmergedTree = true).action("פתח את הטבלה")).isNotNull()
    }
}
