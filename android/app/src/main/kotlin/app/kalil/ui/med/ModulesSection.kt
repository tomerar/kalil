package app.kalil.ui.med

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.med.MedUndo
import app.kalil.med.ModuleState
import app.kalil.ui.components.LabeledSwitch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 009 T562 (FR-RX02, RX04): the module switch and its Undo; 016 T734d: also the area's ⋮ off and delete (the 1.9.6
 * place's view model is gone). [on] is null until the stored state is read.
 */
@HiltViewModel
class ModulesViewModel
    @Inject
    constructor(
        private val module: ModuleState,
        private val device: app.kalil.med.MedDeviceEffects,
    ) : ViewModel() {
        val on: StateFlow<Boolean?> = module.enabled.stateIn(viewModelScope, SharingStarted.Eagerly, null)

        /** [done] gets the Undo token once the write committed (the snackbar shows it on off). */
        fun set(value: Boolean, done: (MedUndo) -> Unit = {}) = viewModelScope.launch { done(module.setEnabled(value)) }

        /** [keptEnded] runs when a medication stayed ended (010 A-20). */
        fun undo(token: MedUndo, keptEnded: () -> Unit = {}) = viewModelScope.launch {
            if (!module.undo(token)) keptEnded()
        }

        /** The area's ⋮ › „מחק את נתוני הליווי“ after both confirms (FR-RX06, A-8); [done] once it is gone. */
        fun deleteAll(done: () -> Unit) = viewModelScope.launch {
            module.deleteAll {
                device.clearCareCardShown()
                done()
            }
        }
    }

/**
 * Settings › מתקדם › „מודולים נוספים“ (FR-RX02): one row per optional module — today one. Turning it on opens the
 * medication area (its intro, then the form, 016 FR-MA04); turning it off hides it with an Undo snackbar ([onHidden]).
 */
@Composable
fun ModulesSection(
    onOpened: () -> Unit,
    onHidden: (MedUndo) -> Unit,
    highlighted: Boolean = false,
    viewModel: ModulesViewModel = hiltViewModel(),
) {
    val on by viewModel.on.collectAsStateWithLifecycle()
    ModulesContent(
        on = on == true,
        highlighted = highlighted,
        onChange = { value ->
            viewModel.set(value) { undo -> if (value) onOpened() else onHidden(undo) }
        },
    )
}

@Composable
fun ModulesContent(on: Boolean, highlighted: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).testTag("modules_section")) {
        Text(
            stringResource(R.string.modules_title),
            style = MaterialTheme.typography.titleMedium,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
        )
        Text(
            stringResource(R.string.modules_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LabeledSwitch(
            stringResource(R.string.med_module_name),
            on,
            onChange,
            modifier = Modifier.padding(top = 8.dp).testTag("med_switch"),
            supporting = stringResource(if (on) R.string.med_module_line_on else R.string.med_module_line_off),
        )
    }
}
