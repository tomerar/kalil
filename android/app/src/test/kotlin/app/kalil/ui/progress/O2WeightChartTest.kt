package app.kalil.ui.progress

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.Mode
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.ui.components.KalilChart
import app.kalil.ui.components.PLOT_TAG
import app.kalil.ui.components.chartTicks
import app.kalil.ui.components.formatValue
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
 * Acceptance O-2 (owner 2026-12-08, S2; BUG-174) on the owner's own data shape: weigh-ins 117.0 (8.11), 120.0 (5.12,
 * 3 kg off the trend and imported, so not yet in the trend) and 117.5 (8.12 = today) — gaps of 27 and 3 days. Every
 * weigh-in in the range is drawn, 3 or more value ticks cover every trend point and weigh-in, the readout on open says
 * „מגמה היום 117.4 · שקילה אחרונה 117.5“, a tap on 5.12 shows the 120.0 weigh-in with that day's trend, and the full
 * view's table lists all three weigh-ins. The picture: `ChartsScreenshotTest` `chart_weight_o2_*`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class O2WeightChartTest {
    @get:Rule val compose = createComposeRule()

    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun locale() = ctx.resources.configuration.locales[0]

    private fun kg(v: Double) = formatValue(v, ChartTopic.WEIGHT, locale())

    // ---- values ----------------------------------------------------------------------------------------------------

    @Test
    fun `O-2 values - every weigh-in in range is a point, 3 or more ticks cover them and the trend`() {
        val state = fixture()
        // The trend leaves the unconfirmed 120.0 out: today's trend is 117.36 (→ „117.4“).
        assertThat(state.latestTrendKg!!).isWithin(0.005).of(117.36)
        val expected = mapOf(
            ChartRange.WEEK to listOf(120.0, 117.5),
            ChartRange.MONTH to listOf(120.0, 117.5), // 30 days: 9.11–8.12, so 8.11 is the day before it
            ChartRange.QUARTER to listOf(117.0, 120.0, 117.5),
        )
        for ((range, weighIns) in expected) {
            val points = state.weightPoints(range)
            assertThat(points.last().start).isEqualTo(TODAY)
            assertThat(points.mapNotNull { it.value }).containsExactlyElementsIn(weighIns).inOrder()
            val ticks = chartTicks(points, ChartTopic.WEIGHT, null)
            val shown = points.mapNotNull { it.trend } + points.mapNotNull { it.value }
            assertThat(ticks.size).isAtLeast(3)
            assertThat(ticks.first()).isAtMost(shown.min())
            assertThat(ticks.last()).isAtLeast(shown.max())
        }
    }

    // ---- the readout on open, and a tap on 5.12 -------------------------------------------------------------------

    @Test
    fun `O-2 en - the readout on open and a tap on 5_12 in two ranges`() = readoutAndTap()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `O-2 he - the readout on open and a tap on 5_12 in two ranges`() = readoutAndTap()

    private fun readoutAndTap() {
        val state = fixture()
        var range by mutableStateOf(ChartRange.WEEK)
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    KalilChart(ChartTopic.WEIGHT, range, state.weightPoints(range), null, false, { range = it })
                }
            }
        }
        compose.waitForIdle()
        val trendToday = kg(state.latestTrendKg!!)
        assertThat(trendToday).isEqualTo(kg(117.4))
        val lastWeighIn = ctx.getString(R.string.readout_last_weighin, "").trim()
        for ((r, index, n) in listOf(Triple(ChartRange.WEEK, 3, 7), Triple(ChartRange.MONTH, 26, 30))) {
            range = r
            compose.waitForIdle()
            text(ctx.getString(R.string.readout_trend)).assertExists()
            text(trendToday).assertExists()
            text(lastWeighIn).assertExists()
            text(kg(117.5)).assertExists()
            // A tap on 5.12 shows the 120.0 weigh-in with that day's trend.
            val points = state.weightPoints(r)
            val trend512 = points[index].also { assertThat(it.start).isEqualTo(D5_12) }.trend!!
            val at = tapDay(index, n, points.map { it.start })
            assertThat(selectedDay()).isEqualTo(D5_12)
            text(ltrFree(ctx.getString(R.string.readout_weighin, "").substringBefore(" ").trim())).assertExists()
            text(kg(120.0)).assertExists()
            text(kg(trend512)).assertExists()
            tap(at) // a second tap on the same day clears it
            assertThat(selectedDay()).isNull()
            text(lastWeighIn).assertExists()
        }
    }

    // ---- the full view's table -------------------------------------------------------------------------------------

    @Test
    fun `O-2 en - the full view's table lists all three weigh-ins`() = table()

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `O-2 he - the full view's table lists all three weigh-ins`() = table()

    private fun table() {
        val state = fixture()
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                KalilTheme {
                    ChartFullScreen(
                        ChartTopic.WEIGHT,
                        ChartRange.QUARTER,
                        null,
                        ChartFullData(loading = false, today = TODAY),
                        state,
                        rows,
                        ChartFullActions(),
                    )
                }
            }
        }
        compose.onNodeWithTag(FULL_TAG).performScrollToKey("table")
        for (w in listOf(117.0, 120.0, 117.5)) {
            val line = ctx.getString(R.string.readout_weighin, "⁨${kg(w)} ${ctx.getString(R.string.unit_kg)}⁩")
            compose.onNodeWithText(line, useUnmergedTree = true).assertExists()
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    private fun text(s: String) = compose.onNodeWithText(s, substring = true, useUnmergedTree = true)

    /** The words of a copy string before its first placeholder, without bidi marks. */
    private fun ltrFree(s: String) = s.filterNot { it in "⁦⁧⁨⁩‎‏" }

    private fun frame() {
        compose.mainClock.advanceTimeBy(FRAME)
        compose.waitForIdle()
        compose.onNodeWithTag(PLOT_TAG).captureToImage()
    }

    /** A tap as a finger makes it (T669): down, a frame, up — Vico shows its marker on a drawn frame. */
    private fun tap(share: Float) {
        val plot = compose.onNodeWithTag(PLOT_TAG)
        frame()
        plot.performTouchInput { down(androidx.compose.ui.geometry.Offset(width * share, height / 2f)) }
        frame()
        plot.performTouchInput { up() }
        frame()
    }

    /**
     * A tap on day [i] of [n]. The plot's day slots depend on the axis labels' width, so the x is estimated and, when
     * the readout names a neighbour, the finger moves by that many slots (a tap on another day selects that day).
     */
    private fun tapDay(i: Int, n: Int, days: List<LocalDate>): Float {
        var share = PLOT_SHARE / n * (i + 0.5f)
        repeat(TRIES) {
            tap(share)
            val got = days.indexOf(selectedDay())
            if (got == i || got < 0) return share
            share += (i - got) * PLOT_SHARE / n
        }
        return share
    }

    /** The day the readout names („Sat · 5.12“, „יום ש׳ · 5.12“), or null while it shows the range. */
    private fun selectedDay(): LocalDate? {
        val texts = compose.onAllNodes(androidx.compose.ui.test.hasText("", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }
            .map { ltrFree(it.text) }
        val m = texts.firstNotNullOfOrNull { Regex("· (\\d{1,2})\\.(\\d{1,2})$").find(it) } ?: return null
        return LocalDate.of(TODAY.year, m.groupValues[2].toInt(), m.groupValues[1].toInt())
    }

    companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 12, 8)
        val D5_12: LocalDate = LocalDate.of(2026, 12, 5)
        private const val PLOT_SHARE = 0.86f
        private const val FRAME = 32L
        private const val TRIES = 4

        private fun w(day: String, kg: Double, source: MeasureSource = MeasureSource.MANUAL) =
            WeightEntryEntity("w$day", 0, 0, null, day, kg, source)

        /** The owner's three weigh-ins; 120.0 came in from the scale (Health Connect), so it waits for his OK. */
        val rows = listOf(
            w("2026-11-08", 117.0),
            w("2026-12-05", 120.0, MeasureSource.HEALTH_CONNECT),
            w("2026-12-08", 117.5),
        )

        fun fixture(): ProgressUiState =
            ProgressViewModel.build(rows, goalKg = null, mode = Mode.LOSS, history = emptyList()).copy(today = TODAY)
    }
}
