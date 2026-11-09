package app.kalil.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.backup.BackupException
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
import app.kalil.backup.ScanResult
import app.kalil.data.settings.SettingsStore
import app.kalil.sync.GitHubRestore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Summary of a found backup shown before restoring. */
data class BackupSummary(
    val exportedAt: String,
    val meals: Int,
    val days: Int,
    val weighIns: Int,
    val usedFallback: Boolean,
    /** Which Kalil wrote it, and its version (U-S-18: beta and alpha can share a folder). */
    val appId: String = "",
    val appVersion: String = "",
    /** DR-08 (G2): the other apps' backups in the same folder — he can pick one instead. */
    val others: List<OtherBackup> = emptyList(),
)

/** Another backup file in the folder (e.g. alpha's next to beta's). */
data class OtherBackup(val path: String, val appId: String, val appVersion: String, val exportedAt: String)

sealed interface RestorePhase {
    data object Choose : RestorePhase

    /** Repo + token form for restoring from kalil-data (T051). */
    data object GitHubForm : RestorePhase

    data object Scanning : RestorePhase

    data class Found(val summary: BackupSummary) : RestorePhase

    data object NotFound : RestorePhase

    data object Restoring : RestorePhase

    /** The folder holds a backup from a newer Kalil: update the app first (nothing is written). */
    data object NewerFormat : RestorePhase

    data class Failed(val reason: FailReason) : RestorePhase
}

/** Translated in the UI — never raw exception text. */
enum class FailReason { UNREADABLE, DAMAGED, DATABASE, GITHUB_TOKEN }

data class RestoreUiState(val phase: RestorePhase = RestorePhase.Choose, val hasLocalData: Boolean = false)

sealed interface RestoreEvent {
    data class FolderPicked(val uri: Uri) : RestoreEvent

    data class Restore(val mode: RestoreMode) : RestoreEvent

    data object Back : RestoreEvent

    data object ChooseGitHub : RestoreEvent

    data class GitHubEntered(val repo: String, val token: String) : RestoreEvent

    /** DR-08: restore this other app's backup instead of the suggested newest one. */
    data class PickOther(val path: String) : RestoreEvent
}

/** Where onboarding continues after this screen. */
enum class RestoreExit { DONE, CONTINUE_SETUP, NEEDS_FOLDER }

@HiltViewModel
class RestoreViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val restore: RestoreService,
        private val settings: SettingsStore,
        private val gitHub: GitHubRestore,
    ) : ViewModel() {
        private val _state = MutableStateFlow(RestoreUiState())
        val state: StateFlow<RestoreUiState> = _state.asStateFlow()

        private val _exit = MutableStateFlow<RestoreExit?>(null)
        val exit: StateFlow<RestoreExit?> = _exit.asStateFlow()

        private var scan: ScanResult.Found? = null
        private var scannedUri: String? = null
        private var scannedGitHub: RestoreEvent.GitHubEntered? = null

        init {
            viewModelScope.launch { _state.update { it.copy(hasLocalData = restore.hasLocalData()) } }
        }

        fun onEvent(event: RestoreEvent) {
            when (event) {
                is RestoreEvent.FolderPicked -> scanFolder(event.uri)
                is RestoreEvent.Restore -> restoreFound(event.mode)
                RestoreEvent.Back -> _state.update { it.copy(phase = RestorePhase.Choose) }
                RestoreEvent.ChooseGitHub -> _state.update { it.copy(phase = RestorePhase.GitHubForm) }
                is RestoreEvent.GitHubEntered -> scanGitHub(event)
                is RestoreEvent.PickOther -> scannedUri?.let { uri ->
                    viewModelScope.launch { show(restore.scanFolder(uri, pick = event.path)) }
                }
            }
        }

        /**
         * Only scans. The folder is saved as the backup folder after a successful restore, never
         * before — so "Back → Start fresh" can't make the app overwrite this backup (review US2 #1/#2).
         */
        private fun scanFolder(uri: Uri) = viewModelScope.launch {
            _state.update { it.copy(phase = RestorePhase.Scanning) }
            persist(uri)
            scannedUri = uri.toString()
            scannedGitHub = null
            show(restore.scanFolder(uri.toString()))
        }

        private fun scanGitHub(entered: RestoreEvent.GitHubEntered) = viewModelScope.launch {
            if (entered.repo.isBlank() || entered.token.isBlank()) return@launch
            _state.update { it.copy(phase = RestorePhase.Scanning) }
            scannedUri = null
            scannedGitHub = entered
            show(gitHub.scan(entered.repo, entered.token))
        }

        private fun show(result: ScanResult) {
            val phase = when (result) {
                is ScanResult.Found -> {
                    scan = result
                    RestorePhase.Found(
                        BackupSummary(
                            result.backup.meta.exportedAt,
                            result.meals,
                            result.days,
                            result.weighIns,
                            result.usedFallback,
                            appId = result.backup.meta.appId,
                            appVersion = result.backup.meta.appVersion,
                            others = result.others.map {
                                OtherBackup(it.path, it.meta.appId, it.meta.appVersion, it.meta.exportedAt)
                            },
                        ),
                    )
                }
                ScanResult.NotFound -> RestorePhase.NotFound
                ScanResult.NewerFormat -> RestorePhase.NewerFormat
                ScanResult.Unreadable -> RestorePhase.Failed(FailReason.UNREADABLE)
                ScanResult.Unauthorized -> RestorePhase.Failed(FailReason.GITHUB_TOKEN)
            }
            _state.update { it.copy(phase = phase) }
        }

        private fun restoreFound(mode: RestoreMode) = viewModelScope.launch {
            val found = scan ?: return@launch
            _state.update { it.copy(phase = RestorePhase.Restoring) }
            try {
                val gh = scannedGitHub
                if (gh != null) {
                    gitHub.restore(found.backup, mode, gh.repo, gh.token)
                } else {
                    restore.restore(found.backup, mode, fromFolderUri = scannedUri)
                }
                val done = settings.current().onboardingDone
                // U-O-21: a restored phone skips Day setup — the three first-Today tips still come.
                if (done) settings.setCoachMark(0)
                // Re-audit E-11: restored from GitHub with no backup folder yet → that step comes first.
                _exit.value = when {
                    !done -> RestoreExit.CONTINUE_SETUP
                    settings.current().backupFolderUri == null -> RestoreExit.NEEDS_FOLDER
                    else -> RestoreExit.DONE
                }
            } catch (_: BackupException) {
                _state.update { it.copy(phase = RestorePhase.Failed(FailReason.DAMAGED)) }
            } catch (
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                // Database constraint/IO errors: the transaction rolled back, nothing changed. Never crash.
                _state.update { it.copy(phase = RestorePhase.Failed(FailReason.DATABASE)) }
            }
        }

        /** Keeps access to the folder across reboots and app updates (SAF persisted permission). */
        private fun persist(uri: Uri) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
    }
