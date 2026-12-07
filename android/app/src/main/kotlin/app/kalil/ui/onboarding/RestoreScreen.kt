package app.kalil.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.backup.RestoreMode
import app.kalil.i18n.AppLanguage
import app.kalil.ui.components.BubbleKind
import app.kalil.ui.components.BubbleSize
import app.kalil.ui.components.KalilBubble
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.KalilWordmark
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun RestoreRoute(
    onDone: () -> Unit,
    onStartFresh: () -> Unit,
    viewModel: RestoreViewModel = hiltViewModel(),
    /** A folder chosen on the backup-folder step that already holds a backup (re-audit R-06): scan it at once. */
    folderToRestore: String? = null,
    onFolderTaken: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(folderToRestore) {
        folderToRestore?.let {
            viewModel.onEvent(RestoreEvent.FolderPicked(android.net.Uri.parse(it)))
            onFolderTaken()
        }
    }
    val exit by viewModel.exit.collectAsStateWithLifecycle()
    LaunchedEffect(exit) {
        when (exit) {
            RestoreExit.DONE -> onDone()
            RestoreExit.CONTINUE_SETUP, RestoreExit.NEEDS_FOLDER -> onStartFresh()
            null -> Unit
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.onEvent(RestoreEvent.FolderPicked(uri))
    }
    RestoreScreen(state, onEvent = viewModel::onEvent, onPickFolder = {
        picker.launch(app.kalil.ui.settings.DOCUMENTS_URI) // re-audit R-13: start where backups live
    }, onStartFresh = onStartFresh)
}

/** Onboarding step 1 (ux-flows §9): restore before anything else (FR-012, D-05). */
@Composable
fun RestoreScreen(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    onPickFolder: () -> Unit,
    onStartFresh: () -> Unit,
) {
    // Own surface: correct content color in dark theme without relying on a parent Scaffold.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        RestoreScreenContent(state, onEvent, onPickFolder, onStartFresh)
    }
}

@Composable
private fun RestoreScreenContent(
    state: RestoreUiState,
    onEvent: (RestoreEvent) -> Unit,
    onPickFolder: () -> Unit,
    onStartFresh: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LanguageChips()
        // 013 FR-B05/B07, A-4: the WELCOME bubble with the wordmark and the tagline replaces the leaf icon.
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            KalilBubble(BubbleKind.WELCOME, BubbleSize.LARGE)
            KalilWordmark()
        }
        Text(
            stringResource(R.string.onb_welcome_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.onb_welcome_body), style = MaterialTheme.typography.bodyLarge)
        when (val phase = state.phase) {
            RestorePhase.Choose -> Choices(onPickFolder, { onEvent(RestoreEvent.ChooseGitHub) }, onStartFresh)
            RestorePhase.GitHubForm -> GitHubForm(onEvent)
            RestorePhase.Scanning, RestorePhase.Restoring -> Busy(
                stringResource(if (phase == RestorePhase.Scanning) R.string.onb_scanning else R.string.onb_restoring),
            )
            is RestorePhase.Found -> FoundCard(phase.summary, state.hasLocalData, onEvent)
            RestorePhase.NotFound -> Message(
                stringResource(R.string.onb_not_found),
                onPickFolder,
                onEvent,
                onStartFresh,
            )
            RestorePhase.NewerFormat -> {
                // Re-audit E-13: "update first" comes with the button that does it.
                val context = androidx.compose.ui.platform.LocalContext.current
                Button(
                    onClick = {
                        app.kalil.ui.handoff.SystemIntents.launch(
                            context,
                            app.kalil.ui.handoff.SystemIntents.updateKalil(),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.action_update_kalil)) }
                Message(stringResource(R.string.onb_newer_format), onPickFolder, onEvent, onStartFresh)
            }
            is RestorePhase.Failed -> Message(
                stringResource(failText(phase.reason)),
                onPickFolder,
                onEvent,
                onStartFresh,
            )
        }
    }
}

@Composable
private fun LanguageChips() {
    val current = AppLanguage.fromTag(LocalConfiguration.current.locales[0].language)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = current == AppLanguage.ENGLISH,
            onClick = { AppLanguage.apply(AppLanguage.ENGLISH) },
            label = { Text(stringResource(R.string.language_english)) },
        )
        FilterChip(
            selected = current == AppLanguage.HEBREW,
            onClick = { AppLanguage.apply(AppLanguage.HEBREW) },
            label = { Text(stringResource(R.string.language_hebrew)) },
        )
    }
}

