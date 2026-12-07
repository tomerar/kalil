package app.kalil.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.data.DatabaseVersionGuard
import app.kalil.diagnostics.CrashLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** G6: the data on this phone was written by a newer Kalil — say so, keep it safe, offer Export. Nothing else runs. */
@Composable
fun NewerDataScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exported by remember { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            // R-4: a whole-window screen under edge-to-edge — the bars (a 3-button nav bar at 200 %) never cover it.
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 013 FR-B05 (placement-map row 49): SAFE — his data is kept. It scrolls now, so 200 % text still fits.
            app.kalil.ui.components.KalilBubble(
                app.kalil.ui.components.BubbleKind.SAFE,
                app.kalil.ui.components.BubbleSize.LARGE,
                Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally),
            )
            Text(
                stringResource(R.string.newer_data_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.newer_data_body), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = {
                    // 010 FR-L51: a private copy (WAL checkpointed), handed to the share sheet — never public storage.
                    // T596 L1: the copy is file I/O, so it runs on Dispatchers.IO; the share sheet opens back on main.
                    busy = true
                    scope.launch {
                        val copy = withContext(Dispatchers.IO) { DatabaseVersionGuard.exportCopy(context) }
                        exported = copy != null &&
                            runCatching {
                                context.startActivity(
                                    CrashLog.shareIntent(context, copy, "application/octet-stream")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }.isSuccess
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.newer_data_export)) }
            exported?.let {
                Text(stringResource(if (it) R.string.newer_data_exported else R.string.newer_data_export_failed))
            }
        }
    }
}
