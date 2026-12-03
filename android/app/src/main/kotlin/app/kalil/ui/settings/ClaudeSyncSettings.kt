package app.kalil.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.backup.RestoreMode
import app.kalil.backup.ScanResult
import app.kalil.core.messages.DeliveryConfig
import app.kalil.core.sync.SyncState
import app.kalil.data.secrets.SecretKey
import app.kalil.data.secrets.SecretStore
import app.kalil.data.settings.SettingsStore
import app.kalil.sync.GitHubRestore
import app.kalil.sync.SyncService
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.LabeledSwitch
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.KalilTheme
import app.kalil.work.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClaudeSyncUiState(
    val repo: String = "",
    val tokenSet: Boolean = false,
    val sharePhotos: Boolean = true,
    val lastPush: Long? = null,
    val lastPull: Long? = null,
    val lastClaudeRun: Long? = null,
    val error: String? = null,
    val hourlyLimit: Int = 6,
    /** R02: the token's expiry date (yyyy-MM-dd) — reminders 14 and 3 days before. */
    val tokenExpiresOn: String? = null,
    /** D-54: derived from repo, a decryptable key and this install's adoption (SM-D-05, SM-D-06). */
    val syncState: SyncState = SyncState.NotConfigured,
    /** 009 FR-RX51: the GitHub restore says the module isn't in it — only to someone with the module on (P13). */
    val medModuleOn: Boolean = false,
)

