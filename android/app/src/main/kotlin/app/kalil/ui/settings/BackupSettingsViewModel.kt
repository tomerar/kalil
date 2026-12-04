package app.kalil.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.backup.BackupErrorCode
import app.kalil.backup.BackupException
import app.kalil.backup.BackupOutcome
import app.kalil.backup.BackupService
import app.kalil.backup.ParsedBackup
import app.kalil.backup.RestoreChoice
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.settings.AppSettings
import app.kalil.data.settings.BackupLayer
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Transient result messages shown once (snackbar). */
enum class BackupMessage {
    BACKED_UP,
    BACKUP_FAILED,
    EXPORTED,
    EXPORT_FAILED,
    IMPORTED,
    IMPORT_FAILED,
    NO_FOLDER,
    RESTORE_NONE,
    NEWER_FORMAT,

    /** A-04: the monthly drill — the folder's backup opened and verified (read-only). */
    CHECK_OK,
    CHECK_FAILED,

    /** R2-04: "Finish the restore" found no waiting restore (it was dropped meanwhile): nothing was changed. */
    RESTORE_GONE,

    /** 009 FR-RX51: restored; the file had module data, kept hidden because the module is off. */
    IMPORTED_MODULE_HIDDEN,

    /** 009 A-13: the folder's module data merged back after a GitHub restore. */
    MODULE_RESTORED,
}

/** 009 FR-RX51: the restore's result line — module rows that arrived while the module is off are named, once. */
internal fun restoredMessage(liveModuleRows: Int, moduleOn: Boolean): BackupMessage =
    if (liveModuleRows > 0 && !moduleOn) BackupMessage.IMPORTED_MODULE_HIDDEN else BackupMessage.IMPORTED

data class BackupSettingsUiState(
    val folderName: String? = null,
    val lastFolderBackup: Long? = null,
    val lastError: BackupErrorCode? = null,
    val busy: Boolean = false,
    /** A backup parsed OK and waits for Merge / Replace / Cancel. */
    val pendingImport: PendingImport? = null,
    val message: BackupMessage? = null,
    /** R07: meal photos on this phone and how long they're kept (null = forever). */
    val photoBytes: Long = 0,
    val photoKeepDays: Int? = null,
    /** T256 (A9): copies kept before each Replace restore, newest first. */
    val safetyCopies: List<app.kalil.backup.SafetyCopy> = emptyList(),
    /** NEW-01 (T449): a cut-short Replace waits for his answer — Finish the restore / Keep my current data. */
    val restoreHeld: Boolean = false,
    /** T462 (DR-08): Restore from folder lists every backup there, newest first; null = not choosing. */
    val restoreList: RestoreListUi? = null,
    /** 009 A-13: the folder's newest backup has module data this phone lacks (after a GitHub restore). */
    val moduleOffer: Boolean = false,
)

/** T462: the backups he can pick from, newest first; [selected] = the key of the chosen one (pre-selected newest). */
data class RestoreListUi(val choices: List<RestoreChoice>, val selected: String?)

/** G3's one blocking choice when the folder holds this app's backup from another install. */
enum class FolderChoice { RESTORE, REPLACE, SEPARATE }

data class PendingImport(val exportedAt: String, val records: Int)

