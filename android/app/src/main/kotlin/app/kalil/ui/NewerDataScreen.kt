package app.kalil.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.data.DatabaseVersionGuard

/** G6: the data on this phone was written by a newer Kalil — say so, keep it safe, offer Export. Nothing else runs. */
@Composable
fun NewerDataScreen() {
    val context = LocalContext.current
    var exported by remember { mutableStateOf<Boolean?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                stringResource(R.string.newer_data_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.newer_data_body), style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = {
                    // 010 FR-L51: a private copy (WAL checkpointed), handed to the share sheet — never public storage.
                    val copy = DatabaseVersionGuard.exportCopy(context)
                    exported = copy != null &&
                        runCatching {
                            context.startActivity(
                                app.kalil.diagnostics.CrashLog.shareIntent(context, copy, "application/octet-stream")
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.isSuccess
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.newer_data_export)) }
            exported?.let {
                Text(stringResource(if (it) R.string.newer_data_exported else R.string.newer_data_export_failed))
            }
        }
    }
}
