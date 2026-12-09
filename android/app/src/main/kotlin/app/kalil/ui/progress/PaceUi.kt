package app.kalil.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartSeries
import app.kalil.core.target.GoalDate
import app.kalil.core.trend.Pace
import app.kalil.core.trend.WeightPace
import app.kalil.ui.components.CalcLink
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.STACK_FONT_SCALE
import app.kalil.ui.components.ltr
import app.kalil.ui.components.rangeTextRes
import app.kalil.ui.components.signedLtr
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** A summary tile: its label, its value and an optional line under it. */
internal class Tile(
    val label: String,
    val value: String,
    val detail: String? = null,
    /** 015 FR-D32: a „איך חישבתי“ button under the tile (the full view draws it). */
    val onHow: (() -> Unit)? = null,
    /** D15-04 (A-51): the whole tile is one ≥ 48 dp target (the date tile opens „איך חישבתי“). */
    val onTap: (() -> Unit)? = null,
)

/**
 * 015 FR-D32: „מאזן משוער“ — what he ate against the learned burn; „—“ before the first learned week, and „—“ with
 * `energy_no_days` when weeks are learned but no day of the range has both (D15-03, A-53).
 */
@Composable
internal fun energyTile(points: List<ChartPoint>, learned: List<Pair<LocalDate, Int>>, onHow: () -> Unit): Tile {
    val label = stringResource(R.string.energy_title)
    val b = ChartSeries.balance(points, learned)
        ?: return Tile(
            label,
            "—",
            stringResource(if (learned.isEmpty()) R.string.energy_needs else R.string.energy_no_days),
        )
    val delta = if (b.delta == 0) ltr("0") else signedLtr(String.format(locale(), "%+,d", b.delta).replace('-', '−'))
    val eat = ltr(String.format(locale(), "%,d", Math.round(b.intake)))
    val burn = ltr(String.format(locale(), "%,d", Math.round(b.burn)))
    return Tile(
        label,
        stringResource(R.string.energy_value, delta),
        stringResource(R.string.energy_detail, eat, burn),
        onHow,
    )
}

/** 015 FR-D21 (A-3): „קצב“ — the signed kg a week and the share of his weight; with no pace, what's still needed. */
@Composable
internal fun paceTile(pace: Pace?): Tile {
    val label = stringResource(R.string.pace_title)
    return when (pace) {
        is Pace.Known -> Tile(
            label,
            stringResource(R.string.pace_value, paceNumber(pace.kgPerWeek)),
            // DS-1: the percent sign inside the number's isolate („0.5%“, never „%0.5“ in Hebrew).
            stringResource(R.string.pace_pct, ltr(oneDecimal(abs(pace.percentPerWeek)) + "%")),
        )
        is Pace.NotEnough -> Tile(label, "—", needsLine(pace.weighInsNeeded, pace.daysNeeded, forDate = false))
        // DS-3 (FR-D21): no trend at all yet — a missing pace still says what is needed.
        null -> Tile(label, "—", needsLine(WeightPace.MIN_WEIGH_INS, WeightPace.MIN_SPREAD_DAYS, forDate = false))
    }
}

/**
 * The pace in kg a week, signed with a real minus (U+2212), to 0.1. D15-01 (A-52): slower than [GoalDate.MOVING_KG]
 * reads 0.0 — the same rule that makes the date line say „המגמה לא יורדת“.
 */
@Composable
internal fun paceNumber(kgPerWeek: Double): String {
    val rounded = kotlin.math.round(kgPerWeek * TENTHS) / TENTHS
    if (!GoalDate.moving(kgPerWeek)) return ltr(oneDecimal(0.0))
    return signedLtr(String.format(locale(), "%+.1f", rounded).replace('-', '−'))
}

/**
 * 015 FR-D22, FR-D23 (A-30): under the weight chart, inside the card — the projected date or why there is none, then
 * the too-fast line in the weight area's text colour (never red, no icon).
 */