@Suppress("TooManyFunctions") // one settings page, one handler per action
@HiltViewModel
class BackupSettingsViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val backup: BackupService,
        private val restore: RestoreService,
        private val clock: app.kalil.data.repo.DayClock,
        private val medModule: app.kalil.med.ModuleState,
        private val db: app.kalil.data.KalilDatabase,
    ) : ViewModel() {
        /** A-13: the folder file offered for the module's data. */
        private var moduleOfferFile: ParsedBackup? = null

        /** DR-10: the export file is named after the logical day (DayClock), not LocalDate.now(). */
        suspend fun exportName(): String = "kalil-export-${clock.today()}.json"

        private val transient = MutableStateFlow(BackupSettingsUiState())
        private var parsedImport: ParsedBackup? = null
        private var importFolder: String? = null
        private var listFolder: String? = null

        val state: StateFlow<BackupSettingsUiState> =
            combine(settings.settings, transient, RestoreService.held) { s, t, held ->
                t.from(s).copy(restoreHeld = held)
            }
                .flowOn(kotlinx.coroutines.Dispatchers.IO) // photo sizes walk the files
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), BackupSettingsUiState())

        private fun BackupSettingsUiState.from(s: AppSettings) = copy(
            folderName = s.backupFolderUri?.let { folderLabel(it) },
            lastFolderBackup = s.lastBackupAt[BackupLayer.FOLDER],
            lastError = s.lastBackupError?.let { code -> BackupErrorCode.entries.firstOrNull { it.name == code } },
            photoBytes = backup.photoBytes(),
            photoKeepDays = s.photoKeepDays,
        )

        fun setPhotoKeepDays(days: Int?) = viewModelScope.launch { settings.setPhotoKeepDays(days) }

        init {
            refreshSafetyCopies()
            // A-13 (R5): a folder already connected when the GitHub restore ran gets the offer too.
            viewModelScope.launch { settings.current().backupFolderUri?.let { runCatching { checkModuleOffer(it) } } }
        }

        /** R3-06: the refresh in flight — a newer one cancels it, so an older list never lands after a newer one. */
        private var refreshJob: kotlinx.coroutines.Job? = null

        /** R3-06: how many [launchBusy] jobs run (all start and end on Main); busy until the last one ends. */
        private var busyJobs = 0

        /** R2-01: the list is read first, then merged into the current state — never a copy taken before the read. */
        private fun refreshSafetyCopies(): kotlinx.coroutines.Job {
            refreshJob?.cancel()
            return viewModelScope.launch {
                val copies = restore.safetyCopies()
                transient.update { it.copy(safetyCopies = copies) }
            }.also { refreshJob = it }
        }

        /** Restore a safety copy through the usual Merge / Replace dialog. */
        fun restoreSafetyCopy(name: String) = launchBusy {
            val parsed = restore.parseSafetyCopy(name)
            if (parsed == null) show(BackupMessage.IMPORT_FAILED) else offer(parsed, folder = null)
        }

        /** NEW-01: "Finish the restore" — a fresh safety copy of today's data first, then the Replace. */
        fun finishHeldRestore() = launchBusy {
            val message = try {
                // R2-04: null = no restore waits any more — never reported as a success.
                if (restore.finishHeld() != null) BackupMessage.IMPORTED else BackupMessage.RESTORE_GONE
            } catch (
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                BackupMessage.IMPORT_FAILED
            }
            show(message)
            refreshSafetyCopies()
        }

        /** NEW-01: "Keep my current data" — the waiting restore is dropped for good. */
        fun keepCurrentData() = launchBusy { restore.discardHeld() }

        /** The owner confirmed deleting this copy. */
        fun deleteSafetyCopy(name: String) = launchBusy {
            restore.deleteSafetyCopy(name)
            refreshSafetyCopies().join()
        }

        fun backUpNow() = launchBusy {
            show(
                when (backup.backUpToFolder(ownerConfirmed = true)) { // the owner chose: never paused
                    is BackupOutcome.Written -> BackupMessage.BACKED_UP
                    BackupOutcome.NoFolder -> BackupMessage.NO_FOLDER
                    is BackupOutcome.Failed -> BackupMessage.BACKUP_FAILED
                },
            )
        }

        /** G3: his answer to "this folder already has a Kalil backup"; persisted by the service, asked once. */
        fun folderChoice(choice: FolderChoice) = launchBusy {
            val uri = settings.current().backupFolderUri ?: return@launchBusy show(BackupMessage.NO_FOLDER)
            when (choice) {
                FolderChoice.RESTORE -> when (val scan = restore.scanFolder(uri)) {
                    is ScanResult.Found -> offer(scan.backup, folder = uri)
                    ScanResult.NewerFormat -> show(BackupMessage.NEWER_FORMAT)
                    else -> show(BackupMessage.RESTORE_NONE)
                }
                FolderChoice.REPLACE -> show(written(backup.replaceFolderWithThisPhone()))
                FolderChoice.SEPARATE -> show(written(backup.keepSeparate()))
            }
        }

        private fun written(outcome: BackupOutcome) = when (outcome) {
            is BackupOutcome.Written -> BackupMessage.BACKED_UP
            BackupOutcome.NoFolder -> BackupMessage.NO_FOLDER
            is BackupOutcome.Failed -> BackupMessage.BACKUP_FAILED
        }

        /** A-04: "check the backup" = read and verify the folder's latest file, writing nothing. */
        fun checkBackup() = launchBusy {
            val uri = settings.current().backupFolderUri
            show(
                when {
                    uri == null -> BackupMessage.NO_FOLDER
                    restore.scanFolder(uri) is app.kalil.backup.ScanResult.Found -> BackupMessage.CHECK_OK
                    else -> BackupMessage.CHECK_FAILED
                },
            )
        }

        /** Choose/change the backup folder (fixes a revoked or deleted folder — Today banner "Fix"). */
        fun folderPicked(uri: Uri) = launchBusy {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            settings.setBackupFolder(uri.toString())
            checkModuleOffer(uri.toString()) // A-13: read before this phone's first write lands in the folder
            // First write preserves any backup already there (kalil-previous-*.json).
            val written = backup.backUpToFolder() is BackupOutcome.Written
            show(if (written) BackupMessage.BACKED_UP else BackupMessage.BACKUP_FAILED)
        }

        /** Restore from a folder chosen now (Settings › Backups › Restore from folder). */
        fun restoreFolderPicked(uri: Uri) = launchBusy {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            // T462 (DR-08): a read-only list of every backup there; the newest restorable one is pre-selected.
            val choices = restore.listBackups(uri.toString())
            val selected = app.kalil.core.backup.RestoreList.preselect(choices.map { it.entry })
            when {
                choices.isEmpty() -> show(BackupMessage.RESTORE_NONE)
                selected == null -> show(BackupMessage.NEWER_FORMAT)
                else -> {
                    listFolder = uri.toString()
                    transient.update { it.copy(restoreList = RestoreListUi(choices, selected)) }
                }
            }
        }

        /** T462: he picks another backup in the list (a newer-format one can't be picked). */
        fun selectRestore(key: String) {
            val list = transient.value.restoreList ?: return
            if (list.choices.none { it.key == key && !it.newerFormat }) return
            transient.update { it.copy(restoreList = list.copy(selected = key)) }
        }

        /** T462: Continue — the chosen backup goes to the usual Merge / Replace confirm (and the D-56 table). */
        fun continueRestore() = launchBusy {
            val list = transient.value.restoreList ?: return@launchBusy
            val uri = listFolder ?: return@launchBusy
            val choice = list.choices.firstOrNull { it.key == list.selected } ?: return@launchBusy
            transient.update { it.copy(restoreList = null) }
            val parsed = restore.parseChoice(uri, choice)
            when {
                parsed == null -> show(BackupMessage.IMPORT_FAILED)
                // A folder file restores from that folder (photos, adoption by the D-56 table); a phone copy as before.
                else -> offer(parsed, folder = uri.takeUnless { choice.fromPhone })
            }
        }

        fun cancelRestoreList() {
            transient.update { it.copy(restoreList = null) }
        }

        /** Writes the full backup to a file the owner chose (share/save anywhere, FR-014). */
        fun export(target: Uri) = launchBusy {
            val ok = try {
                val json = backup.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(target, "wt")?.use { it.write(json.toByteArray()) }
                        ?: throw IOException("cannot open file")
                }
                true
            } catch (_: IOException) {
                false
            }
            show(if (ok) BackupMessage.EXPORTED else BackupMessage.EXPORT_FAILED)
        }

        fun pickedImport(source: Uri) = launchBusy {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(source)
                        ?.use { String(app.kalil.backup.BackupIo.readCapped(it), Charsets.UTF_8) } // FR-L53
                        ?: throw IOException("cannot open file")
                }
                offer(restore.parseFile(text), folder = null)
            } catch (e: BackupException) {
                show(
                    if (e.reason ==
                        BackupException.Reason.NEWER_FORMAT
                    ) {
                        BackupMessage.NEWER_FORMAT
                    } else {
                        BackupMessage.IMPORT_FAILED
                    },
                )
            } catch (_: IOException) {
                show(BackupMessage.IMPORT_FAILED)
            }
        }

        private fun offer(parsed: ParsedBackup, folder: String?) {
            parsedImport = parsed
            importFolder = folder
            transient.update {
                it.copy(pendingImport = PendingImport(parsed.meta.exportedAt, parsed.data.recordCount))
            }
        }

        /** null = cancel. Errors never crash: the restore transaction rolls back and a message is shown. */
        fun confirmImport(mode: RestoreMode?) = launchBusy {
            val parsed = parsedImport
            parsedImport = null
            transient.update { it.copy(pendingImport = null) }
            if (mode == null || parsed == null) return@launchBusy
            val ok = try {
                restore.restore(parsed, mode, fromFolderUri = importFolder)
                true
            } catch (
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                false
            }
            show(if (ok) importedMessage(parsed) else BackupMessage.IMPORT_FAILED)
            refreshSafetyCopies() // a Replace keeps a new one
        }

        /** FR-RX51: the restore result line when the file's module rows arrived hidden (P13: data never dropped). */
        private suspend fun importedMessage(parsed: ParsedBackup): BackupMessage =
            restoredMessage(parsed.data.liveModuleRows, medModule.isOn())

        /**
         * A-13 (R5): after a GitHub restore on this install, when a folder is connected (picked now, or already there
         * when Backups opens), the folder's newest backup that carries module data is offered once — if the phone
         * never had module data (no `med_settings` row, not even a deleted one). The newest *carrying* file, so this
         * phone's own later backups (without the module) never hide it. The flag clears only on his answer, or when
         * there is nothing to offer. Mentions the module only to someone whose own backup has it (P13).
         */
        private suspend fun checkModuleOffer(uri: String) {
            if (!backup.local.gitHubRestoredPending()) return
            if (db.medSettingsDao().all().isNotEmpty()) return backup.local.clearGitHubRestored()
            val choices = restore.listBackups(uri).filter { !it.fromPhone && !it.newerFormat }
            if (choices.isEmpty()) return // unreadable or empty now: ask again next time
            val file = choices.filter { it.meta.carriesModule }.firstNotNullOfOrNull { c ->
                restore.parseChoice(uri, c)?.takeIf { it.meta.carriesModule && it.data.liveModuleRows > 0 }
            } ?: return backup.local.clearGitHubRestored()
            moduleOfferFile = file
            transient.update { it.copy(moduleOffer = true) }
        }

        /** A-13: his answer — Merge of the module's tables only, or nothing. */
        fun answerModuleOffer(restoreIt: Boolean) = launchBusy {
            val parsed = moduleOfferFile
            moduleOfferFile = null
            transient.update { it.copy(moduleOffer = false) }
            backup.local.clearGitHubRestored() // answered (yes or no): never asked again
            if (!restoreIt || parsed == null) return@launchBusy
            val ok = runCatching { restore.restoreModuleOnly(parsed) }.isSuccess
            show(if (ok) BackupMessage.MODULE_RESTORED else BackupMessage.IMPORT_FAILED)
        }

        fun messageShown() {
            transient.update { it.copy(message = null) }
        }

        private fun show(message: BackupMessage) {
            transient.update { it.copy(message = message) }
        }

        private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
            busyJobs++
            transient.update { it.copy(busy = true) }
            try {
                block()
            } finally {
                busyJobs--
                transient.update { it.copy(busy = busyJobs > 0) }
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

/** "Documents/Kalil" from a folder's tree URI — the name he sees in the Files app (U-O-14). */
fun folderLabel(uri: String): String = Uri.parse(uri).lastPathSegment?.substringAfterLast(':') ?: uri

/** The system folder picker opens in Documents, where the steps point (U-O-14). */
val DOCUMENTS_URI: Uri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments")
