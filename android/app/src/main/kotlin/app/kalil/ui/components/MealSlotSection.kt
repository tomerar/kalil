package app.kalil.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.ui.theme.KalilTheme

/** 014 T673 (FR-V21): NOW = the open meal with nothing logged yet; its body is the `now` row. */
enum class MealSlotState { LOGGED, MISSED, UPCOMING, NOW }

/**
 * Meal-window header (name, time range, kcal) + entries, or a soft empty row (§8, ux-flows §2.5):
 * past window with nothing logged → "Not logged — snap or add"; future window → greyed "Later today".
 */
@Composable
fun MealSlotSection(
    title: String,
    timeRange: String,
    kcal: Int?,
    state: MealSlotState,
    modifier: Modifier = Modifier,
    onSnap: () -> Unit = {},
    /** Replaces "Snap" (and its camera icon) when the action isn't a photo — an earlier day (re-audit E-10). */
    snapLabel: String? = null,
    /** Shown in every state, under the section (003 T319: the Snack section's "Craving something?"). */
    footer: (@Composable () -> Unit)? = null,
    /** T405: the meal's select checkbox (selection mode), before the name. */
    headerStart: (@Composable () -> Unit)? = null,
    /** T406: the "+" (add to this meal), after the kcal. */
    headerEnd: (@Composable () -> Unit)? = null,
    /** 014 T673 (FR-V21): a chip after the name — the now meal's „עכשיו“. */
    badge: (@Composable () -> Unit)? = null,
    /** 014 T673 (FR-V21): the now meal's actions, its body in [MealSlotState.NOW]. */
    now: (@Composable () -> Unit)? = null,
    /** 014 T673 (FR-V21): a later meal on the timeline says „בהמשך“ on its heading's line (one compact row). */
    laterInline: Boolean = false,
    entries: @Composable () -> Unit = {},
) {
    val dim = state == MealSlotState.UPCOMING
    val inline = laterInline && dim
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(
                start = if (headerStart !=
                    null
                ) {
                    4.dp
                } else {
                    16.dp
                },
                end = if (headerEnd != null) 4.dp else 16.dp,
            )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            headerStart?.invoke()
            // O-1 (BUG-173): beside „העתק להיום“ and „+“ the meal's name broke mid-word („Breakfas/t“) — the actions go
            // under the heading, at the end, when beside them it would get < 60 % of the row.
            WordsAndAction(
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MealHeading(title, timeRange, kcal, dim, Modifier.weight(1f))
                        if (inline) LaterText(Modifier.padding(start = 8.dp))
                    }
                },
                {
                    if (badge != null || headerEnd != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            badge?.invoke()
                            headerEnd?.invoke()
                        }
                    }
                },
                Modifier.weight(1f),
                gap = 0.dp,
                stackGap = 0.dp,
            )
        }
        if (!inline) MealBody(state, onSnap, snapLabel, now ?: {}, entries)
        footer?.invoke()
    }
}

@Composable
private fun MealHeading(title: String, timeRange: String, kcal: Int?, dim: Boolean, modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        // At large font sizes the time range moves under the name as a whole — never split mid-number.
        FlowRow(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (dim) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically),
            )
            Text(
                ltr(timeRange),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = false,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
        if (kcal != null && kcal > 0) {
            Text(
                "${formatNumber(kcal)} ${stringResource(R.string.unit_kcal)}",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun MealBody(
    state: MealSlotState,
    onSnap: () -> Unit,
    snapLabel: String?,
    now: @Composable () -> Unit,
    entries: @Composable () -> Unit,
) {
    Column {
        when (state) {
            MealSlotState.LOGGED -> entries()
            MealSlotState.NOW -> now()
            MealSlotState.MISSED -> MissedLine(onSnap, snapLabel)
            MealSlotState.UPCOMING -> LaterText(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun LaterText(modifier: Modifier) {
    Text(
        stringResource(R.string.meal_later),
        style = MaterialTheme.typography.bodyMedium,
        // 013 review DS-9 (BUG-129): full onSurfaceVariant — 4.5:1 on every surface (was 3.8:1 at 70 %).
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * „Not logged — snap in Claude or add“ and its button. P5-03 (BUG-081): at 200 % text the button goes under the line —
 * beside it the line took 4–5 lines of a word or two.
 */
@Composable
private fun MissedLine(onSnap: () -> Unit, snapLabel: String?) {
    val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= STACK_FONT_SCALE
    val line: @Composable (Modifier) -> Unit = { m ->
        Text(
            stringResource(R.string.meal_not_logged),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = m,
        )
    }
    val button: @Composable () -> Unit = {
        TextButton(onClick = onSnap, modifier = Modifier.heightIn(min = 48.dp)) {
            if (snapLabel == null) Icon(Icons.Rounded.PhotoCamera, null)
            Text(snapLabel ?: stringResource(R.string.action_snap), modifier = Modifier.padding(start = 6.dp))
        }
    }
    if (stacked) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            line(Modifier.padding(top = 8.dp))
            button()
        }
    } else {
        // O-1 (BUG-173): under the line when beside the button it would get < 60 % of the row.
        WordsAndAction(
            { line(Modifier) },
            button,
            Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp),
            gap = 0.dp,
        )
    }
}

@KalilPreviews
@Composable
private fun MealSlotSectionPreview() = KalilTheme {
    MealSlotSection("Lunch", "12:30–14:00", null, MealSlotState.MISSED)
}
