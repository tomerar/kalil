package app.kalil.ui.onboarding

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.theme.KalilTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BackupFolderViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val restore: RestoreService,
    ) : ViewModel() {
        /** exportedAt of a backup already in the chosen folder (it will be preserved, never overwritten). */
        val existingBackup = MutableStateFlow<String?>(null)
        val folderChosen: StateFlow<Boolean> = settings.settings.map { it.backupFolderUri != null }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

        /** The chosen folder's name, shown back to him ("Chosen: Documents/Kalil ✓", U-O-14). */
        val folderUri: StateFlow<String?> = settings.settings.map { it.backupFolderUri }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val folderName: StateFlow<String?> = settings.settings.map { s ->
            s.backupFolderUri?.let { app.kalil.ui.settings.folderLabel(it) }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun onFolderPicked(uri: android.net.Uri) = viewModelScope.launch {
            val granted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            // N-10: without lasting access the folder would be cleared silently on the next start — say so instead.
            if (!granted) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(app.kalil.R.string.backup_folder_no_access),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
                return@launch
            }
            settings.setBackupFolder(uri.toString())
            existingBackup.value = (restore.scanFolder(uri.toString()) as? ScanResult.Found)?.backup?.meta?.exportedAt
        }

        /** Skip profile setup when this install already has a profile (e.g. Auto Backup restored it). */
        suspend fun hasProfile(): Boolean = settings.current().onboardingDone
    }

@Composable
fun BackupFolderRoute(
    onContinue: () -> Unit,
    onAlreadySetUp: () -> Unit,
    viewModel: BackupFolderViewModel = hiltViewModel(),
    onRestoreFolder: (String) -> Unit = {},
) {
    val uri by viewModel.folderUri.collectAsStateWithLifecycle()
    val chosen by viewModel.folderChosen.collectAsStateWithLifecycle()
    val name by viewModel.folderName.collectAsStateWithLifecycle()
    val existing by viewModel.existingBackup.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.onFolderPicked(uri)
    }
    BackupFolderScreen(
        chosen,
        existingBackupAt = existing,
        folderName = name,
        onPick = { picker.launch(app.kalil.ui.settings.DOCUMENTS_URI) },
        onContinue = { scope.launch { if (viewModel.hasProfile()) onAlreadySetUp() else onContinue() } },
        onRestoreExisting = { uri?.let(onRestoreFolder) },
    )
}

/** Onboarding step 2 (ux-flows §9): backup folder is required to continue (Constitution I). */
@Composable
fun BackupFolderScreen(
    folderChosen: Boolean,
    onPick: () -> Unit,
    onContinue: () -> Unit,
    existingBackupAt: String? = null,
    folderName: String? = null,
    onRestoreExisting: () -> Unit = {},
) {
    // Own surface: correct content color in dark theme without relying on a parent Scaffold.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BackupFolderScreenContent(folderChosen, existingBackupAt, onPick, onContinue, folderName, onRestoreExisting)
    }
}

@Composable
private fun BackupFolderScreenContent(
    folderChosen: Boolean,
    existingBackupAt: String?,
    onPick: () -> Unit,
    onContinue: () -> Unit,
    folderName: String? = null,
    onRestoreExisting: () -> Unit = {},
) {
    Column(
        // Re-audit R-16: at 200% font the buttons stay reachable.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.onb_folder_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.onb_folder_body), style = MaterialTheme.typography.bodyLarge)
        if (folderChosen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    folderName?.let { stringResource(R.string.onb_folder_chosen_named, it) }
                        ?: stringResource(R.string.onb_folder_chosen),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (existingBackupAt != null) {
            Text(
                stringResource(R.string.onb_folder_has_backup, localDate(existingBackupAt)), // re-audit E-16
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Re-audit R-06: the fix is a button, not "go back and find it again".
            Button(onClick = onRestoreExisting, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.onb_folder_restore_this))
            }
        }
        OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (folderChosen) R.string.onb_folder_change else R.string.onb_folder_pick))
        }
        Button(onClick = onContinue, enabled = folderChosen, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.action_continue))
        }
    }
}

private const val EXPORTED_DATE_LENGTH = 10 // yyyy-MM-dd

/** "7 Nov 2026" / "7 בנוב׳ 2026" instead of a raw 2026-11-07. */
@Composable
private fun localDate(iso: String): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return runCatching {
        java.time.LocalDate.parse(iso.take(EXPORTED_DATE_LENGTH))
            .format(
                java.time.format.DateTimeFormatter.ofLocalizedDate(
                    java.time.format.FormatStyle.MEDIUM,
                ).withLocale(locale),
            )
    }.getOrDefault(iso.take(EXPORTED_DATE_LENGTH))
}

@KalilPreviews
@Composable
private fun BackupFolderScreenPreview() = KalilTheme { BackupFolderScreen(folderChosen = true, {}, {}) }
