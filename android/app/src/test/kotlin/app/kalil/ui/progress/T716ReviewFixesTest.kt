package app.kalil.ui.progress

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.core.target.GoalDate
import app.kalil.core.trend.Pace
import app.kalil.ui.components.LEGEND_BURN_TAG
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The text without its bidi isolates and marks, as a reader sees it. */
private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

/**
 * 015 T716 review fixes: design DS-1…DS-4, drift D15-01, D15-03, D15-04 — the pace tile's sign and percent, the
 * weight tiles' minus, a missing pace that says what is needed, the energy tile with no logged day, the date tile's
 * short states and its tap, and the burn's legend entry.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T716ReviewFixesTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val known = Pace.Known(-0.47, -0.52, 81.0, today.minusDays(1), trendStart = 82.4)

    private fun tileText(tile: @androidx.compose.runtime.Composable () -> Tile) {
        compose.setContent { KalilTheme { tile().let { Text(plain(it.value + " | " + it.detail)) } } }
    }

    @Test
    fun `DS-2 the 7- and 30-day tiles use the same U+2212 minus as the pace tile`() {
        compose.setContent {
            KalilTheme { Summary(ProgressUiState(loading = false, change7Kg = -0.4, change30Kg = -1.9, pace = known)) }
        }
        compose.onNodeWithText("−0.4 kg", substring = true).assertExists()
        compose.onNodeWithText("−1.9 kg", substring = true).assertExists()
        assertThat(compose.onAllNodesWithText("-0.4", substring = true).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `DS-3 no pace at all - the tile still says what is needed, never a bare dash`() {
        tileText { paceTile(null) }
        compose.onNodeWithText("— | 6 more weigh-ins").assertExists()
    }

    @Test
    fun `DS-3 the Progress sample carries the pace its weigh-ins give`() {
        val s = ProgressSamples.sample
        assertThat(s.pace).isInstanceOf(Pace.Known::class.java)
        assertThat((s.pace as Pace.Known).kgPerWeek).isWithin(0.05).of(-0.42) // the sample's 0.06 kg a day
    }

    @Test
    fun `D15-01 minus 0_095 reads 0_0 on the tile like the date's NotDown, minus 0_1 reads minus 0_1`() {
        tileText { paceTile(Pace.Known(-0.095, -0.1, 90.0, today)) }
        compose.onNodeWithText("0.0 kg a week", substring = true).assertExists()
        assertThat(compose.onAllNodesWithText("−", substring = true).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `D15-01 minus 0_1 moves - the tile reads minus 0_1`() {
        tileText { paceTile(Pace.Known(-0.1, -0.11, 90.0, today)) }
        compose.onNodeWithText("−0.1 kg a week", substring = true).assertExists()
    }

    @Test
    fun `D15-03 learned weeks but no logged day in the range - no logged days, not after 4 weeks`() {
        tileText { energyTile(emptyList(), listOf(today.minusDays(90) to 2350)) {} }
        compose.onNodeWithText("— | No logged days in this range").assertExists()
    }

    @Test
    fun `D15-03 before the first learned week - still after 4 weeks`() {
        tileText { energyTile(emptyList(), emptyList()) {} }
        compose.onNodeWithText("— | After 4 weeks of logging and weigh-ins").assertExists()
    }

    @Test
    fun `D15-04 A-51 the date tile - short states for NotDown and NotEnough, Reached as its value, Far with why`() {
        val states = mapOf(
            GoalDate.NotDown to "— | Not yet",
            GoalDate.NotEnough(2, 5) to "— | Not yet",
            GoalDate.Reached to "You're at your goal | null",
            GoalDate.Far to "— | At this pace it will take more than two years",
        )
        var shown = ""
        compose.setContent {
            KalilTheme {
                shown = states.keys.map { d ->
                    val tile = weightTiles(ProgressUiState(loading = false, today = today, goalDate = d), emptyList())
                        .first { it.label == "Estimated date" }
                    plain(tile.value + " | " + tile.detail)
                }.joinToString("\n")
            }
        }
        compose.waitForIdle()
        assertThat(shown.lines()).containsExactlyElementsIn(states.values).inOrder()
    }

    @Test
    fun `D15-04 A-51 the date tile is one 48 dp target that opens how I calculated in the full view`() {
        val state = ProgressSamples.sample.copy(
            today = today,
            goalKg = 78.0,
            pace = known,
            goalDate = GoalDate.OnDate(LocalDate.of(2027, 2, 21), 6.4, false, 3.0, 0.47),
        )
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.WEIGHT,
                        ChartRange.MONTH,
                        null,
                        ChartFullData(loading = false, today = today),
                        state,
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}),
                    )
                }
            }
        }
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasTestTag(DATE_TILE_TAG))
        val bounds = compose.onNodeWithTag(DATE_TILE_TAG).getUnclippedBoundsInRoot()
        assertThat(bounds.bottom - bounds.top).isAtLeast(48.dp)
        compose.onNodeWithTag(DATE_TILE_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(HOW_SHEET_TAG).assertExists()
        // R-2: the sheet formats GoalDate's own numbers.
        compose.onNodeWithText("3.0 ÷ 0.47 ≈ 6.4 weeks", substring = true).assertExists()
    }

    @Test
    fun `D15-04 no date to explain - the tile opens nothing`() {
        val state = ProgressSamples.sample.copy(today = today, pace = known, goalDate = GoalDate.NotDown)
        compose.setContent {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.WEIGHT,
                    ChartRange.MONTH,
                    null,
                    ChartFullData(loading = false, today = today),
                    state,
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}),
                )
            }
        }
        compose.waitForIdle()
        assertThat(compose.onAllNodesWithTag(DATE_TILE_TAG).fetchSemanticsNodes()).isEmpty()
    }

    private val days: Map<LocalDate, DayInput> = (0L until 60L).associate { back ->
        val d = today.minusDays(back)
        d to DayInput.calories(DayTotals(d, 1780, 3, 3, false), 1950.0)
    }

    private fun calories(learned: List<Pair<LocalDate, Int>>) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        ChartRange.MONTH,
                        null,
                        ChartFullData(loading = false, today = today, days = days, learned = learned),
                        ProgressUiState(loading = false, today = today),
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `DS-4 A-28 the legend names the estimated burn when its line shows`() {
        calories(listOf(today.minusDays(90) to 2350))
        compose.onNodeWithTag(LEGEND_BURN_TAG, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Estimated burn").assertExists()
    }

    @Test
    fun `DS-4 no learned week - no line, no legend entry`() {
        calories(emptyList())
        assertThat(compose.onAllNodesWithTag(LEGEND_BURN_TAG, useUnmergedTree = true).fetchSemanticsNodes()).isEmpty()
    }
}

/** DS-1: in Hebrew the share keeps its percent sign inside the number's isolate. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
class T716ReviewFixesHebrewTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `DS-1 the share reads 0_5% inside the isolate`() {
        var detail = ""
        compose.setContent {
            KalilTheme {
                detail = paceTile(Pace.Known(-0.47, -0.52, 90.0, LocalDate.of(2026, 12, 7))).detail.orEmpty()
                Text(detail)
            }
        }
        compose.waitForIdle()
        assertThat(detail).isEqualTo("⁦0.5%⁩ מהמשקל")
    }

    @Test
    fun `DS-1 the too-fast line keeps 1% in one isolate`() {
        compose.setContent { KalilTheme { GoalDateLines(ProgressUiState(loading = false, paceTooFast = true)) } }
        compose.onNodeWithText("מ-⁦1%⁩ בשבוע", substring = true).assertExists()
    }
}
