package app.kalil.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.claude.SnapLoop
import app.kalil.core.claude.LoopRecord
import app.kalil.core.claude.LoopRoute
import app.kalil.core.claude.SnapLoopStats
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One route's numbers: the median ("בדרך כלל", A-18) and the last seven, newest first. */
data class RouteStats(val medianMs: Long, val lastSeven: List<LoopRecord>)

/** 005 T473 (A-1): what Settings › About › Diagnostics shows. Empty routes are absent (no zeros posing as data). */
data class DiagnosticsUiState(
    val routes: Map<LoopRoute, RouteStats> = emptyMap(),
    val cravings: Int = 0,
    val handoffWorked: Boolean? = null,
    /** P-05: the inputs of the report — the text itself is built only when he taps Share report. */
    val events: List<app.kalil.core.claude.LoopEvent> = emptyList(),
    val handoffOn: Boolean = false,
)

@HiltViewModel
class DiagnosticsViewModel
    @Inject
    constructor(private val local: DeviceLocalStore, private val loop: SnapLoop, private val clock: DayClock) :
    ViewModel() {
        val state: StateFlow<DiagnosticsUiState> = local.changes
            .map { diagnosticsOf(loop.events(), clock.nowMillis(), local.handoffWorked(), local.handoffEnabled()) }
            .flowOn(kotlinx.coroutines.Dispatchers.IO) // R2-08: file reads off Main
            .catch { emit(DiagnosticsUiState()) } // R2-08: a broken store shows the calm empty state, never a crash
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), DiagnosticsUiState())

        /** A-1, P-05: the plain-text report, built on his tap only. */
        fun report(s: DiagnosticsUiState): String =
            SnapLoopStats.report(s.events, clock.nowMillis(), s.handoffWorked, s.handoffOn)

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

internal fun diagnosticsOf(
    events: List<app.kalil.core.claude.LoopEvent>,
    now: Long,
    worked: Boolean?,
    handoffOn: Boolean,
): DiagnosticsUiState {
    val loops = SnapLoopStats.loops(events)
    val routes = LoopRoute.entries.mapNotNull { route ->
        SnapLoopStats.median(loops, route)?.let { route to RouteStats(it, SnapLoopStats.lastSeven(loops, route)) }
    }.toMap()
    return DiagnosticsUiState(
        routes = routes,
        cravings = SnapLoopStats.cravings(events, now),
        handoffWorked = worked,
        events = events,
        handoffOn = handoffOn,
    )
}

/** How the report is shared; tests provide their own. Plain text through the chooser, only on his tap (A-1). */
val LocalShareReport = staticCompositionLocalOf<(Context, String) -> Unit> {
    { context, text ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching {
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
fun DiagnosticsSection(viewModel: DiagnosticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val share = LocalShareReport.current
    DiagnosticsBlock(state, onShare = { share(context, viewModel.report(state)) })
}

/** Stateless (screenshots): the loop per route, the craving count, the "זה עבד?" answer, Share report. */
@Composable
fun DiagnosticsBlock(state: DiagnosticsUiState, onShare: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.diag_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        if (state.routes.isEmpty()) {
            Text(stringResource(R.string.diag_empty), style = MaterialTheme.typography.bodyMedium)
        }
        state.routes.forEach { (route, stats) ->
            val name = stringResource(
                if (route == LoopRoute.HANDOFF) R.string.diag_route_handoff else R.string.diag_route_clipboard,
            )
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.diag_usually, duration(stats.medianMs)),
                style = MaterialTheme.typography.bodyLarge,
            )
            stats.lastSeven.forEach {
                Text(
                    pluralStringResource(
                        R.plurals.diag_loop_row,
                        it.kalilEvents,
                        duration(it.durationMs),
                        it.kalilEvents,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.cravings > 0) { // F33 R1: no zero posing as data
            Text(
                pluralStringResource(R.plurals.diag_cravings, state.cravings, state.cravings),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        state.handoffWorked?.let {
            Text(
                stringResource(if (it) R.string.diag_worked_yes else R.string.diag_worked_no),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            stringResource(R.string.diag_private),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onShare, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.diag_share))
        }
    }
}

@Composable
private fun duration(ms: Long): String =
    SnapLoopStats.minutesSeconds(ms).let { (m, s) -> stringResource(R.string.diag_duration, m, s) }
