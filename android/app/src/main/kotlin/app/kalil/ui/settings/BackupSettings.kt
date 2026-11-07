package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.backup.RestoreMode
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Settings › Backups (T033, FR-014, FR-072): status per layer, back up now, export, import. */
@Composable
fun BackupSettingsSection(onMessage: (String) -> Unit, viewModel: BackupSettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val exporter =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.export(uri)
        }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickedImport(uri)
    }
    val messageText = state.message?.let { messageText(it) }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            onMessage(messageText)
            viewModel.messageShown()
        }
    }
    val today = java.time.LocalDate.now().toString()
    BackupSettingsContent(
        state = state,
        onBackUpNow = viewModel::backUpNow,
        onExport = { exporter.launch("kalil-export-$today.json") },
        onImport = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        onConfirmImport = viewModel::confirmImport,
    )
}

@Composable
fun BackupSettingsContent(
    state: BackupSettingsUiState,
    onBackUpNow: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmImport: (RestoreMode?) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_backups),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LayerRow(
            stringResource(R.string.backup_layer_folder),
            when {
                state.folderName == null -> stringResource(R.string.backup_folder_missing)
                state.lastError != null -> stringResource(R.string.backup_folder_error, state.lastError)
                state.lastFolderBackup != null ->
                    stringResource(
                        R.string.backup_last_success,
                        state.folderName,
                        ltr(formatTime(state.lastFolderBackup)),
                    )
                else -> stringResource(R.string.backup_never, state.folderName)
            },
        )
        LayerRow(stringResource(R.string.backup_layer_auto), stringResource(R.string.backup_auto_status))
        LayerRow(stringResource(R.string.backup_layer_github), stringResource(R.string.backup_github_soon))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBackUpNow, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.backup_now))
            }
            OutlinedButton(onClick = onExport, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.backup_export))
            }
            OutlinedButton(onClick = onImport, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.backup_import))
            }
        }
    }
    state.pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = { onConfirmImport(null) },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = {
                Text(stringResource(R.string.backup_import_body, ltr(formatIso(pending.exportedAt)), pending.records))
            },
            confirmButton = {
                TextButton(onClick = {
                    onConfirmImport(RestoreMode.MERGE)
                }) { Text(stringResource(R.string.onb_merge)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    onConfirmImport(RestoreMode.REPLACE)
                }) { Text(stringResource(R.string.onb_replace)) }
            },
        )
    }
}

@Composable
private fun LayerRow(title: String, status: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun messageText(message: BackupMessage): String = stringResource(
    when (message) {
        BackupMessage.BACKED_UP -> R.string.backup_msg_done
        BackupMessage.BACKUP_FAILED -> R.string.backup_msg_failed
        BackupMessage.EXPORTED -> R.string.backup_msg_exported
        BackupMessage.EXPORT_FAILED -> R.string.backup_msg_export_failed
        BackupMessage.IMPORTED -> R.string.backup_msg_imported
        BackupMessage.IMPORT_FAILED -> R.string.backup_msg_import_failed
        BackupMessage.NO_FOLDER -> R.string.backup_folder_missing
    },
)

@Composable
private fun formatTime(epochMillis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
}

@Composable
private fun formatIso(iso: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return runCatching {
        OffsetDateTime.parse(
            iso,
        ).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
    }.getOrDefault(iso)
}

@KalilPreviews
@Composable
private fun BackupSettingsPreview() = KalilTheme {
    BackupSettingsContent(
        BackupSettingsUiState(
            folderName = "Documents/Kalil",
            lastFolderBackup = 1_762_500_000_000L,
        ),
        {
        },
        {},
        {},
        {},
    )
}
