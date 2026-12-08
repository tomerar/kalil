package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.BuildConfig
import app.kalil.R
import app.kalil.backup.BackupErrorCode
import app.kalil.backup.RestoreMode
import app.kalil.core.backup.RestoreList
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.formatNumber
import app.kalil.ui.onboarding.appName
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.launch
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
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.folderPicked(uri)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.restoreFolderPicked(uri)
    }
    val messageText = state.message?.let { messageText(it) }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            onMessage(messageText)
            viewModel.messageShown()
        }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    BackupSettingsContent(
        state = state,
        onBackUpNow = viewModel::backUpNow,
        onCheck = viewModel::checkBackup,
        onExport = { scope.launch { exporter.launch(viewModel.exportName()) } },
        onImport = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        onConfirmImport = viewModel::confirmImport,
        onChooseFolder = { folderPicker.launch(DOCUMENTS_URI) },
        onRestoreFolder = { restorePicker.launch(DOCUMENTS_URI) },
        onPhotoKeep = viewModel::setPhotoKeepDays,
        onRestoreSafety = { viewModel.restoreSafetyCopy(it) },
        onDeleteSafety = { viewModel.deleteSafetyCopy(it) },
        onFolderChoice = viewModel::folderChoice,
        onFinishRestore = viewModel::finishHeldRestore,
        onKeepCurrent = viewModel::keepCurrentData,
        onSelectRestore = viewModel::selectRestore,
        onContinueRestore = viewModel::continueRestore,
        onCancelRestore = viewModel::cancelRestoreList,
        onModuleOffer = viewModel::answerModuleOffer,
    )
}

@Composable
fun BackupSettingsContent(
    state: BackupSettingsUiState,
    onBackUpNow: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmImport: (RestoreMode?) -> Unit,
    onChooseFolder: () -> Unit = {},
    onRestoreFolder: () -> Unit = {},
    onPhotoKeep: (Int?) -> Unit = {},
    onRestoreSafety: (String) -> Unit = {},
    onDeleteSafety: (String) -> Unit = {},
    onCheck: () -> Unit = {},
    onFolderChoice: (FolderChoice) -> Unit = {},
    onFinishRestore: () -> Unit = {},
    onKeepCurrent: () -> Unit = {},
    onSelectRestore: (String) -> Unit = {},
    onContinueRestore: () -> Unit = {},
    onCancelRestore: () -> Unit = {},
    onModuleOffer: (Boolean) -> Unit = {},
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_backups),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.restoreHeld) HeldRestoreCard(state.busy, onFinishRestore, onKeepCurrent)
        BackupStatusCard(state, onBackUpNow, onChooseFolder, onRestoreFolder, onFolderChoice)
        // Two things he needs; everything else one tap away (FR-E11, U-S-15).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.folderName != null) {
                Button(onClick = onBackUpNow, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.backup_now))
                }
                OutlinedButton(onClick = onCheck, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.backup_check))
                }
            }
            OutlinedButton(onClick = onChooseFolder, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    stringResource(
                        if (state.folderName ==
                            null
                        ) {
                            R.string.backup_choose_folder
                        } else {
                            R.string.backup_change_folder
                        },
                    ),
                )
            }
        }
        if (state.folderName == null) {
            Text(stringResource(R.string.onb_folder_body), style = MaterialTheme.typography.bodyMedium)
        }
        var more by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(false)
        }
        TextButton(onClick = { more = !more }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (more) R.string.backup_less else R.string.backup_more))
        }
        if (!more) return@Column
        MoveDataCard()
        LayerRow(stringResource(R.string.backup_layer_auto), stringResource(R.string.backup_auto_status))
        LayerRow(stringResource(R.string.backup_layer_github), stringResource(R.string.backup_github_soon))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRestoreFolder,
                enabled = !state.busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.backup_restore_folder))
            }
            OutlinedButton(onClick = onExport, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.backup_export))
            }
            OutlinedButton(onClick = onImport, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.backup_import))
            }
        }
        PhotoStorage(state, onPhotoKeep)
        SafetyCopies(state.safetyCopies, state.busy, onRestoreSafety, onDeleteSafety)
    }
    state.restoreList?.let { list ->
        RestoreListDialog(list, state.busy, onSelectRestore, onContinueRestore, onCancelRestore)
    }
    if (state.moduleOffer) {
        // 009 A-13: once, after a GitHub restore, when the folder's backup has his module data.
        AlertDialog(
            onDismissRequest = { onModuleOffer(false) },
            text = { Text(stringResource(R.string.med_folder_offer)) },
            confirmButton = {
                TextButton(onClick = { onModuleOffer(true) }) { Text(stringResource(R.string.med_folder_offer_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { onModuleOffer(false) }) { Text(stringResource(R.string.med_folder_offer_no)) }
            },
        )
    }
    state.pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = { onConfirmImport(null) },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        pluralStringResource(
                            R.plurals.backup_import_body,
                            pending.records,
                            formatIso(pending.exportedAt),
                            formatNumber(pending.records),
                        ),
                    )
                    Text(stringResource(R.string.backup_merge_hint), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.backup_replace_hint), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { onConfirmImport(RestoreMode.MERGE) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.onb_merge))
                    }
                    OutlinedButton(onClick = {
                        onConfirmImport(RestoreMode.REPLACE)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.onb_replace))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onConfirmImport(null) }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private fun errorText(code: BackupErrorCode) = when (code) {
    BackupErrorCode.FOLDER_UNAVAILABLE -> R.string.backup_error_folder_unavailable
    BackupErrorCode.NEWER_FORMAT_IN_FOLDER -> R.string.backup_error_newer_format
    BackupErrorCode.VERIFY_FAILED -> R.string.backup_error_verify_failed
    BackupErrorCode.INTEGRITY_PAUSED -> R.string.backup_error_integrity
    BackupErrorCode.FOLDER_HAS_DATA -> R.string.backup_error_folder_has_data
    BackupErrorCode.BUSY -> R.string.backup_error_busy
}