@Composable
internal fun GoalDateLines(
    state: ProgressUiState,
    modifier: Modifier = Modifier,
    /** FR-D24 (A-45): the sheet's „איך קליל מחשב“ link; null = no link (previews, tests). */
    onOpenMethod: (() -> Unit)? = null,
) {
    val date = goalDateText(state.goalDate, state.goalKg, state.today)
    if (date == null && !state.paceTooFast) return
    val color = KalilTheme.area.weight.text
    val pace = state.pace as? Pace.Known
    var how by rememberSaveable { mutableStateOf(false) }
    Column(modifier.testTag(GOAL_DATE_TAG), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        date?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = color) }
        if (state.paceTooFast) {
            Text(
                stringResource(R.string.pace_fast, ltr("1%")),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
        // FR-D24: the sheet needs his numbers, so the button shows only with a known pace.
        if (pace != null && state.goalDate != GoalDate.None) {
            TextButton(onClick = { how = true }, modifier = Modifier.heightIn(min = 48.dp).testTag(HOW_PACE_TAG)) {
                Text(stringResource(R.string.how_calculated))
            }
        }
    }
    if (how && pace != null) HowPaceSheet(pace, state.goalDate, state.goalKg, onOpenMethod) { how = false }
}

/** FR-D24 (P18): „איך חישבתי“ — built from his own numbers; the capped line only when the date used the cap. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun HowPaceSheet(
    pace: Pace.Known,
    goalDate: GoalDate,
    goalKg: Double?,
    onOpenMethod: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val body = MaterialTheme.typography.bodyLarge
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(HOW_SHEET_TAG)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.how_calculated),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(
                    R.string.how_pace_1,
                    ltr(oneDecimal(pace.trendStart)),
                    ltr(oneDecimal(pace.trendNow)),
                    signedTwo(pace.kgPerWeek),
                ),
                style = body,
            )
            if (goalDate is GoalDate.OnDate && goalKg != null && goalDate.weeks > 0) {
                // R-2: the numbers come from GoalDate (:core); the sheet only formats them.
                Text(
                    stringResource(
                        R.string.how_pace_2,
                        ltr(oneDecimal(goalDate.kgLeft)),
                        ltr(oneDecimal(goalKg)),
                        ltr(String.format(locale(), "%.2f", goalDate.kgPerWeekUsed)),
                        ltr(oneDecimal(goalDate.weeks)),
                    ),
                    style = body,
                )
            }
            if (goalDate is GoalDate.OnDate && goalDate.capped) {
                Text(stringResource(R.string.how_pace_capped, ltr("1%")), style = body)
            }
            Text(
                stringResource(R.string.how_pace_note),
                style = body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            onOpenMethod?.let { open ->
                CalcLink({
                    onDismiss()
                    open()
                })
            }
        }
    }
}

/** FR-D14 (`chart_a11y_weight`): range, trend now, the change, the pace (if any), the date line or its fallback. */
@Composable
internal fun weightA11y(state: ProgressUiState, range: ChartRange, points: List<ChartPoint>): String {
    val s = ChartSeries.weightSummary(points)
    val pace = (state.pace as? Pace.Known)?.let { stringResource(R.string.pace_a11y, paceNumber(it.kgPerWeek)) }
    val date = goalDateText(state.goalDate, state.goalKg, state.today)?.let { "$it." }
    return stringResource(
        R.string.chart_a11y_weight,
        stringResource(rangeTextRes(range)),
        s.trendNow?.let { kg(it) } ?: "—",
        s.change?.let { signedKg(it) } ?: "—",
        pace.orEmpty(),
        date.orEmpty(),
    ).trim()
}

/**
 * FR-D25: the Weight full view's six tiles — trend now, change in the range, „קצב“, „תאריך משוער“ (omitted when there
 * is no date to give: MAINTENANCE, no goal, no trend), weigh-ins and the lowest.
 */
