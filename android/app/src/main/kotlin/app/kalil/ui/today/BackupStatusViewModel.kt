package app.kalil.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** True when the folder backup layer needs attention (no folder, or the last write failed). */
@HiltViewModel
class BackupStatusViewModel
    @Inject
    constructor(settings: SettingsStore) : ViewModel() {
        val broken: StateFlow<Boolean> = settings.settings
            .map { it.backupFolderUri == null || it.lastBackupError != null }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    }
