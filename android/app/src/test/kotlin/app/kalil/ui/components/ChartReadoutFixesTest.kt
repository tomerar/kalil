package app.kalil.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartDayKind
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.ui.progress.lastTrend
import app.kalil.ui.progress.weightPoints
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 1.9.5 fix pass (acceptance 2026-12-08): what the chart readout says. */
@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChartReadoutFixesTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)

    private fun bucket(logged: Int, total: Int) =
        ChartPoint(today.minusDays(6), today, 1800.0, ChartDayKind.LOGGED, null, logged, total)

    /** The bucket readout's detail for each (N, M). */
    private fun bucketDetails(vararg counts: Pair<Int, Int>): List<String?> {
        val out = mutableListOf<String?>()
        compose.setContent {
            counts.forEach { (n, m) ->
                out += readoutText(ChartTopic.CALORIES, ChartRange.QUARTER, listOf(bucket(n, m)), null, 0).detail
            }
        }
        compose.waitForIdle()
        return out
    }

    @Test
    fun `BUG-188 en - a bucket of one day says 1 day, not 1 days`() {
        assertThat(bucketDetails(1 to 1, 2 to 2, 3 to 6)).containsExactly(
            "Daily average · 1 of 1 day logged",
            "Daily average · 2 of 2 days logged",
            "Daily average · 3 of 6 days logged",
        ).inOrder()
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-188 he - יום אחד, יומיים and N ימים - never 1 ימים`() {
        val (one, two, six) = bucketDetails(1 to 1, 2 to 2, 3 to 6)
        assertThat(one).contains("יום אחד")
        assertThat(two).contains("יומיים")
        assertThat(six).contains("6 ימים")
        listOf(one, two, six).forEach { assertThat(it).doesNotContainMatch("\\b[12] ימים") }
    }

    /** Review R2 (BUG-189): a bucket holding only today counts 0 days — today's words, never „0 of 0“. */
    @Test
    fun `BUG-189 a bucket with no counted day yet reads Today so far, never 0 of 0`() {
        assertThat(bucketDetails(0 to 0).single()).isEqualTo("Today, so far")
    }

    // ---- BUG-181: the last weigh-in older than the range -----------------------------------------------------------

    /** Weigh-ins from today-20 to today-10: the trend ends 10 days ago, before the week. */
    private val oldWeighIns = (0..10).map { it to 82.0 - it / 10.0 }.let { w ->
        app.kalil.ui.progress.ProgressUiState(
            loading = false,
            weighIns = w,
            trend = w.map { it.second },
            firstDay = today.minusDays(20),
            latestTrendKg = 81.0,
            today = today,
        )
    }

    @Test
    fun `BUG-181 en - a weigh-in 10 days ago on the week shows the last trend and when, never a bare dash`() =
        showsLastTrend("Last trend", "10 days ago")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-181 he - מגמה אחרונה, לפני 10 ימים`() = showsLastTrend("מגמה אחרונה", "לפני 10 ימים")

    private fun showsLastTrend(label: String, ago: String) {
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.theme.LocalReduceMotion provides true) {
                app.kalil.ui.theme.KalilTheme {
                    KalilChart(
                        ChartTopic.WEIGHT,
                        ChartRange.WEEK,
                        oldWeighIns.weightPoints(ChartRange.WEEK),
                        null,
                        false,
                        {},
                        lastTrend = oldWeighIns.lastTrend(ChartRange.WEEK),
                    )
                }
            }
        }
        compose.waitForIdle()
        val locale = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .resources.configuration.locales[0]
        text(label).assertExists()
        text(formatValue(81.0, ChartTopic.WEIGHT, locale)).assertExists()
        text(ago).assertExists()
        compose.onAllNodes(androidx.compose.ui.test.hasText("—", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    private fun text(s: String) =
        compose.onNode(androidx.compose.ui.test.hasText(s, substring = true), useUnmergedTree = true)

    // ---- BUG-203: the weight readout at 200 % keeps each part whole ------------------------------------------------

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `BUG-203 he 200 percent - number and unit on one line, no line ends with the separator`() {
        val w = (0..20).map { it to 93.0 - it / 10.0 }
        val state = app.kalil.ui.progress.ProgressUiState(
            loading = false,
            weighIns = w,
            trend = w.map { it.second },
            firstDay = today.minusDays(20),
            today = today,
        )
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.theme.LocalReduceMotion provides true) {
                app.kalil.ui.theme.KalilTheme {
                    // As in the Weight area: the card's inner width on a 411 dp phone, with the full-view button.
                    KalilChart(
                        ChartTopic.WEIGHT,
                        ChartRange.MONTH,
                        state.weightPoints(ChartRange.MONTH),
                        null,
                        false,
                        {},
                        androidx.compose.ui.Modifier.width(androidx.compose.ui.unit.Dp(347f)),
                        onOpenFull = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val unit = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(app.kalil.R.string.unit_kg)
        val lastWeighIn = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(app.kalil.R.string.readout_last_weighin, "").trim()
        val node = text(lastWeighIn).fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val all = layout.layoutInput.text.text
        val lines = (0 until layout.lineCount).map { all.substring(layout.getLineStart(it), layout.getLineEnd(it)) }
        assertThat(lines.size).isAtLeast(2) // it does wrap at 200 %
        lines.forEach { line ->
            assertThat(line.trim().filterNot { it in "⁦⁧⁨⁩‎‏" }).doesNotMatch(".*·$")
        }
        assertThat(lines.single { Regex("[−+][0-9]").containsMatchIn(it) }).contains(unit) // the change and its kg
        assertThat(lines.single { "91.0" in it }).contains(unit) // the last weigh-in and its kg
    }

    // ---- BUG-200: the x label at today never touches the value label beside it -------------------------------------

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `BUG-200 he - a gap between today's x label and the lowest value label`() = labelGap()

    @Test
    fun `BUG-200 en - a gap between today's x label and the lowest value label`() = labelGap()

    /**
     * O-2's week (117–120 kg, „היום“ / "Today" under the last day). The lowest value label sits on the baseline; the
     * rows above the baseline hold only it at the end side, the rows well under it only the x labels. The value label's
     * first ink column must be at least [AXIS_GAP_DP] after the x labels' last one (was 2.3 dp: they read as touching).
     */
    private fun labelGap() {
        val state = app.kalil.ui.progress.O2WeightChartTest.fixture()
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(app.kalil.ui.theme.LocalReduceMotion provides true) {
                app.kalil.ui.theme.KalilTheme {
                    KalilChart(ChartTopic.WEIGHT, ChartRange.WEEK, state.weightPoints(ChartRange.WEEK), null, false, {})
                }
            }
        }
        compose.waitForIdle()
        val img = compose.onNode(androidx.compose.ui.test.hasTestTag(PLOT_TAG)).captureToImage().toPixelMap()
        val dp = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .resources.displayMetrics.density
        val bg = img[1, 1]

        fun ink(x: Int, y: Int): Boolean {
            val c = img[x, y]
            return kotlin.math.abs(c.red - bg.red) + kotlin.math.abs(c.green - bg.green) +
                kotlin.math.abs(c.blue - bg.blue) > 0.6f
        }
        // The baseline: the lowest row that is ink across the middle of the plot (the x-axis line).
        val baseline = (img.height - 1 downTo 0).first { y -> (img.width / 4 until img.width / 2).all { ink(it, y) } }
        val valueRows = (baseline - (6 * dp).toInt() until baseline - (2 * dp).toInt())
        val xRows = (baseline + (9 * dp).toInt() until minOf(img.height, baseline + (20 * dp).toInt()))
        val right = (img.width * 3 / 4 until img.width)
        val valueStart = right.first { x -> valueRows.any { ink(x, it) } }
        val xEnd = right.last { x -> xRows.any { ink(x, it) } }
        assertThat(valueStart - xEnd).isAtLeast((AXIS_GAP_DP * dp).toInt())
    }
}

private const val AXIS_GAP_DP = 4
