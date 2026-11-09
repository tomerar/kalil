package app.kalil.ui.lifemode

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.R
import app.kalil.core.layout.LifeMode
import app.kalil.lifemode.LifeModeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** How long the owner expects the mode to last (null = until I switch back). */
enum class ModeLength(val days: Long?) { OPEN(null), THREE_DAYS(3), ONE_WEEK(7) }

@HiltViewModel
class LifeModeViewModel
    @Inject
    constructor(private val repo: LifeModeRepository) : ViewModel() {
        /** Saves the mode; [today] + [length] = the last planned day (inclusive). */
        fun choose(mode: LifeMode, length: ModeLength, today: LocalDate, done: () -> Unit) {
            viewModelScope.launch {
                repo.set(mode, length.days?.let { today.plusDays(it - 1) }?.takeIf { mode != LifeMode.NORMAL })
                done()
            }
        }
    }

/** 002 US-D8 #1 / FR-D09: pick a life mode. Radio semantics, neutral colours, copy says exactly what pauses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeModeSheet(
    current: LifeMode,
    onChoose: (LifeMode, ModeLength) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = androidx.compose.material3.rememberModalBottomSheetState()
    app.kalil.ui.haptics.SheetSettleHaptics(sheet) // DR-29
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        LifeModeContent(current, onChoose)
    }
}

@Composable
fun LifeModeContent(current: LifeMode, onChoose: (LifeMode, ModeLength) -> Unit) {
    var selected by rememberSaveable(current) { mutableStateOf(current) }
    var length by rememberSaveable { mutableStateOf(ModeLength.OPEN) }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .navigationBarsPadding(),
    ) {
        Text(
            stringResource(R.string.life_mode_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            stringResource(R.string.life_mode_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Column(Modifier.selectableGroup()) {
            LifeMode.entries.forEach { mode ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = selected == mode, role = Role.RadioButton, onClick = { selected = mode })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected == mode, onClick = null)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(stringResource(modeName(mode)), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(modeEffects(mode)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (selected != LifeMode.NORMAL) {
            Text(
                stringResource(R.string.life_mode_length),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            Column(Modifier.selectableGroup()) {
                ModeLength.entries.forEach { l ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = length == l, role = Role.RadioButton, onClick = { length = l }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = length == l, onClick = null)
                        Text(
                            stringResource(lengthName(l)),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        }
        // A-07: the main action is a full-width button, not a small text link.
        androidx.compose.material3.Button(
            onClick = { onChoose(selected, length) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.life_mode_save)) }
    }
}

fun modeName(mode: LifeMode): Int = when (mode) {
    LifeMode.NORMAL -> R.string.life_mode_normal
    LifeMode.SICK -> R.string.life_mode_sick
    LifeMode.TRAVEL -> R.string.life_mode_travel
    LifeMode.BREAK -> R.string.life_mode_break
}

private fun modeEffects(mode: LifeMode): Int = when (mode) {
    LifeMode.NORMAL -> R.string.life_mode_normal_effects
    LifeMode.SICK -> R.string.life_mode_sick_effects
    LifeMode.TRAVEL -> R.string.life_mode_travel_effects
    LifeMode.BREAK -> R.string.life_mode_break_effects
}

private fun lengthName(l: ModeLength): Int = when (l) {
    ModeLength.OPEN -> R.string.life_mode_length_open
    ModeLength.THREE_DAYS -> R.string.life_mode_length_3
    ModeLength.ONE_WEEK -> R.string.life_mode_length_7
}
