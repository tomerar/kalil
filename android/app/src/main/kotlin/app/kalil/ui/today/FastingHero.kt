package app.kalil.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.habits.FastHistoryItem
import app.kalil.core.habits.FastResult
import app.kalil.core.habits.FastState
import app.kalil.core.model.FastKind
import app.kalil.ui.components.FastingTimer
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.StreakChip
import app.kalil.ui.components.ltr
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** DR-33: the running fast's id and its start/end as minutes of the day (for the hero's editable times). */
data class FastTimesUi(val id: String, val startMin: Int, val endMin: Int)

/** DR-05: one fast in the history, with the local day it started on. */
data class FastHistoryRow(val day: LocalDate, val item: FastHistoryItem)

/** DR-05 / T463: the fast history Today's hero and Progress show, newest first (D-55/D-57 rules live in :core). */
fun fastHistoryRows(
    plan: app.kalil.core.habits.FastingPlan,
    logs: List<app.kalil.data.entity.FastLogEntity>,
    zone: java.time.ZoneId,
    nowMillis: Long,
): List<FastHistoryRow> =
    app.kalil.core.habits.FastHistory.of(app.kalil.habits.HabitsRepository.rows(logs), plan, zone, nowMillis).map {
        FastHistoryRow(java.time.Instant.ofEpochMilli(it.startAt).atZone(zone).toLocalDate(), it)
    }

private const val HOUR = 60

/**
 * DR-33 (ux-flows §2 hero split, §7): while fasting, the hero is the fasting timer (start side) — editable start and
 * end, End fast, the fasting streak and the fast history (DR-05) — next to the kcal ring (end side).
 */
@Composable
fun FastingSplitHero(
    state: FastState.Fasting,
    times: FastTimesUi?,
    streak: Int,
    history: List<FastHistoryRow>,
    fast: FastActions?,
    modifier: Modifier = Modifier,
    ring: @Composable () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val planned = state.fastedMin + state.opensInMin
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        FastingTimer(
            progress = if (planned <= 0) 1f else state.fastedMin.toFloat() / planned,
            phase = stringResource(R.string.live_fasting_title),
            elapsed = hm(state.fastedMin),
            planned = hm(planned),
            startTime = clock(times?.startMin),
            endTime = clock(times?.endMin),
            modifier = Modifier.weight(1f),
            size = 120.dp,
            onEditStart = if (times != null && fast != null) ({ picking = START }) else null,
            onEditEnd = if (times != null && fast != null) ({ picking = END }) else null,
        )
        // The end side: the kcal ring, then the fast's actions — both sides fit the fixed hero height (F15 G2).
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ring()
            if (fast?.editRefused == true) {
                Text(
                    stringResource(R.string.fast_edit_refused),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (streak > 0) {
                // T478 (A-7): the fast streak keeps a fasts unit and is not a button (no freeze rule for fasts).
                StreakChip(
                    streak,
                    freezeAvailable = false,
                    unitText = pluralStringResource(R.plurals.fast_streak_short, streak, streak),
                    label = pluralStringResource(R.plurals.fast_streak_cd, streak, streak),
                )
            }
            if (fast != null) FastButton(state, fast)
            TextButton(onClick = { showHistory = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.fast_history_title))
            }
        }
    }
    val editing = picking
    if (editing != null && times != null && fast != null) {
        TimeDialog(if (editing == START) times.startMin else times.endMin, onDismiss = { picking = null }) {
            if (editing == START) fast.onEditStart(it) else fast.onEditEnd(it)
            picking = null
        }
    }
    if (showHistory) FastHistorySheet(history, onDismiss = { showHistory = false })
}

/** DR-05: the fast history — planned vs actual, newest first, neutral words (Constitution IV). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FastHistorySheet(history: List<FastHistoryRow>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.fast_history_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (history.isEmpty()) {
                Text(stringResource(R.string.fast_history_empty), style = MaterialTheme.typography.bodyLarge)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(history, key = { it.item.id }) { FastHistoryLine(it) }
            }
        }
    }
}

@Composable
private fun FastHistoryLine(row: FastHistoryRow) {
    val locale = LocalConfiguration.current.locales[0]
    val day = row.day.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
    val result = stringResource(
        when (row.item.outcome) {
            FastResult.RUNNING -> R.string.fast_result_running
            FastResult.COMPLETED -> R.string.fast_result_completed
            FastResult.BROKEN -> R.string.fast_result_broken
            FastResult.ENDED -> R.string.fast_result_ended
        },
    )
    val early = if (row.item.kind == FastKind.EARLY) " · " + stringResource(R.string.fast_kind_early) else ""
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text("$day · $result$early", style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.fast_history_row, ltr(hm(row.item.actualMin)), ltr(hm(row.item.plannedMin))),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val START = "start"
private const val END = "end"

/** "13:20" — hours and minutes of a duration. */
private fun hm(minutes: Int): String = "%d:%02d".format(java.util.Locale.ROOT, minutes / HOUR, minutes % HOUR)

/** "20:00" — a minute of the day; "–" when unknown. */
private fun clock(minuteOfDay: Int?): String =
    minuteOfDay?.let { "%02d:%02d".format(java.util.Locale.ROOT, it / HOUR, it % HOUR) } ?: "–"

@KalilPreviews
@Composable
private fun FastingSplitHeroPreview() = KalilTheme {
    FastingSplitHero(
        FastState.Fasting(opensInMin = 190, fastedMin = 790),
        FastTimesUi("f", 20 * HOUR, 12 * HOUR),
        streak = 4,
        history = emptyList(),
        fast = FastActions(),
    ) { Text("ring") }
}
