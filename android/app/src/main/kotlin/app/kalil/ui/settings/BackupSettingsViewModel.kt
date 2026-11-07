package app.kalil.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.backup.BackupException
import app.kalil.backup.BackupOutcome
import app.kalil.backup.BackupService
import app.kalil.backup.ParsedBackup
import app.kalil.backup.RestoreMode
import app.kalil.backup.RestoreService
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Transient result messages shown once (snackbar). */
enum class BackupMessage { BACKED_UP, BACKUP_FAILED, EXPORTED, EXPORT_FAILED, IMPORTED, IMPORT_FAILED, NO_FOLDER }

data class BackupSettingsUiState(
    val folderName: String? = null,
    val lastFolderBackup: Long? = null,
    val lastError: String? = null,
    val busy: Boolean = false,
    /** An import file parsed OK and waits for Replace/Merge. */
    val pendingImport: PendingImport? = null,
    val message: BackupMessage? = null,
)

data class PendingImport(val exportedAt: String, val records: Int)

@HiltViewModel
class BackupSettingsViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val settings: SettingsStore,
        private val backup: BackupService,
        private val restore: RestoreService,
    ) : ViewModel() {
        private val transient = MutableStateFlow(BackupSettingsUiState())
        private var parsedImport: ParsedBackup? = null

        val state: StateFlow<BackupSettingsUiState> = combine(settings.settings, transient) { s, t -> t.from(s) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), BackupSettingsUiState())

        private fun BackupSettingsUiState.from(s: AppSettings) = copy(
            folderName = s.backupFolderUri?.let { Uri.parse(it).lastPathSegment?.substringAfterLast(':') ?: it },
            lastFolderBackup = s.lastBackupAt[BackupLayer.FOLDER],
            lastError = s.lastBackupError,
        )

        fun backUpNow() = launchBusy {
            val message = when (backup.backUpToFolder()) {
                is BackupOutcome.Written -> BackupMessage.BACKED_UP
                BackupOutcome.NoFolder -> BackupMessage.NO_FOLDER
                is BackupOutcome.Failed -> BackupMessage.BACKUP_FAILED
            }
            transient.value = transient.value.copy(message = message)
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
            transient.value =
                transient.value.copy(message = if (ok) BackupMessage.EXPORTED else BackupMessage.EXPORT_FAILED)
        }

        fun pickedImport(source: Uri) = launchBusy {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(source)?.use { String(it.readBytes(), Charsets.UTF_8) }
                        ?: throw IOException("cannot open file")
                }
                val parsed = restore.parseFile(text)
                parsedImport = parsed
                transient.value =
                    transient.value.copy(pendingImport = PendingImport(parsed.meta.exportedAt, parsed.data.recordCount))
            } catch (_: BackupException) {
                transient.value = transient.value.copy(message = BackupMessage.IMPORT_FAILED)
            } catch (_: IOException) {
                transient.value = transient.value.copy(message = BackupMessage.IMPORT_FAILED)
            }
        }

        fun confirmImport(mode: RestoreMode?) = launchBusy {
            val parsed = parsedImport
            parsedImport = null
            transient.value = transient.value.copy(pendingImport = null)
            if (mode == null || parsed == null) return@launchBusy
            restore.restore(parsed, mode)
            transient.value = transient.value.copy(message = BackupMessage.IMPORTED)
        }

        fun messageShown() {
            transient.value = transient.value.copy(message = null)
        }

        private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
            transient.value = transient.value.copy(busy = true)
            try {
                block()
            } finally {
                transient.value = transient.value.copy(busy = false)
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }
