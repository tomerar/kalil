package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.chart.DayMacros
import app.kalil.core.history.DayTotals
import app.kalil.ui.components.ALL_TAG
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.components.PLOT_TAG
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 015 T708 (FR-D01, FR-D11, SC-D6, F86 I1/R1): the landscape full view puts the readout and the range chips in one row
 * and gives the plot the rest of the height (at least 200 dp); a recreation (rotation, process death) keeps the topic,
 * the range, the selected day and the zoom window.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
class T708LandscapeTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val calories: Map<LocalDate, DayInput> = (0 until 120).associate { back ->
        val day = today.minusDays(back.toLong())
        day to DayInput.calories(DayTotals(day, 1500 + (back * 137) % 900, 3, 3, false), 1950.0)
    }
    private val data = ChartFullData(
        loading = false,
        today = today,
        days = calories,
        macros = calories.keys.associateWith { DayMacros(100.0, 200.0, 60.0) },
    )

    private val screen: @androidx.compose.runtime.Composable () -> Unit = {
        CompositionLocalProvider(LocalReduceMotion provides true) {
            KalilTheme {
                ChartFullScreen(
                    ChartTopic.CALORIES,
                    ChartRange.MONTH,
                    null,
                    data,
                    ProgressUiState(loading = false, today = today),
                    emptyList(),
                    ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                )
            }
        }
    }

    private val chart get() = compose.onNodeWithTag(CHART_TAG)

    private fun state(): String =
        chart.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    /** Robolectric draws only for a capture; the gestures read where Vico drew the slots (see T707ZoomTest). */
    private fun drawn() {
        compose.waitForIdle()
        chart.captureToImage()
    }

    private fun pinchToToday() {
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
        drawn()
    }

    @Test
    fun `F86 FR-D11 the readout and the range chips share one row, the plot fills the rest - at least 200 dp`() {
        compose.setContent(screen)
        drawn()
        val readout = compose.onNodeWithText("Daily average", substring = true).getUnclippedBoundsInRoot()
        val month = compose.onNodeWithText("Month").getUnclippedBoundsInRoot()
        assertThat(month.top).isLessThan(readout.bottom) // beside the readout, not under it
        assertThat(month.left).isGreaterThan(readout.right)
        val plot = compose.onNodeWithTag(PLOT_TAG).getUnclippedBoundsInRoot()
        assertThat((plot.bottom - plot.top).value).isAtLeast(200f)
        assertThat(plot.bottom.value).isAtMost(411f) // the whole plot on the first screen
    }

    @Test
    fun `SC-D6 F86 I1 R1 a recreation keeps the range, the selected day and the zoom`() {
        val restore = StateRestorationTester(compose)
        restore.setContent(screen)
        drawn()
        compose.onNodeWithText("3 months").performClick()
        drawn()
        pinchToToday()
        assertThat(compose.onAllNodesWithTag(ALL_TAG).fetchSemanticsNodes()).isNotEmpty()
        chart.performTouchInput { click(Offset(width * PLOT_SHARE * (1.5f / MIN_BUCKETS_OR_DAYS), height / 2f)) }
        drawn()
        val before = state()
        assertThat(before).contains("Zoomed in")
        assertThat(before.substringAfter("Zoomed in. ")).isNotEmpty() // a day is selected

        restore.emulateSavedInstanceStateRestore()
        drawn()

        assertThat(state()).isEqualTo(before) // the zoom and the same day
        compose.onNodeWithText("3 months").assert(isSelected())
        assertThat(compose.onAllNodesWithTag(ALL_TAG).fetchSemanticsNodes()).isNotEmpty()
        chart.captureRoboImage("src/test/screenshots/chart_full_calories_zoomed_land_light_en_100pct.png")
    }

    private companion object {
        const val PLOT_SHARE = 0.9f
        const val MIN_BUCKETS_OR_DAYS = 7
        const val SPREAD = 400f
        const val PINCH_MS = 400L
    }
}
