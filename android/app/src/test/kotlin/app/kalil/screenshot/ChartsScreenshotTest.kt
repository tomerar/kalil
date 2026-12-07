package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.core.chart.DayInput
import app.kalil.core.day.DayStateKind
import app.kalil.core.history.DayTotals
import app.kalil.ui.components.KalilChart
import app.kalil.ui.theme.LocalReduceMotion
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * 014 T669 (FR-G01…G03, plan §3.2): KalilChart in every range — bars (calories, with a goal line, a fasted 0, a
 * partial day, a pending photo, unlogged dots and today so far) and the weight line (trend + weigh-in dots, falling
 * to the right, R-02) — light/dark × en/he. Reduced motion, so the first frame is the whole chart (G8).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChartsScreenshotTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val variants = MATRIX.filter { it.fontScale == 1f }

    @Test
    fun caloriesWeek() = bars(ChartRange.WEEK)

    @Test
    fun caloriesMonth() = bars(ChartRange.MONTH)

    @Test
    fun caloriesQuarter() = bars(ChartRange.QUARTER)

    @Test
    fun caloriesYear() = bars(ChartRange.YEAR)

    @Test
    fun weightWeek() = line(ChartRange.WEEK)

    @Test
    fun weightMonth() = line(ChartRange.MONTH)

    @Test
    fun weightQuarter() = line(ChartRange.QUARTER)

    @Test
    fun weightYear() = line(ChartRange.YEAR)

    /** The 200 % font for one bar and one line chart: the readout and the range row wrap, nothing is cut. */
    @Test
    fun largeFont() {
        val big = MATRIX.filter { it.fontScale == 2f && !it.dark }
        captureMatrix("chart_calories_week_large", big) { chart(ChartTopic.CALORIES, ChartRange.WEEK) }
        captureMatrix("chart_weight_month_large", big) { chart(ChartTopic.WEIGHT, ChartRange.MONTH) }
    }

    private fun bars(range: ChartRange) =
        captureMatrix("chart_calories_${range.name.lowercase()}", variants) { chart(ChartTopic.CALORIES, range) }

    private fun line(range: ChartRange) =
        captureMatrix("chart_weight_${range.name.lowercase()}", variants) { chart(ChartTopic.WEIGHT, range) }

    @androidx.compose.runtime.Composable
    private fun chart(topic: ChartTopic, range: ChartRange) {
        val points = if (topic == ChartTopic.WEIGHT) {
            ChartSeries.weight(weighIns, trend, today, range)
        } else {
            ChartSeries.series(calories, today, range)
        }
        CompositionLocalProvider(LocalReduceMotion provides true) {
            KalilChart(
                topic = topic,
                range = range,
                points = points,
                goal = if (topic == ChartTopic.WEIGHT) 88.0 else points.last().target,
                onRangeChange = {},
                modifier = Modifier.padding(16.dp),
                onOpenFull = {},
            )
        }
    }

    // A deterministic year: logged days around a 1,950 target (some over it), unlogged gaps, fasted, partial and
    // pending-photo days, today so far; a falling weight trend with a weigh-in every 2–3 days.
    private val calories: Map<LocalDate, DayInput> = (0 until 400).associate { back ->
        val day = today.minusDays(back.toLong())
        val target = 1950.0 + (back / 28 % 3 - 1) * 50.0
        val t = when {
            back == 0 -> DayTotals(day, 1100, 2, 2, false)
            back % 11 == 5 -> null
            back % 13 == 3 -> DayTotals(day, 0, 0, 0, false, state = DayStateKind.FASTED)
            back % 17 == 4 -> DayTotals(day, 900, 1, 1, false, state = DayStateKind.PARTIAL)
            back % 19 == 2 -> DayTotals(day, 700, 1, 2, false, pendingPhotos = 1)
            else -> DayTotals(day, 1600 + (back * 137) % 800, 3, 3, false)
        }
        day to DayInput.calories(t, target)
    }

    private val trend: Map<LocalDate, Double> = (0 until 300).associate { back ->
        today.minusDays(back.toLong()) to 90.0 + back * 0.025 + if (back % 9 < 3) 0.1 else 0.0
    }

    private val weighIns: Map<LocalDate, Double> = (0 until 300).filter { it % 3 != 1 }.associate { back ->
        today.minusDays(back.toLong()) to 90.0 + back * 0.025 + ((back * 7) % 5 - 2) * 0.15
    }
}
