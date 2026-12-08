package app.kalil.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.target.GoalDate
import app.kalil.core.trend.Pace
import app.kalil.ui.components.ltr
import app.kalil.ui.components.signedLtr
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** A summary tile: its label, its value and an optional line under it. */
internal class Tile(val label: String, val value: String, val detail: String? = null)

/** 015 FR-D21 (A-3): „קצב“ — the signed kg a week and the share of his weight; with no pace, what's still needed. */
@Composable
internal fun paceTile(pace: Pace?): Tile {
    val label = stringResource(R.string.pace_title)
    return when (pace) {
        is Pace.Known -> Tile(
            label,
            stringResource(R.string.pace_value, paceNumber(pace.kgPerWeek)),
            stringResource(R.string.pace_pct, ltr(oneDecimal(abs(pace.percentPerWeek)))),
        )
        is Pace.NotEnough -> Tile(label, "—", needsLine(pace.weighInsNeeded, pace.daysNeeded, forDate = false))
        null -> Tile(label, "—")
    }
}

/** The pace in kg a week, signed with a real minus (U+2212), to 0.1 (−0.0 reads 0.0). */
@Composable
internal fun paceNumber(kgPerWeek: Double): String {
    val rounded = kotlin.math.round(kgPerWeek * TENTHS) / TENTHS
    if (rounded == 0.0) return ltr(oneDecimal(0.0))
    return signedLtr(String.format(locale(), "%+.1f", rounded).replace('-', '−'))
}

/**
 * 015 FR-D22, FR-D23 (A-30): under the weight chart, inside the card — the projected date or why there is none, then
 * the too-fast line in the weight area's text colour (never red, no icon).
 */
@Composable
internal fun GoalDateLines(state: ProgressUiState, modifier: Modifier = Modifier) {
    val date = goalDateText(state.goalDate, state.goalKg, state.today)
    if (date == null && !state.paceTooFast) return
    val color = KalilTheme.area.weight.text
    Column(modifier.testTag(GOAL_DATE_TAG), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        date?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = color) }
        if (state.paceTooFast) {
            Text(
                stringResource(R.string.pace_fast, ltr("1")),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
    }
}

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
private const val TENTHS = 10.0