/**
 * NEW-01 (T449): a Replace restore was cut short and data was logged since — nothing was applied and his data was
 * copied first. One calm choice; keeping his data is never a loss (P3, Constitution IV).
 */
@Composable
private fun HeldRestoreCard(busy: Boolean, onFinish: () -> Unit, onKeep: () -> Unit) {
    androidx.compose.material3.Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.restore_held_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.restore_held_body), style = MaterialTheme.typography.bodyMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onKeep, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.restore_held_keep))
                }
                OutlinedButton(onClick = onFinish, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.restore_held_finish))
                }
            }
        }
    }
}

/** "✓ Your data is protected · last backup 07:20 · Documents/Kalil" — or what stopped it and the fix. */
@Composable
private fun BackupStatusCard(
    state: BackupSettingsUiState,
    onBackUpNow: () -> Unit,
    onChooseFolder: () -> Unit,
    onRestore: () -> Unit,
    onFolderChoice: (FolderChoice) -> Unit,
) {
    val ok = state.folderName != null && state.lastError == null && state.lastFolderBackup != null
    androidx.compose.material3.Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (ok) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
    ) {
        Column(
            Modifier.padding(16.dp).semantics(mergeDescendants = false) {
                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val error = state.lastError
            Text(
                when {
                    state.folderName == null -> stringResource(R.string.backup_folder_missing)
                    error != null -> stringResource(errorText(error))
                    state.lastFolderBackup != null -> stringResource(R.string.backup_protected)
                    else -> stringResource(R.string.backup_never, state.folderName)
                },
                style = MaterialTheme.typography.titleMedium,
            )
            if (state.folderName != null && state.lastFolderBackup != null && error == null) {
                Text(
                    stringResource(
                        R.string.backup_protected_detail,
                        formatTime(state.lastFolderBackup),
                        state.folderName,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            // The fix for each problem, as a button (P3).
            when (error) {
                BackupErrorCode.FOLDER_UNAVAILABLE, BackupErrorCode.VERIFY_FAILED ->
                    Button(onClick = onChooseFolder, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_choose_again))
                    }
                BackupErrorCode.INTEGRITY_PAUSED -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onBackUpNow, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_keep_going))
                    }
                    OutlinedButton(onClick = onRestore, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_restore_folder))
                    }
                }
                // G3 (SM-D-01): one blocking choice; Restore (merge) first, as the default.
                BackupErrorCode.FOLDER_HAS_DATA -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onFolderChoice(FolderChoice.RESTORE) }, Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_choice_restore))
                    }
                    OutlinedButton(onClick = { onFolderChoice(FolderChoice.REPLACE) }, Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_choice_replace))
                    }
                    OutlinedButton(onClick = {
                        onFolderChoice(FolderChoice.SEPARATE)
                    }, Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.backup_choice_separate))
                    }
                }
                // Re-audit E-05: a newer Kalil (e.g. beta and alpha sharing Documents/Kalil) wrote this folder.
                BackupErrorCode.NEWER_FORMAT_IN_FOLDER -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                app.kalil.ui.handoff.SystemIntents.launch(
                                    context,
                                    app.kalil.ui.handoff.SystemIntents.updateKalil(),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.action_update_kalil)) }
                        OutlinedButton(onClick = onChooseFolder, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.backup_other_folder))
                        }
                    }
                }
                else -> Unit
            }
        }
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
        BackupMessage.RESTORE_GONE -> R.string.restore_held_gone
        BackupMessage.IMPORTED_MODULE_HIDDEN -> R.string.med_restore_hidden
        BackupMessage.MODULE_RESTORED -> R.string.med_folder_restored
        BackupMessage.NO_FOLDER -> R.string.backup_folder_missing
        BackupMessage.RESTORE_NONE -> R.string.backup_restore_none
        BackupMessage.NEWER_FORMAT -> R.string.onb_newer_format
        BackupMessage.CHECK_OK -> R.string.backup_check_ok
        BackupMessage.CHECK_FAILED -> R.string.backup_check_failed
    },
)