/** Settings › Claude sync (T050): data repo, token (encrypted), share photos, sync times. */
@HiltViewModel
class ClaudeSyncViewModel
    @Inject
    constructor(
        private val settings: SettingsStore,
        private val secrets: SecretStore,
        private val scheduler: SyncScheduler,
        private val sync: SyncService,
        private val gitHub: GitHubRestore,
        private val medModule: app.kalil.med.ModuleState,
    ) : ViewModel() {
        val state: StateFlow<ClaudeSyncUiState> = combine(
            settings.settings,
            secrets.observeIsSet(SecretKey.GITHUB_TOKEN),
            sync.observeState(),
            medModule.enabled,
        ) {
            s,
            t,
            syncState,
            medOn,
            ->
            ClaudeSyncUiState(
                s.dataRepo.orEmpty(),
                t,
                s.sharePhotosWithClaude,
                s.lastPushAt,
                s.lastPullAt,
                s.lastClaudeRunAt,
                s.syncError,
                hourlyLimit = s.claudeHourlyLimit,
                tokenExpiresOn = s.tokenExpiresOn,
                syncState = syncState,
                medModuleOn = medOn,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ClaudeSyncUiState())

        fun save(repo: String, token: String) = viewModelScope.launch {
            settings.setDataRepo(GitHubRestore.normalizeRepo(repo).ifBlank { null })
            if (token.isNotBlank()) secrets.set(SecretKey.GITHUB_TOKEN, token)
            scheduler.syncNow()
        }

        fun removeToken() = viewModelScope.launch { secrets.clear(SecretKey.GITHUB_TOKEN) }

        fun setSharePhotos(on: Boolean) = viewModelScope.launch { settings.setSharePhotos(on) }

        fun syncNow() = scheduler.syncNow()

        /** GitHub already had data (review H1): bring it into this phone (merge keeps both), then sync. */
        fun restoreFromGitHub() = viewModelScope.launch {
            val repo = settings.current().dataRepo ?: return@launch
            val token = secrets.get(SecretKey.GITHUB_TOKEN) ?: return@launch
            val found = gitHub.scan(repo, token) as? ScanResult.Found
            if (found == null) {
                settings.recordSyncError(SyncService.ERROR_OFFLINE)
                return@launch
            }
            gitHub.restore(found.backup, RestoreMode.MERGE, repo, token)
            scheduler.syncNow()
        }

        /** Owner explicitly keeps this phone's data and overwrites what's on GitHub (git history keeps the old). */
        fun replaceGitHub() = viewModelScope.launch {
            sync.adoptAndReplace()
            scheduler.syncNow()
        }

        fun setHourlyLimit(limit: Int) = viewModelScope.launch { settings.setClaudeHourlyLimit(limit) }

        fun setTokenExpiry(date: String?) = viewModelScope.launch { settings.setTokenExpiry(date) }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun ClaudeSyncSection(viewModel: ClaudeSyncViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ClaudeSyncContent(
        state,
        viewModel::save,
        viewModel::removeToken,
        viewModel::setSharePhotos,
        viewModel::syncNow,
        viewModel::setHourlyLimit,
        viewModel::restoreFromGitHub,
        viewModel::replaceGitHub,
        viewModel::setTokenExpiry,
    )
}

@Composable
fun ClaudeSyncContent(
    state: ClaudeSyncUiState,
    onSave: (repo: String, token: String) -> Unit,
    onRemoveToken: () -> Unit,
    onSharePhotos: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onHourlyLimit: (Int) -> Unit = {},
    onRestoreFromGitHub: () -> Unit = {},
    onReplaceGitHub: () -> Unit = {},
    onTokenExpiry: (String?) -> Unit = {},
) {
    var repo by remember(state.repo) { mutableStateOf(state.repo) }
    var token by remember { mutableStateOf("") }
    val tokenFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_claude_sync),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        Text(
            stringResource(R.string.sync_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val context = androidx.compose.ui.platform.LocalContext.current
        val intents = app.kalil.ui.handoff.SystemIntents
        TextButton( // 010 FR-L11: the hourly review is advanced and owner-run — the guide, never a requirement
            onClick = { intents.launch(context, intents.reviewGuide()) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("sync_review_guide"),
        ) { Text(stringResource(R.string.sync_review_guide)) }
        // Re-audit R-04: the same 3 steps as the photo key — open GitHub (pre-filled), paste, automatic check.
        if (!state.tokenSet) ClaudeKeySteps(onPaste = { pasted -> token = pasted })
        OutlinedTextField(
            value = repo,
            onValueChange = { repo = it.trim() },
            label = { Text(stringResource(R.string.sync_repo_label)) },
            placeholder = { Text(ltr("your-name/kalil-data")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(if (state.tokenSet) R.string.sync_token_set else R.string.sync_token_missing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it.trim() },
            label = { Text(stringResource(R.string.sync_token_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().focusRequester(tokenFocus),
        )
        if (state.tokenSet) TokenExpiryRow(state.tokenExpiresOn, onTokenExpiry)
        LabeledSwitch(stringResource(R.string.sync_share_photos), state.sharePhotos, onSharePhotos)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onSave(repo, token) // step 3: saving checks the connection at once; the result shows below
                    token = ""
                },
                enabled = token.isNotBlank() || repo != state.repo,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_save)) }
            OutlinedButton(
                onClick = onSyncNow,
                enabled = state.tokenSet && state.repo.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.sync_now)) }
            if (state.tokenSet) {
                OutlinedButton(onClick = onRemoveToken, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.sync_remove_token))
                }
            }
        }
        when {
            // SM-D-06: a repo whose key is missing or unreadable — say so, with the fix.
            state.syncState == SyncState.TokenMissing -> TokenMissing { tokenFocus.requestFocus() }
            // SM-D-05: the choice stays until this phone adopts the repo, whatever a pull did meanwhile.
            state.syncState == SyncState.NeedsChoice && state.error == SyncService.ERROR_REMOTE_EXISTS ->
                RemoteExists(onRestoreFromGitHub, onReplaceGitHub, state.medModuleOn)
            state.error == null || state.error == SyncService.ERROR_REMOTE_EXISTS -> Unit
            else -> Text(
                stringResource(app.kalil.sync.syncErrorText(state.error)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        SyncTime(R.string.sync_last_push, state.lastPush)
        SyncTime(R.string.sync_last_pull, state.lastPull)
        SyncTime(R.string.sync_last_claude, state.lastClaudeRun)
        HourlyLimit(state.hourlyLimit, onHourlyLimit)
    }
}

@Composable
private fun TokenMissing(onFix: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.sync_error_token_missing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Button(onClick = onFix, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.sync_fix_token))
        }
    }
}