@Composable
internal fun weightTiles(
    state: ProgressUiState,
    points: List<ChartPoint>,
    /** D15-04 (A-51): opens „איך חישבתי“ — passed only for OnDate and Far with a known pace. */
    onHowDate: (() -> Unit)? = null,
): List<Tile> {
    val s = ChartSeries.weightSummary(points)
    val title = stringResource(R.string.goal_date_title)
    // D15-04 (A-51): short states for a tile; the date's words and numbers take the paragraph's direction.
    val dateTile = when (val d = state.goalDate) {
        GoalDate.None -> null
        is GoalDate.OnDate -> Tile(title, goalDay(d.day, state.today ?: d.day, locale()), onTap = onHowDate)
        GoalDate.Far -> Tile(title, "—", stringResource(R.string.goal_date_far), onTap = onHowDate)
        GoalDate.Reached -> Tile(title, stringResource(R.string.goal_date_reached))
        GoalDate.NotDown, is GoalDate.NotEnough -> Tile(title, "—", stringResource(R.string.goal_date_none_short))
    }
    return listOfNotNull(
        Tile(stringResource(R.string.full_trend_now), s.trendNow?.let { kg(it) } ?: "—"),
        Tile(stringResource(R.string.full_change), s.change?.let { minusKg(it) } ?: "—"),
        paceTile(state.pace),
        dateTile,
        Tile(stringResource(R.string.full_weighins), ltr(s.weighIns.toString())),
        Tile(stringResource(R.string.full_lowest), s.lowest?.let { kg(it) } ?: "—"),
    )
}

/** A change in kg, signed with U+2212 like the pace tile (DS-2: the 7-day, 30-day and range-change tiles). */
@Composable
internal fun minusKg(v: Double): String =
    signedLtr(String.format(locale(), "%+.1f", v).replace('-', '−')) + " " + stringResource(R.string.unit_kg)

/**
 * Tiles two by two, equal height in a row; one column at 150 % font and up (T479 F32 E1; 015 FR-D25: the full view
 * stacks too now).
 */
@Composable
internal fun TileGrid(tiles: List<Tile>, tile: @Composable (Tile, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
            tiles.forEach { tile(it, Modifier.fillMaxWidth()) }
        } else {
            tiles.chunked(2).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                ) {
                    row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
                    // An odd last tile keeps its half width.
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** The pace to 0.01 kg, signed with U+2212, for the sheet's arithmetic. */
@Composable
private fun signedTwo(v: Double): String =
    signedLtr(String.format(locale(), "%+.2f", v).replace('-', '−'))

/** The line for each [GoalDate] state; null for [GoalDate.None] (no line). */
@Composable
internal fun goalDateText(goalDate: GoalDate, goalKg: Double?, today: LocalDate?): String? = when (goalDate) {
    is GoalDate.OnDate -> stringResource(
        R.string.goal_date_line,
        goalKg?.let { ltr(oneDecimal(it)) + " " + stringResource(R.string.unit_kg) }.orEmpty(),
        goalDay(goalDate.day, today ?: goalDate.day, locale()),
    )
    GoalDate.Far -> stringResource(R.string.goal_date_far)
    GoalDate.NotDown -> stringResource(R.string.goal_date_not_down)
    is GoalDate.NotEnough -> needsLine(goalDate.weighInsNeeded, goalDate.daysNeeded, forDate = true)
    GoalDate.Reached -> stringResource(R.string.goal_date_reached)
    GoalDate.None -> null
}

/** FR-D21: weigh-ins when any are missing, otherwise days. */
@Composable
private fun needsLine(weighIns: Int, days: Int, forDate: Boolean): String = when {
    weighIns > 0 -> pluralStringResource(
        if (forDate) R.plurals.goal_date_needs_weighins else R.plurals.pace_needs_weighins,
        weighIns,
        weighIns,
    )
    else -> pluralStringResource(
        if (forDate) R.plurals.goal_date_needs_days else R.plurals.pace_needs_days,
        days,
        days,
    )
}

/** FR-D22: "day + month" in his language; the year only when it isn't this year's. */
internal fun goalDay(day: LocalDate, today: LocalDate, locale: Locale): String {
    val hebrew = locale.language == "iw" || locale.language == "he"
    val pattern = when {
        hebrew && day.year == today.year -> "d 'ב'MMMM"
        hebrew -> "d 'ב'MMMM yyyy"
        day.year == today.year -> "MMMM d"
        else -> "MMMM d, yyyy"
    }
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun oneDecimal(v: Double) = String.format(locale(), "%.1f", v)

internal const val GOAL_DATE_TAG = "goal_date_lines"
internal const val HOW_PACE_TAG = "how_pace"
internal const val HOW_SHEET_TAG = "how_pace_sheet"
private const val TENTHS = 10.0
