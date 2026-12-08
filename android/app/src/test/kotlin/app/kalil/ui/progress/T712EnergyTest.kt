package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 015 T712 (FR-D31, FR-D32, A-5, A-27, A-57; qa F88 G2, B1, M1, E3): the estimated burn comes only from learned weeks;
 * „מאזן משוער“ shows the signed daily balance to 10 kcal with what he ate and the burn, „—“ before the first learned
 * week; its „איך חישבתי“ lands on „איך נקבע היעד“ with the backward-looking note; SC-D3 no "burned" / „שרפת“.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T712EnergyTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val days: Map<LocalDate, DayInput> = (0L until 60L).associate { back ->
        val d = today.minusDays(back)
        d to DayInput.calories(DayTotals(d, 1780, 3, 3, false), 1950.0)
    }

    private fun data(learned: List<Pair<LocalDate, Int>>) =
        ChartFullData(loading = false, today = today, days = days, topic = ChartTopic.CALORIES, learned = learned)

    private fun show(d: ChartFullData) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        ChartRange.MONTH,
                        null,
                        d,
                        ProgressUiState(loading = false, today = today),
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(TITLE))
        compose.waitForIdle()
    }

    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun texts(): List<String> = compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } }

    private fun row(id: String, week: LocalDate, tdee: Int, reason: String, deleted: Long? = null) =
        TargetHistoryEntity(id, 0, 0, deleted, week.toString(), tdee, 1900, 7, reason, 1)

    @Test
    fun `FR-D31 only learned weeks feed the line - early weeks, not-enough and deleted rows do not`() {
        val w = LocalDate.of(2026, 11, 1)
        val history = listOf(
            row("a", w.plusWeeks(2), 2350, "WEEKLY_OK;observed=2400;estimate=2350;trend=-0.40"),
            row("b", w, 2200, "EARLY_WEEKS;weighins=3;complete=6;required=28;history=12"),
            row("c", w.plusWeeks(1), 2300, "NOT_ENOUGH_DATA;weighins=1;complete=2;required=4;history=40"),
            row("d", w.plusWeeks(3), 2500, "WEEKLY_OK;observed=2600;estimate=2500;trend=-0.30", deleted = 5L),
            row("e", w.plusWeeks(1), 2380, "WEEKLY_OK;observed=2390;estimate=2380;trend=-0.50"),
        )
        assertThat(learnedWeeks(history)).containsExactly(w.plusWeeks(1) to 2380, w.plusWeeks(2) to 2350).inOrder()
    }

    @Test
    fun `F88 G2 the tile - signed balance a day, what he ate and the burn, no tilde`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        val all = texts()
        assertThat(all).containsAtLeast(TITLE, "−570 a day", "Ate 1,780 · burn 2,350")
        assertThat(all.none { "~" in it }).isTrue()
    }

    @Test
    fun `F88 M1 eating above the estimate reads plus`() {
        show(data(listOf(today.minusDays(90) to 1660)))
        assertThat(texts()).contains("+120 a day")
    }

    @Test
    fun `F88 B1 before the first learned week - a dash and what is still needed`() {
        show(data(emptyList()))
        val all = texts()
        assertThat(all).contains("After 4 weeks of logging and weigh-ins")
        assertThat(compose.onAllNodesWithText("Ate", substring = true).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `A-57 how I calculated lands on how the target was set, with the backward-looking note`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        compose.onNodeWithTag(HOW_ENERGY_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(HOW_TARGET_KEY).assertIsDisplayed()
        compose.onNodeWithText(NOTE).assertIsDisplayed()
    }

    @Test
    fun `SC-D3 no text says burned`() {
        show(data(listOf(today.minusDays(90) to 2350)))
        assertThat(texts().filter { "burned" in it.lowercase() }).isEmpty()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `SC-D3 Hebrew - the tile reads estimated, never שרפת`() {
        compose.setContent {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.CALORIES,
                    ChartRange.MONTH,
                    null,
                    data(listOf(today.minusDays(90) to 2350)),
                    ProgressUiState(loading = false, today = today),
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText("מאזן משוער"))
        val all = texts()
        assertThat(all).containsAtLeast("מאזן משוער", "−570 ליום", "אכלת 1,780 · הוצאה 2,350")
        assertThat(all.filter { "שרפת" in it }).isEmpty()
    }

    private companion object {
        const val TITLE = "Estimated balance"
        const val NOTE = "It's a backward-looking estimate. Kalil doesn't use calories from a watch."
    }
}
