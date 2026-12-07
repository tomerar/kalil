package app.kalil.ui.corrupt

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.corrupt.CorruptRecovery
import app.kalil.diagnostics.CrashLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** 012 FR-W71: what the recovery screen shows. [canRestore] null = still looking for the latest backup. */
data class CorruptUiState(
    val canRestore: Boolean? = null,
    /** T634 R-4: no backup folder is chosen (else restore is off because no backup is from before the damage). */
    val noFolder: Boolean = false,
    /** T634 R-1: the kept copy may be shared (module off and readable); null = still checking — not offered. */
    val canShare: Boolean? = null,
    val busy: Boolean = false,
    val restoreFailed: Boolean = false,
    /** null = not shared yet; true = the share sheet opened; false = no copy could be shared. */
    val shared: Boolean? = null,
    /** The kept copy to hand to the share sheet (consumed by the route). */
    val shareFile: File? = null,
    /** Restored or started over: the app continues (the marker is cleared). */
    val done: Boolean = false,
)

sealed interface CorruptEvent {
    data object Restore : CorruptEvent

    data object Share : CorruptEvent

    /** „התחל מחדש“ confirmed in its dialog (the second confirmation, F70 R1). */
    data object StartOver : CorruptEvent

    data class Shared(val ok: Boolean) : CorruptEvent
}

@HiltViewModel
class CorruptDataViewModel
    @Inject
    constructor(private val recovery: CorruptRecovery) : ViewModel() {
        private val mutable = MutableStateFlow(CorruptUiState())
        val state: StateFlow<CorruptUiState> = mutable.asStateFlow()
        private var latest: CorruptRecovery.Latest? = null

        init {
            viewModelScope.launch {
                latest = runCatching { recovery.latest() }.getOrNull()
                val noFolder = runCatching { !recovery.hasFolder() }.getOrDefault(false)
                mutable.update { it.copy(canRestore = latest != null, noFolder = noFolder) }
            }
            viewModelScope.launch {
                val ok = runCatching { recovery.shareAllowed() }.getOrDefault(false)
                mutable.update { it.copy(canShare = ok) }
            }
        }

        fun onEvent(event: CorruptEvent) {
            when (event) {
                CorruptEvent.Restore -> busy {
                    val ok = latest?.let { recovery.restore(it) } == true
                    mutable.update { it.copy(restoreFailed = !ok, done = ok) }
                }
                CorruptEvent.Share -> busy {
                    if (mutable.value.canShare != true) return@busy // R-1: never while the module may be in the file
                    val file = recovery.shareFile()
                    mutable.update { it.copy(shareFile = file, shared = if (file == null) false else it.shared) }
                }
                CorruptEvent.StartOver -> busy {
                    recovery.startOver()
                    mutable.update { it.copy(done = true) }
                }
                is CorruptEvent.Shared -> mutable.update { it.copy(shareFile = null, shared = event.ok) }
            }
        }

        private fun busy(block: suspend () -> Unit) {
            if (mutable.value.busy) return
            mutable.update { it.copy(busy = true, restoreFailed = false) }
            viewModelScope.launch {
                try {
                    block()
                } finally {
                    mutable.update { it.copy(busy = false) }
                }
            }
        }
    }

/** MainActivity shows this instead of the app while the damage marker is set (A-2 c, A-3). */
@Composable
fun CorruptDataRoute(onRecovered: () -> Unit, viewModel: CorruptDataViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.shareFile) {
        val file = state.shareFile ?: return@LaunchedEffect
        // A-4 (D-93): one URI, a read grant, only when he asks — never public storage.
        val type = if (file.name.endsWith(".zip")) "application/zip" else "application/octet-stream"
        val ok = runCatching {
            context.startActivity(CrashLog.shareIntent(context, file, type).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        viewModel.onEvent(CorruptEvent.Shared(ok))
    }
    LaunchedEffect(state.done) { if (state.done) onRecovered() }
    CorruptDataScreen(state, viewModel::onEvent)
}

/** NewerDataScreen's layout (G6) with the recovery copy (FR-W71): restore, share a copy, start over. */
@Composable
fun CorruptDataScreen(state: CorruptUiState, onEvent: (CorruptEvent) -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var shareConfirm by rememberSaveable { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            // R-4: a whole-window screen under edge-to-edge — the bars (a 3-button nav bar at 200 %) never cover it.
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 013 FR-B05 (012 A-25): SAFE — the data is kept; OOPS once a restore failed. Decorative.
            val kind = if (state.restoreFailed) {
                app.kalil.ui.components.BubbleKind.OOPS
            } else {
                app.kalil.ui.components.BubbleKind.SAFE
            }
            app.kalil.ui.components.KalilBubble(
                kind,
                app.kalil.ui.components.BubbleSize.LARGE,
                Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally),
            )
            Text(
                stringResource(R.string.corrupt_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.corrupt_body), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = { onEvent(CorruptEvent.Restore) },
                enabled = state.canRestore == true && !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.corrupt_restore)) }
            if (state.canRestore == false) {
                Text(
                    stringResource(if (state.noFolder) R.string.corrupt_no_folder else R.string.corrupt_no_backup),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.restoreFailed) {
                Text(
                    stringResource(R.string.onb_fail_database),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            // T634 R-1 (D-79): offered only when the copy holds no medication data; it asks first (the whole file).
            if (state.canShare == true) {
                OutlinedButton(
                    onClick = { shareConfirm = true },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.corrupt_share)) }
            }
            state.shared?.let {
                Text(
                    stringResource(if (it) R.string.newer_data_exported else R.string.newer_data_export_failed),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            TextButton(
                onClick = { confirm = true },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.corrupt_start_over)) }
        }
    }
    if (shareConfirm) {
        AlertDialog(
            onDismissRequest = { shareConfirm = false },
            text = { Text(stringResource(R.string.corrupt_share_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    shareConfirm = false
                    onEvent(CorruptEvent.Share)
                }) { Text(stringResource(R.string.corrupt_share)) }
            },
            dismissButton = {
                TextButton(onClick = { shareConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.corrupt_start_over_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onEvent(CorruptEvent.StartOver)
                }) { Text(stringResource(R.string.corrupt_start_over)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
