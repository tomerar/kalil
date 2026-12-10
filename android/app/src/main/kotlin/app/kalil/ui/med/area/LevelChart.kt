package app.kalil.ui.med.area

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.components.DoseTickDecoration
import app.kalil.ui.components.ScrubController
import app.kalil.ui.components.SelectListener
import app.kalil.ui.components.axisNumber
import app.kalil.ui.components.canvasX
import app.kalil.ui.components.plotIndex
import app.kalil.ui.components.shortDate
import app.kalil.ui.theme.KalilTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerController
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import java.time.Instant
import java.time.ZoneId

/**
 * 016 T732 (FR-MA72, plan §6.2): the estimated level — a line every 3 hours over 28 days up to now, today on the right
 * (R-02), the axis on the right in „מ״ג“ (0 to the next whole mg above the peak, 3 ticks), a 12 % fill, ▲ at each
 * counted mark, and a ring on now. The 015 scrub (press, drag, tap again to clear) selects a point through [onSelect].
 * The guardrails (FR-MA73): no threshold, no band, no colour by value — one accent, always.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun LevelChart(
    level: LevelUi,
    zone: ZoneId,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onOpenTable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val series = level.series
    val n = series.size
    val roles = KalilTheme.area.med
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val ink = MaterialTheme.colorScheme.onSurface
    val locale = LocalConfiguration.current.locales[0]
    val todayWord = stringResource(R.string.nav_today)
    val mg = stringResource(R.string.medx_unit_mg)
    val selectedState = rememberUpdatedState(selected)
    val selectState = rememberUpdatedState(onSelect)
    val listener = remember { SelectListener(selectedState, selectState) }
    val pressShow = CartesianMarkerController.rememberShowOnPress(consumeMoveEvents = true)
    val scrub = remember(pressShow) { ScrubController(pressShow) }
    val noMarker = remember { object : CartesianMarker {} }
    val line = LineCartesianLayer.rememberLine(
        fill = remember(roles.accent) { LineCartesianLayer.LineFill.single(Fill(roles.accent)) },
        stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.5.dp),
        areaFill = remember(roles.accent) { LineCartesianLayer.AreaFill.single(Fill(roles.accent.copy(alpha = FILL))) },
    )
    val ringShape = rememberShapeComponent(
        fill = Fill(roles.accent),
        shape = CircleShape,
        strokeFill = Fill(card),
        strokeThickness = 2.dp,
    )
    val ring = LineCartesianLayer.rememberLine(
        fill = remember { LineCartesianLayer.LineFill.single(Fill(Color.Transparent)) },
        pointProvider = remember(ringShape) {
            LineCartesianLayer.PointProvider.single(LineCartesianLayer.Point(ringShape, size = 10.dp))
        },
    )
    val ticks = level.ticks
    val rangeProvider = remember(n, ticks) {
        CartesianLayerRangeProvider.fixed(minX = 0.0, maxX = (n - 1).toDouble(), minY = 0.0, maxY = ticks.last())
    }
    val endAxis = VerticalAxis.rememberEnd(
        line = null,
        label = rememberTextComponent(style = KalilTheme.type.axis.copy(color = muted)),
        valueFormatter = remember(ticks, locale) {
            CartesianValueFormatter { _, v, _ -> axisNumber(v, ticks, locale) }
        },
        tick = null,
        guideline = rememberLineComponent(fill = Fill(hairline.copy(alpha = GRID)), thickness = 1.dp),
        itemPlacer = remember(ticks) { VerticalAxis.ItemPlacer.step({ ticks[1] - ticks[0] }, false) },
        titleComponent = rememberTextComponent(style = KalilTheme.type.axis.copy(color = muted)),
        title = remember(mg) { { _: ExtraStore -> mg } },
        titlePosition = com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis.TitlePosition.End,
    )
    val bottomAxis = HorizontalAxis.rememberBottom(
        line = rememberLineComponent(fill = Fill(hairline), thickness = 1.dp),
        label = rememberTextComponent(style = KalilTheme.type.axis.copy(color = muted)),
        valueFormatter = remember(series, zone, todayWord) {
            CartesianValueFormatter { _, x, _ ->
                val i = x.plotIndex() ?: -1
                if (i == n - 1) {
                    todayWord
                } else {
                    series.getOrNull(i)?.let { shortDate(Instant.ofEpochMilli(it.first).atZone(zone).toLocalDate()) }
                        .orEmpty()
                }
            }
        },
        tick = null,
        guideline = null,
        itemPlacer = remember(n) {
            HorizontalAxis.ItemPlacer.aligned(spacing = { WEEK_POINTS }, offset = { (n - 1) % WEEK_POINTS })
        },
    )
    val crosshair = rememberLineComponent(fill = Fill(ink.copy(alpha = CROSSHAIR)), thickness = 1.dp)
    val ticksOnBase = remember(level.doses, series, roles.accent) {
        DoseTickDecoration(doseIndices(series, level.doses), roles.accent)
    }
    val cross = remember(crosshair) { Crosshair(selectedState, crosshair) }
    val model = remember(series, ticks) {
        CartesianChartModel(
            LineCartesianLayerModel.build {
                series(series.indices.toList(), series.map { it.second })
                series(listOf(n - 1), listOf(series.last().second))
            },
        )
    }
    val day = selected?.let { series.getOrNull(it) }?.let { (t, v) -> levelPointText(t, v, zone, locale, mg) }
    val a11y = stringResource(R.string.medx_level_a11y, mgNumber(level.now, locale))
    val tableWord = stringResource(R.string.chart_open_table)
    val prev = stringResource(R.string.day_prev)
    val next = stringResource(R.string.day_next)
    val step = POINTS_PER_DAY
    val xStep: (CartesianChartModel) -> Double = remember { { _: CartesianChartModel -> 1.0 } }
    // R-02 (D-106): the chart is LTR inside RTL screens — time runs left → right, today on the right.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    LineCartesianLayer.LineProvider.series(listOf(line, ring)),
                    rangeProvider = rangeProvider,
                    verticalAxisPosition = Axis.Position.Vertical.End,
                ),
                endAxis = endAxis,
                bottomAxis = bottomAxis,
                marker = noMarker,
                markerVisibilityListener = listener,
                decorations = listOf(ticksOnBase, cross),
                getXStep = xStep,
                markerController = scrub,
            ),
            model = model,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = modifier
                .fillMaxWidth()
                .height(PLOT)
                .semantics {
                    contentDescription = a11y
                    day?.let { stateDescription = it }
                    customActions = listOf(
                        CustomAccessibilityAction(prev) {
                            onSelect(((selected ?: n) - step).coerceAtLeast(0)).let { true }
                        },
                        CustomAccessibilityAction(next) {
                            onSelect(((selected ?: (n - 1 - step)) + step).coerceAtMost(n - 1)).let { true }
                        },
                        CustomAccessibilityAction(tableWord) { onOpenTable().let { true } },
                    )
                }
                .testTag(LEVEL_CHART_TAG),
        )
    }
}

/** The ▲ index of each counted mark: the 3-hour point nearest to it (marks before the window drop). */
internal fun doseIndices(series: List<Pair<Long, Double>>, doses: List<Long>): List<Int> {
    if (series.size < 2) return emptyList()
    val first = series.first().first
    val step = series[1].first - first
    return doses.map { ((it - first + step / 2) / step).toInt() }.filter { it in series.indices }.distinct()
}

