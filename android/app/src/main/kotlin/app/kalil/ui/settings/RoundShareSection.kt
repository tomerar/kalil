package app.kalil.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.settings.SettingsStore
import app.kalil.ui.components.LabeledSwitch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 008 FR-E27: „שליחה מרובה“ — an experiment, OFF until the owner's M-ROUND run says Claude accepts it. */
@HiltViewModel
class RoundShareViewModel
    @Inject
    constructor(private val settings: SettingsStore) : ViewModel() {
        val on: StateFlow<Boolean> = settings.roundMultiShare.stateIn(viewModelScope, SharingStarted.Eagerly, false)

        fun set(value: Boolean) = viewModelScope.launch { settings.setRoundMultiShare(value) }
    }

/** Settings › מתקדם: the round's photos in one share, or one at a time (the default). */
@Composable
fun RoundShareSection(viewModel: RoundShareViewModel = hiltViewModel()) {
    val on by viewModel.on.collectAsStateWithLifecycle()
    RoundShareContent(on, viewModel::set)
}

@Composable
fun RoundShareContent(on: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        LabeledSwitch(stringResource(R.string.round_multi_share), on, onChange)
        Text(
            stringResource(R.string.round_multi_share_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