@Composable
internal fun formatTime(epochMillis: Long): String {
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

/** R07: how much space meal photos use, and how long they stay on the phone (data is never removed). */
@Composable
private fun PhotoStorage(state: BackupSettingsUiState, onPhotoKeep: (Int?) -> Unit) {
    val mb = (state.photoBytes / BYTES_PER_MB).toInt()
    Text(
        stringResource(R.string.photos_storage, app.kalil.ui.components.formatNumber(mb)),
        style = MaterialTheme.typography.bodyMedium,
        color = if (app.kalil.core.backup.PhotoRetention.warn(state.photoBytes)) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        app.kalil.core.backup.PhotoRetention.CHOICES.forEach { days ->
            androidx.compose.material3.FilterChip(
                selected = state.photoKeepDays == days,
                onClick = { onPhotoKeep(days) },
                label = {
                    Text(
                        if (days == null) {
                            stringResource(R.string.photos_keep_forever)
                        } else {
                            stringResource(R.string.photos_keep_days, app.kalil.ui.components.formatNumber(days))
                        },
                    )
                },
            )
        }
    }
    Text(
        stringResource(R.string.photos_keep_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val BYTES_PER_MB = 1024L * 1024

/** T256 (A9): the copies Kalil kept before each "Replace" restore — restore or delete (confirmed). */
@Composable
private fun SafetyCopies(
    copies: List<app.kalil.backup.SafetyCopy>,
    busy: Boolean,
    onRestore: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (copies.isEmpty()) return
    var deleting by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    Text(
        stringResource(R.string.safety_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
    Text(
        stringResource(R.string.safety_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    copies.forEach { copy ->
        val size = formatSize(copy.bytes)
        // Date on its own line, actions below: nothing gets squeezed at 200 % font (review).
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.safety_row, formatTime(copy.createdAt), size),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    onRestore(copy.name)
                }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.safety_restore))
                }
                androidx.compose.material3.IconButton(onClick = { deleting = copy.name }, enabled = !busy) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Rounded.Delete,
                        stringResource(R.string.cd_delete_safety, formatTime(copy.createdAt)),
                    )
                }
            }
        }
    }
    deleting?.let { name ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.safety_delete_title)) },
            text = { Text(stringResource(R.string.safety_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    onDelete(name)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun formatSize(bytes: Long): String = if (bytes >= BYTES_PER_MB) {
    stringResource(R.string.size_mb, formatNumber((bytes / BYTES_PER_MB).toInt().coerceAtLeast(1)))
} else {
    stringResource(R.string.size_kb, formatNumber((bytes / BYTES_PER_KB).toInt().coerceAtLeast(1)))
}

private const val BYTES_PER_KB = 1024L

/** Guided "move my data" (U-S-18): beta ↔ alpha or a new phone — the backup folder carries it, step by step. */
@Composable
private fun MoveDataCard() {
    androidx.compose.material3.Card(
        Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.move_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    heading()
                },
            )
            listOf(R.string.move_step1, R.string.move_step2, R.string.move_step3, R.string.move_step4).forEachIndexed {
                i,
                step,
                ->
                Text("${i + 1}. ${stringResource(step)}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * T462 (DR-08): every backup in the chosen folder, newest first, the newest one already chosen — Continue goes to the
 * usual Merge / Replace confirm. Scrolls at 200 % font; each row is one radio button for TalkBack.
 */
@Composable
private fun RestoreListDialog(
    list: RestoreListUi,
    busy: Boolean,
    onSelect: (String) -> Unit,
    onContinue: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.restore_list_title)) },
        text = {
            Column(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.restore_list_note), style = MaterialTheme.typography.bodyMedium)
                RestoreChoices(list, onSelect)
            }
        },
        confirmButton = {
            TextButton(onClick = onContinue, enabled = list.selected != null && !busy) {
                Text(stringResource(R.string.action_continue))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** T462: the rows of the restore list — app, date and record count; a newer-format backup is shown, disabled. */
@Composable
fun RestoreChoices(list: RestoreListUi, onSelect: (String) -> Unit) {
    Column(Modifier.selectableGroup()) {
        list.choices.forEach { c ->
            val selected = c.key == list.selected
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(RESTORE_ROW + c.key)
                    .selectable(selected, enabled = !c.newerFormat, role = Role.RadioButton) { onSelect(c.key) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null, enabled = !c.newerFormat)
                Column(Modifier.padding(start = 8.dp).weight(1f)) {
                    val app = stringResource(appName(c.meta.appId))
                    Text(
                        if (c.meta.appId == BuildConfig.APPLICATION_ID) {
                            stringResource(R.string.restore_list_this_app, app)
                        } else {
                            app
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    // V1-06: a safety or earlier copy never looks like a regular backup.
                    Text(
                        stringResource(
                            when (c.kind) {
                                RestoreList.Kind.REGULAR -> R.string.restore_kind_regular
                                RestoreList.Kind.EARLIER -> R.string.restore_kind_earlier
                                RestoreList.Kind.SAFETY -> R.string.restore_kind_safety
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (c.kind == RestoreList.Kind.REGULAR) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                    )
                    Text(
                        c.records?.let { records ->
                            pluralStringResource(
                                R.plurals.backup_import_body,
                                records,
                                formatIso(c.meta.exportedAt),
                                formatNumber(records),
                            )
                        } ?: stringResource(R.string.restore_list_newer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** T462: the test tag of a restore-list row (+ its key). */
const val RESTORE_ROW = "restore_row:"
