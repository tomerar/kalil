package app.kalil.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.target.GoalDate
import app.kalil.core.target.Mode
import app.kalil.core.trend.Pace
import app.kalil.ui.components.CALC_LINK_TAG
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 015 T711 (FR-D24, FR-D25, FR-D14, A-45): „איך חישבתי“ opens a sheet with his own numbers (and the capped line only
 * when the date used the cap), its link opens the method page; the Weight full view has six tiles (five with no date),
 * stacked at 150 % font; the weight chart speaks its pace and date.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T711HowPaceTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val pace = Pace.Known(-0.47, -0.58, 81.0, today.minusDays(1), trendStart = 82.4)
    private val state = ProgressSamples.sample.copy(
        today = today,
        goalKg = 78.0,
        pace = pace,
        goalDate = GoalDate.OnDate(LocalDate.of(2027, 2, 21), 6.4, false, 3.0, 0.47),
    )

    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun texts(): List<String> = compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } }

    private fun <T> androidx.compose.ui.semantics.SemanticsConfiguration.getOrNull(
        key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>,
    ): T? = if (contains(key)) get(key) else null

    @Test
    fun `FR-D24 the sheet - from and to, the division, the note, and the link to the method page`() {
        var opened = 0
        compose.setContent { KalilTheme { GoalDateLines(state, onOpenMethod = { opened++ }) } }
        compose.onNodeWithText("How I calculated").performClick()
        compose.waitForIdle()
        val all = texts()
        assertThat(all).contains("Your trend went from 82.4 to 81.0 kg in the last 21 days: −0.47 kg a week.")
        assertThat(all).contains("3.0 kg are left to your goal of 78.0. 3.0 ÷ 0.47 ≈ 6.4 weeks.")
        assertThat(all.any { "pace of 1% a week" in it }).isFalse()
        assertThat(all.any { it.startsWith("It's an estimate") }).isTrue()
        compose.onNodeWithTag(CALC_LINK_TAG).performClick()
        compose.waitForIdle()
        assertThat(opened).isEqualTo(1)
        assertThat(compose.onAllNodesWithTag(HOW_SHEET_TAG).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `FR-D24 the capped line shows only when the date used the 1 percent cap`() {
        val capped = state.copy(goalDate = GoalDate.OnDate(LocalDate.of(2027, 2, 21), 6.4, true, 3.0, 0.47))
        compose.setContent { KalilTheme { GoalDateLines(capped) } }
        compose.onNodeWithText("How I calculated").performClick()
        compose.waitForIdle()
        assertThat(texts()).contains("For the date I used a pace of 1% a week, the most Kalil plans for.")
        assertThat(compose.onAllNodesWithTag(CALC_LINK_TAG).fetchSemanticsNodes()).isEmpty() // no link given
    }

    @Test
    fun `FR-D24 no pace yet - no button, the line says what is needed`() {
        val few = state.copy(pace = Pace.NotEnough(2, 5), goalDate = GoalDate.NotEnough(2, 5))
        compose.setContent { KalilTheme { GoalDateLines(few) } }
        compose.onNodeWithText("after 2 more weigh-ins", substring = true).assertExists()
        assertThat(compose.onAllNodesWithTag(HOW_PACE_TAG).fetchSemanticsNodes()).isEmpty()
    }

    @Composable
    private fun Full(weight: ProgressUiState) {
        CompositionLocalProvider(LocalReduceMotion provides true) {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.WEIGHT,
                    ChartRange.MONTH,
                    null,
                    ChartFullData(loading = false, today = today),
                    weight,
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}),
                )
            }
        }
    }

    private val tileLabels =
        listOf("Trend now", "Change in period", "Pace", "Estimated date", "Weigh-ins", "Lowest weigh-in")

    private fun scrollTo(text: String) =
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(text))

    @Test
    fun `FR-D25 the Weight full view - six tiles, the date by its day and month`() {
        compose.setContent { Full(state) }
        tileLabels.forEach { label ->
            scrollTo(label)
            assertThat(compose.onAllNodesWithText(label).fetchSemanticsNodes()).isNotEmpty()
        }
        compose.onNodeWithText("February 21, 2027").assertExists()
        // Two by two: Trend now | Change, then Pace | Estimated date.
        val date = compose.onNodeWithText("Estimated date").getUnclippedBoundsInRoot()
        val pace = compose.onNodeWithText("Pace").getUnclippedBoundsInRoot()
        assertThat(pace.top).isEqualTo(date.top)
    }

    @Test
    fun `FR-D25 maintenance - no date tile, five tiles`() {
        compose.setContent { Full(state.copy(mode = Mode.MAINTENANCE, goalDate = GoalDate.None)) }
        scrollTo("Lowest weigh-in")
        assertThat(compose.onAllNodesWithText("Estimated date").fetchSemanticsNodes()).isEmpty()
        compose.onNodeWithText("Pace").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.5f)
    fun `FR-D25 at 150 percent font the full view tiles stack - one per row`() {
        compose.setContent { Full(state) }
        scrollTo("Change in period")
        val trend = compose.onNodeWithText("Trend now").getUnclippedBoundsInRoot()
        val change = compose.onNodeWithText("Change in period").getUnclippedBoundsInRoot()
        assertThat(change.top).isGreaterThan(trend.bottom)
    }

    @Test
    fun `F87 G3 one state - the same date on Progress, in the Weight full view and on the Weight area`() {
        val rows = (0 until 70).map { i ->
            val day = today.minusDays(69L - i)
            app.kalil.data.entity.WeightEntryEntity(
                "w$day",
                0,
                0,
                null,
                day.toString(),
                90.0 - 0.5 / 7 * i,
                app.kalil.core.model.MeasureSource.MANUAL,
            )
        }
        val one = ProgressViewModel.build(rows, goalKg = 85.0, mode = Mode.LOSS, emptyList(), today)
        val date = goalDay((one.goalDate as GoalDate.OnDate).day, today, java.util.Locale.US)
        var screen by androidx.compose.runtime.mutableStateOf(0)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    when (screen) {
                        0 -> ProgressScreen(one, onLogWeight = {}, onMaintenance = {})
                        1 -> Full(one)
                        else -> app.kalil.ui.areas.WeightAreaScreen(one, rows, {}, {}, {}, { _, _ -> }, {})
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText("around $date", substring = true))
        assertThat(texts().any { "around $date" in it }).isTrue() // Progress › Weight, under the chart
        screen = 1
        compose.waitForIdle()
        scrollTo("Estimated date")
        assertThat(texts()).contains(date) // the full view's date tile
        screen = 2
        compose.waitForIdle()
        compose.onNodeWithTag(app.kalil.ui.areas.AREA_LIST_TAG)
            .performScrollToNode(hasText("around $date", substring = true))
        assertThat(texts().any { "around $date" in it }).isTrue() // the Weight area, under the road
    }

    @Test
    fun `F87 G2 how I calculated - the tile is the sheet's pace to 0_1, the sheet's weeks give the line's date`() {
        val rows = (0 until 70).map { i ->
            val day = today.minusDays(69L - i)
            app.kalil.data.entity.WeightEntryEntity(
                "w$day",
                0,
                0,
                null,
                day.toString(),
                92.0 - 0.6 / 7 * i,
                app.kalil.core.model.MeasureSource.MANUAL,
            )
        }
        val built = ProgressViewModel.build(rows, goalKg = 84.0, mode = Mode.LOSS, emptyList(), today)
        val known = built.pace as Pace.Known
        var opened = 0
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme { ProgressScreen(built, onLogWeight = {}, onMaintenance = {}, onOpenMethod = { opened++ }) }
            }
        }
        compose.waitForIdle()
        val number = Regex("([−-]?\\d+\\.\\d+)")

        fun Regex.num(s: String) = find(s)!!.groupValues[1].replace('−', '-').toDouble()
        compose.onNodeWithTag(PROGRESS_LIST_TAG).performScrollToNode(hasText("kg a week", substring = true))
        val tile = Regex("^([−-]?\\d+\\.\\d+) kg a week$").num(
            texts().first {
                Regex("^[−-]?\\d+\\.\\d+ kg a week$").matches(it)
            },
        )
        val line = texts().first { "around " in it }
        compose.onNodeWithText("How I calculated").performClick()
        compose.waitForIdle()
        val all = texts()
        val sheetPace = Regex("kg in the last 21 days: ([−-]?\\d+\\.\\d+) kg a week").num(
            all.first {
                "last 21 days" in
                    it
            },
        )
        val weeks = Regex("≈ (\\d+\\.\\d+) weeks").num(all.first { "weeks." in it })
        assertThat(tile).isEqualTo(Math.round(sheetPace * 10) / 10.0)
        assertThat(sheetPace).isWithin(0.005).of(known.kgPerWeek)
        val sheetDay = GoalDate.snap(known.lastWeighIn.plusDays(Math.round(weeks * 7)))
        assertThat(line).contains("around ${goalDay(sheetDay, today, java.util.Locale.US)}")
        assertThat(number.containsMatchIn(line)).isTrue() // the line names the goal weight
        compose.onNodeWithTag(CALC_LINK_TAG).performClick()
        compose.waitForIdle()
        assertThat(opened).isEqualTo(1)
        // „איך קליל מחשב“: KalilApp hands Progress and the Weight area the method page at its pace section.
        val app = java.io.File("src/main/kotlin/app/kalil/ui/KalilApp.kt").readText()
        assertThat(
            Regex("onOpenMethod = \\{ navController.openCalc\\(app.kalil.ui.about.CalcSection.PACE\\) \\}")
                .findAll(app).count(),
        ).isEqualTo(2)
    }

    @Test
    fun `FR-D14 chart_a11y_weight - the weight chart speaks its trend, pace and date`() {
        compose.setContent { KalilTheme { WeightChart(state.copy(today = ProgressSamples.sample.today)) } }
        val said = plain(
            compose.onNodeWithTag(CHART_TAG).fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
                .joinToString(),
        )
        assertThat(said).startsWith("Weight, ")
        assertThat(said).contains("Pace −0.5 kg a week.")
        assertThat(said).contains("around February 21, 2027.")
    }
}
