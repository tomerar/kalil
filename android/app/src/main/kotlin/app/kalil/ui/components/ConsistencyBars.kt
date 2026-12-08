package app.kalil.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.day.WeekBar
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 008 FR-E62 „ימים עם רישום“: 8 weekly bars, oldest first — one neutral data colour, the number on each bar, no
 * thresholds and no red (dataviz: one series, no legend, a 2 dp gap, 4 dp rounded data-ends on the baseline). This
 * week is drawn in progress (a lighter fill with an outline); paused days are said under the date. TalkBack reads the
 * eight numbers as one list.
 */
@Composable
fun ConsistencyBars(bars: List<WeekBar>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val fmt = DateTimeFormatter.ofPattern("d/M", LocalConfiguration.current.locales[0])
    val spoken = bars.map { b ->
        val week = stringResource(R.string.consistency_bar_week, b.weekStart.format(fmt))
        val days = pluralStringResource(R.plurals.consistency_bar_cd, b.days, b.logged, b.days)
        val paused = if (b.paused >
            0
        ) {
            ", " + pluralStringResource(R.plurals.consistency_paused, b.paused, b.paused)
        } else {
            ""
        }
        val now = if (b.inProgress) ", " + stringResource(R.string.consistency_in_progress) else ""
        "$week: $days$paused$now"
    }
    // At large text 8 dates do not fit one line each (BUG-186): every other one, counted back from this week.
    val sparse = LocalDensity.current.fontScale > SPARSE_FONT && bars.size > SPARSE_FROM
    // BUG-186 (R-02): time runs left → right with this week on the right in both languages, as the charts.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = spoken.joinToString("; ")
            },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            bars.forEachIndexed { i, b ->
                Bar(b, color, fmt, labelled = !sparse || (bars.lastIndex - i) % 2 == 0, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Bar(
    b: WeekBar,
    color: androidx.compose.ui.graphics.Color,
    fmt: DateTimeFormatter,
    labelled: Boolean,
    modifier: Modifier,
) {
    val top = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    // T555 R8: the bar area is a fixed height whatever the font size, so bars stay proportional at 200 %; the
    // number sits above it and the labels below grow the row instead of squeezing the bars.
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "${b.logged}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.fillMaxWidth().height(BAR_AREA.dp), contentAlignment = Alignment.BottomCenter) {
            val fill = (b.logged.toFloat() / DAYS).coerceIn(0f, 1f)
            val bar = Modifier.padding(
                horizontal = 6.dp,
            ).fillMaxWidth().height((BAR_AREA * fill).dp.coerceAtLeast(2.dp))
            Box(
                if (b.inProgress) {
                    bar.border(1.dp, color, top).background(color.copy(alpha = IN_PROGRESS_ALPHA), top)
                } else {
                    bar.background(color, top)
                },
            )
        }
        // One line, never „25/1 / 0“; a sparse label may spread over its unlabelled neighbours' room.
        Text(
            if (labelled) b.weekStart.format(fmt) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(unbounded = true),
        )
        if (b.paused > 0) {
            Text(
                stringResource(R.string.consistency_paused_short, b.paused),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.wrapContentWidth(unbounded = true),
            )
        }
    }
}

private const val DAYS = 7
private const val BAR_AREA = 96
private const val IN_PROGRESS_ALPHA = 0.35f

/** Above this font scale 8 week dates („25/10“) no longer fit a bar's width each (BUG-186). */
private const val SPARSE_FONT = 1.15f
private const val SPARSE_FROM = 4

@KalilPreviews
@Composable
private fun ConsistencyBarsPreview() = KalilTheme {
    val start = LocalDate.of(2026, 10, 11)
    ConsistencyBars(
        List(8) { i -> WeekBar(start.plusWeeks(i.toLong()), (i * 3) % 8, if (i == 2) 2 else 0, 7, i == 7) },
    )
}