@Composable
private fun Choices(onPickFolder: () -> Unit, onGitHub: () -> Unit, onStartFresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 011 A-30 (K-24): almost everyone starts fresh — „התחל“ is the primary button, „שחזר מגיבוי“ the secondary.
        Button(onClick = onStartFresh, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.onb_start_fresh))
        }
        OutlinedButton(onClick = onPickFolder, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(Icons.Rounded.Folder, null)
            Text(stringResource(R.string.onb_restore_folder), modifier = Modifier.padding(start = 8.dp))
        }
        // U-O-15, U-S-19: the technical way is one tap away, not on screen one.
        var more by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { more = !more }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onb_more_ways))
        }
        if (more) {
            // BUG-110 (013 T645): the Welcome bubble + wordmark push this below the fold on a small screen or at 200 %
            // text — the way just revealed scrolls into view.
            val reveal = remember { BringIntoViewRequester() }
            LaunchedEffect(Unit) { reveal.bringIntoView() }
            OutlinedButton(
                onClick = onGitHub,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).bringIntoViewRequester(reveal),
            ) {
                Icon(Icons.Rounded.Cloud, null)
                Text(stringResource(R.string.onb_restore_github), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun GitHubForm(onEvent: (RestoreEvent) -> Unit) {
    var repo by rememberSaveable { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.onb_github_body), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = repo,
            onValueChange = { repo = it.trim() },
            label = { Text(stringResource(R.string.sync_repo_label)) },
            placeholder = { Text(ltr("owner/kalil-data")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it.trim() },
            label = { Text(stringResource(R.string.sync_token_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onEvent(RestoreEvent.GitHubEntered(repo, token)) },
            enabled = repo.contains('/') && token.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.onb_github_find)) }
        TextButton(onClick = { onEvent(RestoreEvent.Back) }) { Text(stringResource(R.string.cd_back)) }
    }
}

@Composable
private fun Busy(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun FoundCard(summary: BackupSummary, hasLocalData: Boolean, onEvent: (RestoreEvent) -> Unit) {
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.onb_found_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.onb_found_from, formatExportedAt(summary.exportedAt)))
            if (summary.appId.isNotEmpty() && summary.appVersion.isNotEmpty()) { // older files: not shown (contract)
                // U-S-18: which app wrote it — beta, alpha or the release app.
                Text(
                    stringResource(
                        R.string.onb_found_app,
                        stringResource(appName(summary.appId)),
                        ltr(summary.appVersion),
                    ),
                )
            }
            Text(
                listOf(
                    pluralStringResource(R.plurals.count_meals, summary.meals, formatNumber(summary.meals)),
                    pluralStringResource(R.plurals.count_days, summary.days, formatNumber(summary.days)),
                    pluralStringResource(R.plurals.count_weighins, summary.weighIns, formatNumber(summary.weighIns)),
                ).joinToString(stringResource(R.string.list_separator)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.others.isNotEmpty()) {
                Text(stringResource(R.string.onb_found_others), style = MaterialTheme.typography.titleSmall)
                summary.others.forEach { other ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(
                                R.string.onb_found_other_line,
                                stringResource(appName(other.appId)),
                                ltr(other.appVersion),
                                formatExportedAt(other.exportedAt),
                            ),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { onEvent(RestoreEvent.PickOther(other.path)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.onb_use_this_backup)) }
                    }
                }
            }
            if (summary.usedFallback) {
                Text(stringResource(R.string.onb_used_fallback), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (hasLocalData) {
                Text(stringResource(R.string.onb_local_data_choice), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = {
                    onEvent(RestoreEvent.Restore(RestoreMode.MERGE))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.onb_merge))
                }
                OutlinedButton(onClick = {
                    onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.onb_replace))
                }
            } else {
                Button(onClick = {
                    onEvent(RestoreEvent.Restore(RestoreMode.REPLACE))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.onb_restore_now))
                }
            }
            TextButton(onClick = { onEvent(RestoreEvent.Back) }) { Text(stringResource(R.string.cd_back)) }
        }
    }
}

@Composable
private fun Message(text: String, onPickFolder: () -> Unit, onEvent: (RestoreEvent) -> Unit, onStartFresh: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
    Choices(onPickFolder, { onEvent(RestoreEvent.ChooseGitHub) }, onStartFresh)
}

private fun failText(reason: FailReason) = when (reason) {
    FailReason.UNREADABLE -> R.string.onb_fail_unreadable
    FailReason.DAMAGED -> R.string.onb_fail_damaged
    FailReason.DATABASE -> R.string.onb_fail_database
    FailReason.GITHUB_TOKEN -> R.string.sync_error_token
}

@Composable
private fun formatExportedAt(iso: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return runCatching {
        OffsetDateTime.parse(
            iso,
        ).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale))
    }.getOrDefault(iso)
}

@KalilPreviews
@Composable
private fun RestoreScreenPreview() = KalilTheme {
    RestoreScreen(
        RestoreUiState(RestorePhase.Found(BackupSummary("2026-11-07T22:30:00+07:00", 152, 40, 38, false))),
        {},
        {},
        {},
    )
}

/** "קליל (בטא)" etc. from the writing app's id. */
fun appName(appId: String): Int = when {
    appId.endsWith(".beta") -> R.string.app_name_beta
    appId.endsWith(".dev") -> R.string.app_name_alpha
    appId.endsWith(".benchmark") -> R.string.app_name_alpha
    else -> R.string.app_name
}