/** The selected point's words: „חמישי 10.12, 13:00 · 2.4 מ״ג“. */
internal fun levelPointText(at: Long, value: Double, zone: ZoneId, locale: java.util.Locale, mg: String): String =
    "${pointDay(at, zone, locale)} · ${mgNumber(value, locale)} $mg"

/** A 3-hour point's day and time: „חמישי 10.12, 13:00“. */
internal fun pointDay(at: Long, zone: ZoneId, locale: java.util.Locale): String {
    val t = Instant.ofEpochMilli(at).atZone(zone)
    val day = t.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
    return "$day ${shortDate(t.toLocalDate())}, ${"%02d:%02d".format(t.hour, t.minute)}"
}

/** FR-MA72: 1 decimal, the locale's digits. */
internal fun mgNumber(value: Double, locale: java.util.Locale): String = String.format(locale, "%.1f", value)

/** FR-G05: the crosshair at the selected point (read while drawing, so a selection never rebuilds the model). */
private class Crosshair(
    private val selection: androidx.compose.runtime.State<Int?>,
    private val line: LineComponent,
) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        val i = selection.value ?: return
        line.drawVertical(context, canvasX(context, i), context.layerBounds.top, context.layerBounds.bottom)
    }
}

/** One day of 3-hour points (the scrub's haptic tick and TalkBack's previous / next step). */
internal const val POINTS_PER_DAY = 24 / app.kalil.core.med.DoseLevel.STEP_HOURS
private const val WEEK_POINTS = POINTS_PER_DAY * 7
private const val FILL = 0.12f
private const val GRID = 0.5f
private const val CROSSHAIR = 0.55f
private val PLOT = 196.dp
const val LEVEL_CHART_TAG = "med_level_chart"
