package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.data.settings.SettingsStore
import app.kalil.health.HealthConnectWeights
import app.kalil.ui.components.LabeledSwitch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Settings › Health Connect (T073): optional weight import. */
@HiltViewModel
class HealthSettingsViewModel
    @Inject
    constructor(
        private val settings: SettingsStore,
        val health: HealthConnectWeights,
    ) : ViewModel() {
        val enabled: StateFlow<Boolean> = settings.settings.map { it.healthConnectWeight }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

        fun onPermissionResult(granted: Set<String>) = viewModelScope.launch {
            val ok = granted.containsAll(health.permissions)
            settings.setHealthConnectWeight(ok)
            if (ok) health.importIfEnabled()
        }

        fun disable() = viewModelScope.launch { settings.setHealthConnectWeight(false) }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun HealthSettingsSection(viewModel: HealthSettingsViewModel = hiltViewModel()) {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val available = viewModel.health.available()
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onPermissionResult(it)
    }
    HealthSettingsContent(available, enabled) { on ->
        if (on) launcher.launch(viewModel.health.permissions) else viewModel.disable()
    }
}

@Composable
fun HealthSettingsContent(available: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_health),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        LabeledSwitch(
            stringResource(R.string.health_import_weight),
            enabled && available,
            onToggle,
            enabled = available,
        )
        Text(
            stringResource(if (available) R.string.health_weight_note else R.string.health_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
