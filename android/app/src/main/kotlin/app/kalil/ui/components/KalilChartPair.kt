package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.chart.ChartTopic
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis

/**
 * 015 FR-D33 (D-114, plan §3.4, ux §5): „קלוריות ומשקל יחד“ — one readout, the calories plot (200 dp, bars, goal
 * line, no band) over the weight plot (160 dp, trend and weigh-ins), one time axis under the lower plot. One selection
 * for both (a tap or scrub on either selects the day in both, one tick) and one [ChartWindow] (a pinch or pan on
 * either moves both). [weight] = [ChartSeries.weightAt] of [calories], so both have the same x positions. No range
 * chips of its own (A-31): the full view's chips drive it.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun KalilChartPair(
    range: ChartRange,
    calories: List<ChartPoint>,
    weight: List<ChartPoint>,
    goalKcal: Double?,
    window: ChartWindow?,
    onWindowChange: (ChartWindow?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = calories.size
    var selected by rememberSaveable(range, n, calories.firstOrNull()?.start?.toString()) {
        mutableStateOf<Int?>(null)
    }
    val haptics = rememberKalilHaptics()
    val select: (Int?) -> Unit = { i ->
        val clamped = i?.coerceIn(0, n - 1)
        if (clamped != selected) {
            if (clamped != null) haptics.perform(KalilHaptic.SEGMENT_FREQUENT_TICK) // one tick, not two
            selected = clamped
        }
    }
    val minCount = ChartWindow.minCount(daily = calories.all { it.start == it.end })
    val zoomable = range != ChartRange.WEEK && n > minCount
    val zoom = window?.clampedTo(n)?.takeIf { zoomable && !it.isFit(n) }
    val geometry = remember { PlotGeometry() }
    val windowState = rememberUpdatedState(zoom)
    val changeState = rememberUpdatedState(onWindowChange)
    val selectedState = rememberUpdatedState(selected)
    val selectState = rememberUpdatedState(select)
    val target = remember(n, minCount, geometry, haptics) {
        ZoomTarget(n, minCount, windowState, changeState, selectedState, selectState, geometry, haptics)
    }
    val text = pairReadout(range, calories, weight, goalKcal, selected)
    val prev = stringResource(R.string.day_prev)
    val next = stringResource(R.string.day_next)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.pair_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Column(Modifier.heightIn(min = 48.dp)) {
            Text(
                stringResource(rangeTextRes(range)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text.line, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        val offset = zoom?.start ?: 0

        fun <T> List<T>.shown() = zoom?.let { subList(it.start, it.end + 1) } ?: this
        val cal = calories.shown()
        val kg = weight.shown()
        val inWindow = selected?.minus(offset)?.takeIf { it in cal.indices }
        val plotZoom = PlotZoom(zoomed = zoom != null, endsToday = zoom == null || zoom.end == n - 1, geometry)
        Box(
            Modifier
                .then(if (zoomable) Modifier.chartZoom(target) else Modifier)
                .semantics {
                    contentDescription = text.summary
                    text.day?.let { stateDescription = it }
                    val older = { select(((selected ?: n) - 1).coerceAtLeast(0)) }
                    val newer = { select(((selected ?: -1) + 1).coerceAtMost(n - 1)) }
                    customActions = listOf(
                        CustomAccessibilityAction(prev) { older().let { true } },
                        CustomAccessibilityAction(next) { newer().let { true } },
                    )
                }
                .testTag(PAIR_TAG),
        ) {
            Column {
                // Both plots reserve the same value-axis width, so a day sits at the same x in both (one crosshair).
                val axis = BaseAxis.Size.Text(AXIS_SAMPLE)
                ChartPlot(
                    ChartTopic.CALORIES,
                    range,
                    cal,
                    goalKcal,
                    inWindow,
                    { i -> select(i?.plus(offset)) },
                    CALORIES_HEIGHT,
                    FULL_TICKS,
                    plotZoom,
                    null,
                    timeAxis = false,
                    axisSize = axis,
                    showBand = false,
                )
                ChartPlot(
                    ChartTopic.WEIGHT,
                    range,
                    kg,
                    null,
                    inWindow,
                    { i -> select(i?.plus(offset)) },
                    WEIGHT_HEIGHT,
                    FULL_TICKS,
                    plotZoom,
                    null,
                    axisSize = axis,
                )
            }
        }
    }
}

/** The pair's words: the visible line, the spoken summary and the spoken selected day. */
private class PairText(val line: String, val summary: String, val day: String?)

@Composable
private fun pairReadout(
    range: ChartRange,
    calories: List<ChartPoint>,
    weight: List<ChartPoint>,
    goalKcal: Double?,
    selected: Int?,
): PairText {
    val locale = LocalConfiguration.current.locales[0]
    val rtl = android.text.TextUtils.getLayoutDirectionFromLocale(locale) == android.view.View.LAYOUT_DIRECTION_RTL

    fun iso(s: String) = if (rtl) ltrRun(s) else s

    fun kcal(v: Double?) = v?.let { iso(formatValue(it, ChartTopic.CALORIES, locale)) } ?: "—"

    fun kg(v: Double?) = v?.let { iso(formatValue(it, ChartTopic.WEIGHT, locale)) } ?: "—"
    val avg = ChartSeries.summary(calories, okRule(ChartTopic.CALORIES)).average
    val change = ChartSeries.weightSummary(weight).change?.let {
        signedLtr(String.format(locale, "%+.1f", it).replace('-', '−'))
    } ?: "—"
    val summary = stringResource(R.string.pair_a11y, stringResource(rangeTextRes(range)), kcal(avg), change)
    val day = selected?.let { i ->
        val label = readoutText(ChartTopic.CALORIES, range, calories, goalKcal, i).label
        stringResource(R.string.pair_readout_day, label, kcal(calories[i].value), kg(weight.getOrNull(i)?.trend))
    }
    return PairText(day ?: stringResource(R.string.pair_readout_range, kcal(avg), change), summary, day)
}

const val PAIR_TAG = "kalil_chart_pair"
private val CALORIES_HEIGHT = 200.dp
private val WEIGHT_HEIGHT = 160.dp

/** The widest value label either plot draws („3,000“ kcal; „120.5“ kg is narrower). */
private const val AXIS_SAMPLE = "00,000"
