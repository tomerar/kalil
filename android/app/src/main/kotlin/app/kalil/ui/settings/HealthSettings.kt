package app.kalil.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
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
import kotlinx.coroutines.flow.first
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

        /**
         * The last ask was declined (003 U-O-19): say so and offer the permissions screen — never a silent "off".
         * N-08: remembered (not only in memory) until he allows it or switches it off.
         */
        val denied: StateFlow<Boolean> = settings.healthWeightDenied
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

        fun onPermissionResult(granted: Set<String>) = viewModelScope.launch {
            val ok = granted.containsAll(health.permissions)
            settings.setHealthWeightDenied(!ok)
            settings.setHealthConnectWeight(ok)
            if (ok) health.importIfEnabled()
        }

        fun disable() = viewModelScope.launch {
            settings.setHealthConnectWeight(false)
            settings.setHealthWeightDenied(false)
        }

        /** Re-audit E-08: back from Health Connect's screen — if he allowed it there, switch on and say so. */
        fun recheck() = viewModelScope.launch {
            if (!settings.healthWeightDenied.first()) return@launch
            if (runCatching { health.granted() }.getOrDefault(false)) {
                settings.setHealthWeightDenied(false)
                settings.setHealthConnectWeight(true)
                health.importIfEnabled()
            }
        }

        companion object {
            private const val STOP_TIMEOUT = 5_000L
        }
    }

@Composable
fun HealthSettingsSection(viewModel: HealthSettingsViewModel = hiltViewModel()) {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    val denied by viewModel.denied.collectAsStateWithLifecycle()
    val available = viewModel.health.available()
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onPermissionResult(it)
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.recheck()
        onPauseOrDispose {}
    }
    HealthSettingsContent(
        available,
        enabled,
        onToggle = { on -> if (on) launcher.launch(viewModel.health.permissions) else viewModel.disable() },
        denied = denied && !enabled,
        needsUpdate = viewModel.health.needsUpdate(),
        onOpenPermissions = {
            app.kalil.ui.handoff.SystemIntents.launch(
                context,
                app.kalil.ui.handoff.SystemIntents.healthPermissions(context),
            )
        },
        onUpdate = {
            app.kalil.ui.handoff.SystemIntents.launch(context, app.kalil.ui.handoff.SystemIntents.healthUpdate())
        },
    )
}

@Composable
fun HealthSettingsContent(
    available: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    denied: Boolean = false,
    needsUpdate: Boolean = false,
    onOpenPermissions: () -> Unit = {},
    onUpdate: () -> Unit = {},
) {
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
            stringResource(
                when {
                    available -> R.string.health_weight_note
                    needsUpdate -> R.string.health_needs_update
                    else -> R.string.health_unavailable
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (needsUpdate && !available) {
            androidx.compose.material3.Button(onClick = onUpdate, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.health_update))
            }
        }
        // 003 U-O-19: he said no (or tapped past it) — explain, and offer the exact screen to change it.
        if (denied && available) {
            app.kalil.ui.components.NoticeBanner(
                stringResource(R.string.health_denied),
                stringResource(R.string.health_open_permissions),
                onAction = onOpenPermissions,
            )
        }
    }
}
