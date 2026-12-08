package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.chart.DayMacros
import app.kalil.core.history.DayTotals
import app.kalil.ui.components.ALL_TAG
import app.kalil.ui.components.CHART_TAG
import app.kalil.ui.components.modelBuilds
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.theme.LocalReduceMotion
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 015 T707 (FR-D10, FR-D12, FR-D13, A-7, A-8, A-22, A-40, A-56): the full view's zoom. A pinch at the right edge
 * zooms to 7 days ending today (R-02); zoomed, a sideways drag pans by whole days (finger right = older, in both
 * languages), a long-press then drag scrubs, a tap selects, a vertical drag pans nothing. „All“, the TalkBack action
 * and a range change return to fit; WEEK never zooms; the readout keeps the whole range.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T707ZoomTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val calories: Map<LocalDate, DayInput> = (0 until 60).associate { back ->
        val day = today.minusDays(back.toLong())
        day to DayInput.calories(DayTotals(day, 1500 + (back * 137) % 900, 3, 3, false), 1950.0)
    }
    private val data = ChartFullData(
        loading = false,
        today = today,
        days = calories,
        macros = calories.keys.associateWith { DayMacros(100.0, 200.0, 60.0) },
    )

    private fun show(range: ChartRange = ChartRange.MONTH, section: String? = null) {
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.CALORIES,
                        range,
                        section,
                        data,
                        ProgressUiState(loading = false, today = today),
                        emptyList(),
                        ChartFullActions(onOpenFood = {}, onOpenWater = {}, onHowCalculated = {}),
                    )
                }
            }
        }
        compose.waitForIdle()
        drawn()
    }

    private val chart get() = compose.onNodeWithTag(CHART_TAG)

    /**
     * Robolectric draws only for a capture; a phone always draws before the next touch. The gestures read the slots
     * where Vico last drew them, so every change is drawn before the next gesture.
     */
    private fun drawn() {
        if (compose.onAllNodesWithTag(CHART_TAG).fetchSemanticsNodes().isNotEmpty()) chart.captureToImage()
    }

    private fun state(): String =
        chart.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun zoomed(): Boolean = compose.onAllNodesWithTag(ALL_TAG).fetchSemanticsNodes().isNotEmpty()

    /** The plot is the left ~86 % of the node (the value axis on the right); slot [i] of [count]. */
    private fun TouchInjectionScope.slotX(i: Int, count: Int) = width * PLOT_SHARE * (i + HALF) / count

    /** Two fingers over the value axis (right of the last day) spread far apart: the most zoom, ending today. */
    private fun pinchIn() {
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
        compose.waitForIdle()
        drawn()
    }

    private fun tapSlot(i: Int) {
        chart.performTouchInput { click(Offset(slotX(i, MAX_DAYS), height / 2f)) }
        compose.waitForIdle()
    }

    /** A one-finger sideways drag by [slots] slot widths (positive = to the right). */
    private fun drag(slots: Float) {
        chart.performTouchInput {
            val from = Offset(width * 0.4f, height / 2f)
            swipe(from, from + Offset(width * PLOT_SHARE / MAX_DAYS * slots, 0f), DRAG_MS)
        }
        compose.waitForIdle()
        drawn()
    }

    @Test
    fun `F86 a pinch at the right edge zooms to 7 days ending today, the readout keeps the month`() {
        show()
        assertThat(zoomed()).isFalse()
        val summary = chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]
        pinchIn()
        assertThat(zoomed()).isTrue()
        assertThat(state()).contains("Zoomed in")
        // A-40: the summary (the month's average and target) is the whole range's, zoomed or not.
        assertThat(chart.fetchSemanticsNode().config[SemanticsProperties.ContentDescription]).isEqualTo(summary)
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("Today") // R-02: today on the right
    }

    @Test
    fun `F86 zoomed - a drag to the right goes back in time by whole days, never past today`() {
        show()
        pinchIn()
        drag(3.4f)
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("4.12") // three days older
        drag(-20f)
        tapSlot(MAX_DAYS - 2)
        assertThat(state()).contains("6.12") // back at today, and no further
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F86 Hebrew - the same direction (time runs left to right), the chip and the state in Hebrew`() {
        show()
        pinchIn()
        assertThat(state()).contains("בתצוגה מוגדלת")
        compose.onNodeWithText("הכל").assertExists()
        drag(3.4f)
        tapSlot(MAX_DAYS - 1)
        assertThat(state()).contains("4.12")
    }

    @Test
    fun `F86 zoomed - a vertical drag pans nothing, a long-press then drag scrubs`() {
        show()
        pinchIn()
        chart.performTouchInput {
            val from = Offset(slotX(3, MAX_DAYS), height * 0.3f)
            swipe(from, from + Offset(0f, height * 0.5f), DRAG_MS)
        }
        tapSlot(MAX_DAYS - 2)
        assertThat(state()).contains("6.12")
        chart.performTouchInput {
            down(Offset(slotX(1, MAX_DAYS), height / 2f))
            advanceEventTime(LONG_PRESS_MS)
            moveTo(Offset(slotX(2, MAX_DAYS), height / 2f))
            moveTo(Offset(slotX(3, MAX_DAYS), height / 2f))
            up()
        }
        compose.waitForIdle()
        assertThat(state()).contains("4.12") // slot 3 of 1.12…7.12
    }

    @Test
    fun `F86 zoomed - a tap selects, a tap on the selected day clears it, a pan builds the model once per day`() {
        show()
        pinchIn()
        tapSlot(2)
        assertThat(state()).contains("3.12")
        tapSlot(2)
        assertThat(state()).doesNotContain("3.12")
        val before = modelBuilds
        drag(1.4f)
        assertThat(modelBuilds - before).isAtMost(1)
    }

    @Test
    fun `F86 All, the TalkBack action and a range change return to fit`() {
        show()
        pinchIn()
        compose.onNodeWithTag(ALL_TAG).performClick()
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()

        pinchIn()
        val reset = chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "All" }
        compose.runOnUiThread { reset.action() }
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()
        assertThat(state()).doesNotContain("Zoomed in")

        pinchIn()
        compose.onNodeWithText("3 months").performClick()
        compose.onNodeWithText("Month").performClick()
        compose.waitForIdle()
        assertThat(zoomed()).isFalse()
    }

    @Test
    fun `A-14 section TABLE opens at „All the data“, found by its key`() {
        show(section = app.kalil.ui.navigation.ChartFullDest.TABLE)
        compose.onNodeWithText("All the data").assertIsDisplayed()
        assertThat(compose.onAllNodesWithTag(CHART_TAG).fetchSemanticsNodes()).isEmpty() // scrolled past the chart
    }

    @Test
    fun `F86 A-7 a week never zooms`() {
        show(ChartRange.WEEK)
        pinchIn()
        assertThat(zoomed()).isFalse()
        assertThat(chart.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label })
            .doesNotContain("All")
    }

    private companion object {
        const val PLOT_SHARE = 0.86f
        const val HALF = 0.5f
        const val MAX_DAYS = 7
        const val SPREAD = 400f
        const val PINCH_MS = 400L
        const val DRAG_MS = 400L
        const val LONG_PRESS_MS = 800L
    }
}
