package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.history.DayTotals
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * 015 T713 (FR-D30; qa F88 G1, B2, M1): every bar topic's full view compares with the period before — the label per
 * range, the signed delta a day with its unit (none for counts), „לפני: …“ — and says „—“ / not enough days when
 * either period is thin. Weight has pace instead, so no compare tile.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T713CompareTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)

    private fun calories(now: Int, before: Int, beforeDays: Int = 30) = (0L until 30L + beforeDays).associate { b ->
        val d = today.minusDays(b)
        d to DayInput.calories(DayTotals(d, if (b < 30) now else before, 3, 3, false), 1950.0)
    }

    private fun steps(now: Double, before: Double) = (0L until 14L).associate { b ->
        today.minusDays(b) to DayInput.measured(if (b < 7) now else before, 8000.0)
    }

    private fun show(topic: ChartTopic, range: ChartRange, days: Map<LocalDate, DayInput>, find: String) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        topic,
                        range,
                        null,
                        ChartFullData(loading = false, today = today, days = days, topic = topic),
                        ProgressUiState(loading = false, today = today),
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToNode(hasText(find))
        compose.waitForIdle()
    }

    private fun plain(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun texts(): List<String> = compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { plain(it.text) } }

    @Test
    fun `F88 G1 calories month - the label, minus the delta with kcal a day, and before`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH, calories(1780, 1830), "vs. the 30 days before")
        assertThat(texts()).containsAtLeast("vs. the 30 days before", "−50 kcal a day", "Before: 1,830")
    }

    @Test
    fun `F88 M1 steps week - plus, no unit, one space`() {
        show(ChartTopic.STEPS, ChartRange.WEEK, steps(8800.0, 8000.0), "vs. the 7 days before")
        assertThat(texts()).containsAtLeast("+800 a day", "Before: 8,000")
    }

    @Test
    fun `F88 B2 too few days before - a dash and not enough days`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH, calories(1780, 1830, beforeDays = 11), "vs. the 30 days before")
        assertThat(texts()).contains("Not enough days before")
        assertThat(texts().none { it.startsWith("Before:") }).isTrue()
    }

    @Test
    fun `FR-D30 weight has pace instead - no compare tile`() {
        compose.setContent {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.WEIGHT,
                    ChartRange.MONTH,
                    null,
                    ChartFullData(loading = false, today = today),
                    ProgressSamples.sample.copy(today = today),
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(FULL_TAG).performScrollToKey("tiles")
        compose.waitForIdle()
        assertThat(texts().none { it.startsWith("vs. the") }).isTrue()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F88 G1 Hebrew - the label and the signed value`() {
        show(ChartTopic.CALORIES, ChartRange.MONTH, calories(1780, 1830), "לעומת 30 הימים שלפני")
        assertThat(texts()).containsAtLeast("לעומת 30 הימים שלפני", "−50 קק״ל ליום", "לפני: 1,830")
    }
}
