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
import app.kalil.ui.progress.weightPoints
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
    fun `F81_G2 calories week - light and dark, en and he`() = bars(ChartRange.WEEK)

    @Test
    fun `F81_G2 calories month - light and dark, en and he`() = bars(ChartRange.MONTH)

    @Test
    fun `F81_G2 calories quarter - light and dark, en and he`() = bars(ChartRange.QUARTER)

    @Test
    fun `F81_G2 calories year - light and dark, en and he`() = bars(ChartRange.YEAR)

    @Test
    fun `F81_G2 weight week - light and dark, en and he`() = line(ChartRange.WEEK)

    @Test
    fun `F81_G2 weight month - light and dark, en and he`() = line(ChartRange.MONTH)

    @Test
    fun `F81_G2 weight quarter - light and dark, en and he`() = line(ChartRange.QUARTER)

    @Test
    fun `F81_G2 weight year - light and dark, en and he`() = line(ChartRange.YEAR)

    /**
     * 016 T736 F94_E2: the weight chart with no dose bands is the 1.9.6 chart — it verifies against the goldens
     * recorded before 016 (`chart_weight_*` unchanged since `main` 1.9.6).
     */
    @Test
    fun `F94_E2 the weight chart without dose bands is byte-identical to its 1_9_6 golden`() = line(ChartRange.MONTH)

    /** The 200 % font for one bar and one line chart: the readout and the range row wrap, nothing is cut. */
    @Test
    fun largeFont() {
        val big = MATRIX.filter { it.fontScale == 2f && !it.dark }
        captureMatrix("chart_calories_week_large", big) { chart(ChartTopic.CALORIES, ChartRange.WEEK) }
        captureMatrix("chart_weight_month_large", big) { chart(ChartTopic.WEIGHT, ChartRange.MONTH) }
    }

    /** 014 T670 (FR-G07, plan §3.4): the full view — chart, tiles, the macro split, the target, the table. */
    @Test
    fun fullCalories() = captureMatrix("chart_full_calories", MATRIX) { full(ChartTopic.CALORIES) }

    @Test
    fun fullWeight() = captureMatrix("chart_full_weight", MATRIX) { full(ChartTopic.WEIGHT) }

    /** 015 T708 (FR-D11): the landscape full view — readout and range chips in one row, the plot fills the rest. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun fullLandscape() {
        val light = MATRIX.filter { !it.dark && it.fontScale == 1f }
        captureMatrix("chart_full_calories_land", light) { full(ChartTopic.CALORIES) }
        captureMatrix("chart_full_weight_land", light) { full(ChartTopic.WEIGHT) }
    }

    @androidx.compose.runtime.Composable
    private fun full(topic: ChartTopic) {
        val days = (0 until 200).reversed()
        val weight = app.kalil.ui.progress.ProgressUiState(
            loading = false,
            trend = days.map { 90.0 + it * 0.025 },
            weighIns = days.withIndex().filter { it.value % 3 != 1 }
                .map { it.index to 90.0 + it.value * 0.025 + ((it.value * 7) % 5 - 2) * 0.15 },
            firstDay = today.minusDays(199),
            today = today,
            targets = listOf(app.kalil.ui.progress.TargetRow("t1", "2026-11-30", 1950, "weekly_ok", emptyMap())),
        ).let { s ->
            // DS-3: the pace these weigh-ins give, from :core as the ViewModel does (no bare „—“).
            val weighed = s.weighIns.toMap()
            val points = s.trend.mapIndexed { i, t ->
                app.kalil.core.trend.TrendPoint(today.minusDays(199L - i), weighed[i] ?: t, t, i !in weighed, false)
            }
            s.copy(pace = app.kalil.core.trend.WeightPace.of(points, today))
        }
        CompositionLocalProvider(LocalReduceMotion provides true) {
            app.kalil.ui.progress.ChartFullScreen(
                topic,
                ChartRange.MONTH,
                null,
                app.kalil.ui.progress.ChartFullData(
                    loading = false,
                    today = today,
                    days = calories,
                    macros = calories.keys.associateWith { app.kalil.core.chart.DayMacros(110.0, 190.0, 62.0) },
                    // 015 T712: two learned weeks inside the month, so the dashed burn line steps once.
                    learned = listOf(today.minusDays(40) to 2350, today.minusDays(13) to 2280),
                ),
                weight,
                emptyList(),
                app.kalil.ui.progress.ChartFullActions(),
            )
        }
    }

    /**
     * O-2 (BUG-174): the owner's own data shape — 117.0 (8.11), 120.0 (5.12, unconfirmed) and 117.5 (8.12 = today):
     * every weigh-in a solid dot, 3+ value ticks, nothing clipped at either edge, the readout „מגמה היום · שקילה
     * אחרונה“.
     */
    @Test
    fun `O-2 the owner's three weigh-ins - week and month, light and dark, en and he`() {
        val state = app.kalil.ui.progress.O2WeightChartTest.fixture()
        for (range in listOf(ChartRange.WEEK, ChartRange.MONTH)) {
            captureMatrix("chart_weight_o2_${range.name.lowercase()}", variants) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    KalilChart(
                        topic = ChartTopic.WEIGHT,
                        range = range,
                        points = state.weightPoints(range),
                        goal = null,
                        firstWeek = false,
                        onRangeChange = {},
                        modifier = Modifier.padding(16.dp),
                        onOpenFull = {},
                    )
                }
            }
        }
    }

    /** 015 T714 (FR-D33, SC-D4): the pair — week and quarter, he/en, light/dark, 100 % and 200 %; a day selected. */
    @Test
    fun `F89_G1 calories and weight together - week and quarter`() {
        for (range in listOf(ChartRange.WEEK, ChartRange.QUARTER)) {
            captureMatrix("chart_pair_${range.name.lowercase()}", MATRIX) {
                val cal = ChartSeries.series(calories, today, range)
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    app.kalil.ui.components.KalilChartPair(
                        range,
                        cal,
                        ChartSeries.weightAt(cal, ChartSeries.weight(weighIns, trend, today, range)),
                        1950.0,
                        null,
                        {},
                        Modifier.padding(16.dp),
                    )
                }
            }
        }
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
                firstWeek = topic != ChartTopic.WEIGHT && ChartSeries.firstWeek(calories, today),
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
