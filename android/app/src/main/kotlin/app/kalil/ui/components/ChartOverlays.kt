package app.kalil.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.kalil.core.chart.ChartPoint
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerVisibilityListener
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import java.time.LocalDate

/** 016 FR-MA77 (A-16): one dose period behind the weight line — [start]..[end] inclusive, labelled [label]. */
@Immutable
data class ChartBand(val start: LocalDate, val end: LocalDate, val label: String)

/** 016 FR-MA77: each band as point indices (first..last inside it) with its label; bands outside [points] drop. */
internal fun bandSpans(points: List<ChartPoint>, bands: List<ChartBand>): List<Triple<Int, Int, String>> =
    bands.mapNotNull { b ->
        val first = points.indexOfFirst { !it.end.isBefore(b.start) }
        val last = points.indexOfLast { !it.start.isAfter(b.end) }
        if (first < 0 || last < first) null else Triple(first, last, b.label)
    }

/** 016 FR-MA77: the point index of each day in [days] (the point that holds it); days outside [points] drop. */
internal fun markIndices(points: List<ChartPoint>, days: List<LocalDate>): List<Int> = days.mapNotNull { d ->
    points.indexOfFirst { !d.isBefore(it.start) && !d.isAfter(it.end) }.takeIf { it >= 0 }
}.distinct()

/**
 * 016 FR-MA77 (plan §6.1): the dose periods — under the layers (as [BandDecoration]), from half a slot before the
 * first day to half a slot after the last, the medication container at 45 %, the label at the band's top start.
 * T736 design review DS-6: a label that does not fit its band is left out (the period's own line under the chart says
 * it), and a hairline in [edge] marks each dose change, so two periods never read as one.
 */
internal class DoseBandDecoration(
    private val spans: List<Triple<Int, Int, String>>,
    container: Color,
    private val label: com.patrykandpatrick.vico.compose.common.component.TextComponent,
    edge: Color = container,
) : Decoration {
    private val box = ShapeComponent(fill = Fill(container.copy(alpha = SOFT_ALPHA)))
    private val line = ShapeComponent(fill = Fill(edge))

    override fun drawUnderLayers(context: CartesianDrawingContext) {
        val b = context.layerBounds
        val half = context.layerDimensions.xSpacing / 2
        spans.forEach { (first, last, text) ->
            val left = (canvasX(context, first) - half).coerceIn(b.left, b.right)
            val right = (canvasX(context, last) + half).coerceIn(b.left, b.right)
            if (right <= left) return@forEach
            box.draw(context, left, b.top, right, b.bottom)
            if (first > 0) {
                val hair = with(context.density) { BAND_EDGE.toPx() }
                line.draw(context, left, b.top, left + hair, b.bottom)
            }
            if (label.getWidth(context, text) <= right - left) {
                label.draw(
                    context,
                    text,
                    left,
                    b.top,
                    Position.Horizontal.End,
                    Position.Vertical.Bottom,
                    maxWidth = (right - left).toInt(),
                )
            }
        }
    }

    override fun equals(other: Any?): Boolean = other is DoseBandDecoration && other.spans == spans

    override fun hashCode(): Int = spans.hashCode()
}

/** 016 FR-MA77 / FR-MA72: ▲ 6 dp in the medication accent on the time axis's base at each dose day. */
internal class DoseTickDecoration(private val indices: List<Int>, private val accent: Color) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        val size = with(context.density) { DOSE_TICK.toPx() }
        val bottom = context.layerBounds.bottom
        val paint = androidx.compose.ui.graphics.Paint().apply { color = accent }
        indices.forEach { i ->
            val x = canvasX(context, i)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, bottom - size)
                lineTo(x + size / 2, bottom)
                lineTo(x - size / 2, bottom)
                close()
            }
            context.canvas.drawPath(path, paint)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is DoseTickDecoration && other.indices == indices && other.accent == accent

    override fun hashCode(): Int = indices.hashCode()
}

internal val DOSE_TICK = 6.dp

/**
 * A-12 (FR-G05): Vico's marker shows only while the finger is down; this turns it into our selection — a press selects,
 * a drag follows, and a tap on the selected point (no drag) clears it. 016 T732: the level chart uses it too.
 */
internal class SelectListener(
    private val selectedState: androidx.compose.runtime.State<Int?>,
    private val selectState: androidx.compose.runtime.State<(Int?) -> Unit>,
) : CartesianMarkerVisibilityListener {
    private var startedOnSelected = false
    private var moved = false

    private fun index(targets: List<CartesianMarker.Target>) = targets.firstOrNull()?.x?.plotIndex()

    override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
        val i = index(targets) ?: return
        startedOnSelected = i == selectedState.value
        moved = false
        selectState.value(i)
    }

    override fun onUpdated(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
        val i = index(targets) ?: return
        if (i != selectedState.value) moved = true
        selectState.value(i)
    }

    override fun onHidden(marker: CartesianMarker) {
        // FR-G05: a tap on the selected day (no drag) clears it; otherwise the selection stays.
        if (startedOnSelected && !moved) selectState.value(null)
    }
}

/** The y of [value] on the canvas (the end axis's range), as Vico's `HorizontalBox` computes it. */
internal fun canvasY(context: CartesianDrawingContext, value: Double): Float {
    val r = context.ranges.getYRange(Axis.Position.Vertical.End)
    return context.layerBounds.bottom - ((value - r.minY) / r.length).toFloat() * context.layerBounds.height
}

/** The x of day [index] on the canvas (x step 1, from 0). */
internal fun canvasX(context: CartesianDrawingContext, index: Int): Float =
    context.layerBounds.left + context.layerDimensions.startPadding +
        ((index - context.ranges.minX) / context.ranges.xStep).toFloat() * context.layerDimensions.xSpacing -
        context.scroll

/** DS-6: the hairline at a dose change. */
private val BAND_EDGE = 1.dp