/** GitHub holds data this phone never restored: nothing is uploaded until the owner chooses. */
@Composable
private fun RemoteExists(onRestore: () -> Unit, onReplace: () -> Unit, medModuleOn: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.sync_remote_exists), style = MaterialTheme.typography.bodyMedium)
        if (medModuleOn) {
            Text(
                stringResource(R.string.med_github_restore_line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("med_github_line"),
            )
        }
        Button(onClick = onRestore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.sync_restore_merge))
        }
        OutlinedButton(onClick = onReplace, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.sync_replace_github))
        }
    }
}

/** FR-083: Claude notifications per hour, 1–10 (the intensity setting scales it). */
@Composable
private fun HourlyLimit(limit: Int, onChange: (Int) -> Unit) {
    val text = pluralStringResource(R.plurals.sync_hourly_limit, limit, formatNumber(limit))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = { onChange(limit - 1) }, enabled = limit > 1) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.sync_limit_less))
        }
        IconButton(onClick = { onChange(limit + 1) }, enabled = limit < DeliveryConfig.MAX_LIMIT) {
            Icon(Icons.Rounded.Add, stringResource(R.string.sync_limit_more))
        }
    }
}

@Composable
private fun SyncTime(label: Int, at: Long?) {
    Text(
        stringResource(label, at?.let { formatTime(it) } ?: stringResource(R.string.sync_never)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@KalilPreviews
@Composable
private fun ClaudeSyncPreview() = KalilTheme {
    ClaudeSyncContent(
        ClaudeSyncUiState(
            repo = "tomerar/kalil-data",
            tokenSet = true,
            lastPush = 1_762_495_200_000,
            lastPull = 1_762_495_200_000,
        ),
        { _, _ -> },
        {},
        {},
        {},
    )
}

/** R02: fine-grained tokens expire — the owner enters the date once, Kalil reminds 14 and 3 days before. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TokenExpiryRow(expiresOn: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val label = expiresOn?.let {
        val date = java.time.LocalDate.parse(it)
            .format(
                java.time.format.DateTimeFormatter.ofLocalizedDate(
                    java.time.format.FormatStyle.MEDIUM,
                ).withLocale(locale),
            )
        stringResource(R.string.sync_token_expiry, date)
    } ?: stringResource(R.string.sync_token_expiry_unset)
    androidx.compose.material3.TextButton(onClick = {
        open = true
    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
    if (open) {
        val picker = androidx.compose.material3.rememberDatePickerState()
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    picker.selectedDateMillis?.let {
                        onPick(
                            java.time.Instant.ofEpochMilli(
                                it,
                            ).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString(),
                        )
                    }
                    open = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    open = false
                }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { androidx.compose.material3.DatePicker(picker) }
    }
}

/** Steps 1–2 of connecting Claude (re-audit R-04): GitHub's key page opens pre-filled; paste takes the copied key. */
@Composable
private fun ClaudeKeySteps(onPaste: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A-05: the private kalil-data repository may not exist yet — create it first, pre-filled.
        Text(stringResource(R.string.claude_wiz_step0), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = {
                app.kalil.ui.handoff.SystemIntents.launch(
                    context,
                    listOf(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/new?name=kalil-data&visibility=private"),
                        ),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.claude_wiz_create_repo)) }
        Text(stringResource(R.string.claude_wiz_step1), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.claude_wiz_step1_how), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = {
                app.kalil.ui.handoff.SystemIntents.launch(context, app.kalil.ui.handoff.SystemIntents.githubKeyPage())
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.claude_wiz_open)) }
        Text(stringResource(R.string.claude_wiz_step2), style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { onPaste(clipboard.getText()?.text?.trim().orEmpty()) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.claude_wiz_paste)) }
        Text(stringResource(R.string.claude_wiz_step3), style = MaterialTheme.typography.titleSmall)
    }
}
