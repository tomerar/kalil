package app.kalil.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R

/**
 * DR-31 / T461: the last 7 days as a small line (drinks, weight, steps, workouts, quick exercises), oldest first.
 * Colour is never the only meaning: TalkBack reads all 7 values ([spoken], a missing day = "none") through [cdRes]
 * (one `%1$s` for the list). A null day is skipped — the line joins the days around it. In Hebrew time runs
 * right→left (the newest day at the start side), like the rest of the RTL layout.
 */
@Composable
fun WeekSparkline(
    values: List<Double?>,
    spoken: List<String?>,
    color: Color,
    cdRes: Int,
    modifier: Modifier = Modifier,
    /** false = the line spans the week's own min…max (weight); true = 0…max (amounts and counts). */
    fromZero: Boolean = true,
    /** 32 dp inside the drinks card; taller in a tile's own sheet, where it is the main content. */
    height: androidx.compose.ui.unit.Dp = 32.dp,
) {
    val none = stringResource(R.string.week_none)
    val description = stringResource(cdRes, spoken.joinToString(", ") { it ?: none })
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        Text(
            stringResource(R.string.drinks_week),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(Modifier.fillMaxWidth().height(height).padding(vertical = 4.dp)) {
            val points = sparkPoints(values, size, rtl, fromZero)
            val stroke = 3.dp.toPx()
            points.filterNotNull().zipWithNext { a, b -> drawLine(color, a, b, stroke, cap = StrokeCap.Round) }
            // Every measured day gets a dot (a single weigh-in still shows); the newest one is larger.
            points.forEach { p -> p?.let { drawCircle(color, 2.dp.toPx(), it) } }
            points.lastOrNull()?.let { drawCircle(color, 4.dp.toPx(), it) }
        }
    }
}

/**
 * Where each day sits in a [size] box: index 0 (oldest) at the start side — the left in English, the right in Hebrew
 * ([rtl]). Null days have no point. [fromZero] = the bottom is 0, else the lowest value of the week.
 */
internal fun sparkPoints(values: List<Double?>, size: Size, rtl: Boolean, fromZero: Boolean = true): List<Offset?> {
    val present = values.filterNotNull()
    if (present.isEmpty()) return values.map { null }
    val top = present.max()
    val bottom = if (fromZero) minOf(0.0, present.min()) else present.min()
    val span = (top - bottom).takeIf { it > 0 } ?: 1.0
    val step = if (values.size > 1) size.width / (values.size - 1) else 0f
    return values.mapIndexed { i, v ->
        v?.let {
            val x = i * step
            // A flat week sits in the middle (weight) or on the floor (all zero amounts).
            val level = when {
                top != bottom -> (it - bottom) / span
                fromZero -> 0.0
                else -> MIDDLE
            }
            Offset(if (rtl) size.width - x else x, (size.height * (1 - level)).toFloat())
        }
    }
}

private const val MIDDLE = 0.5
