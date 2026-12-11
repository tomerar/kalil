package app.kalil.ui.med.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.MedicationRepository
import app.kalil.ui.areas.AreaScaffold
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.med.MedTaskActions
import app.kalil.ui.med.MedTasksSection
import app.kalil.ui.med.formName
import app.kalil.ui.med.scheduleLine
import app.kalil.ui.med.uiDirection
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.CardShape
import app.kalil.ui.theme.KalilTheme
import java.time.LocalDate

/*
 * 016 T734b (FR-MA94 rows 5–8, FR-MA96, FR-MA97): Tools' own pages for what lived in the 1.9.6 place — tasks (now with
 * edit and delete), the visit summary, „התרופות שלי“ (edit, end with one question, order, the dose count) and
 * „תזכורות“. Every write goes through the repository's journal, so the area's change bar shows it (A-1).
 */

/** Row 5: the 1.8 tasks, each one tap to change or delete (gaps G-13). */
@Composable
internal fun TasksPage(
    ui: MedToolsUi,
    viewModel: MedToolsViewModel,
    snackbar: SnackbarHostState,
    onOpenChanges: () -> Unit,
    onBack: () -> Unit,
) {
    AreaScaffold(R.string.medx_t_tasks, onBack, onOpenChanges, snackbar) {
        item(key = "tasks") {
            MedTasksSection(
                ui.tasks,
                ui.today,
                MedTaskActions(
                    onSave = { viewModel.saveTask(it) },
                    onDone = viewModel::setTaskDone,
                    onEdit = { id, draft -> viewModel.saveTask(draft, id) },
                    onDelete = viewModel::deleteTask,
                ),
                Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

/** Row 7: every medication — the active ones in their order, then „הסתיימו“. */
@Composable
@Suppress("LongParameterList")
internal fun MedsPage(
    ui: MedToolsUi,
    viewModel: MedToolsViewModel,
    snackbar: SnackbarHostState,
    onOpenChanges: () -> Unit,
    onBack: () -> Unit,
    onForm: (String?) -> Unit,
) {
    var ending by rememberSaveable { mutableStateOf<String?>(null) }
    var counting by rememberSaveable { mutableStateOf<String?>(null) }
    ui.active.firstOrNull { it.id == ending }?.let { med ->
        EndDialog(med, onEnd = {
            ending = null
            viewModel.end(med.id)
        }, onCancel = { ending = null })
    }
    ui.active.firstOrNull { it.id == counting }?.let { med ->
        SupplySheet(
            med,
            ui.supplyLeft[med.id],
            onSave = { per, left ->
                counting = null
                viewModel.setSupply(med.id, per, left)
            },
            onDismiss = { counting = null },
        )
    }
    AreaScaffold(R.string.medx_t_meds, onBack, onOpenChanges, snackbar) {
        item(key = "active") {
            MedsContent(
                ui,
                MedsActions(
                    onEdit = { onForm(it) },
                    onAdd = { onForm(null) },
                    onEnd = { ending = it },
                    onCount = { counting = it },
                    onMove = viewModel::move,
                ),
            )
        }
    }
}

/** What „התרופות שלי“ does; the page wires it to the view model, the screenshot to nothing. */
internal class MedsActions(
    val onEdit: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onEnd: (String) -> Unit = {},
    val onCount: (String) -> Unit = {},
    val onMove: (String, Boolean) -> Unit = { _, _ -> },
)

/** The page's body (stateless; also its screenshot). */
@Composable
internal fun MedsContent(ui: MedToolsUi, actions: MedsActions) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val active = ui.active
        active.forEachIndexed { i, med ->
            MedCard(
                med,
                ui.supplyLeft[med.id],
                first = i == 0,
                last = i == active.lastIndex,
                actions = actions,
            )
        }
        if (active.size < MedicationRepository.MAX_ACTIVE) {
            OutlinedButton(
                onClick = actions.onAdd,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(MED_MEDS_ADD_TAG),
            ) { Text(stringResource(R.string.med_add)) }
        } else {
            Text(stringResource(R.string.med_form_too_many), style = MaterialTheme.typography.bodyMedium)
        }
        if (ui.ended.isNotEmpty()) {
            Text(stringResource(R.string.medx_ended), style = MaterialTheme.typography.titleSmall)
            ui.ended.forEach { m ->
                Text(
                    stringResource(
                        R.string.med_ended_line,
                        isolate(m.name),
                        ltr(app.kalil.ui.components.shortDate(LocalDate.parse(m.endedDay))),
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()),
                    modifier = Modifier.testTag(medEndedTag(m.id)),
                )
            }
        }
    }
}

@Composable
private fun MedCard(med: MedicationEntity, left: Int?, first: Boolean, last: Boolean, actions: MedsActions) {
    val roles = KalilTheme.area.med
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().testTag(medCardTag(med.id)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(isolate(med.name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!(first && last)) {
                    val upCd = stringResource(R.string.medx_meds_up_cd, med.name)
                    val downCd = stringResource(R.string.medx_meds_down_cd, med.name)
                    IconButton(
                        onClick = { actions.onMove(med.id, true) },
                        enabled = !first,
                        modifier = Modifier.testTag(medMoveTag(med.id, up = true)),
                    ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = upCd) }
                    IconButton(
                        onClick = { actions.onMove(med.id, false) },
                        enabled = !last,
                        modifier = Modifier.testTag(medMoveTag(med.id, up = false)),
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = downCd) }
                }
            }
            Text("${formName(med.form)} · ${scheduleLine(med)}", style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.med_as_prescribed, isolate(med.doseText)),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = uiDirection()),
            )
            med.instructions?.let { Text(isolate(it), style = MaterialTheme.typography.bodyMedium) }
            left?.let { Text(supplyLine(SupplyUi(med, it)), style = MaterialTheme.typography.bodyMedium) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val editCd = stringResource(R.string.med_edit_cd, med.name)
                Button(
                    onClick = { actions.onEdit(med.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(medEditTag(med.id)).semantics {
                        contentDescription = editCd
                    },
                ) { Text(stringResource(R.string.med_edit)) }
                OutlinedButton(
                    onClick = { actions.onCount(med.id) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(medCountTag(med.id)),
                ) { Text(stringResource(R.string.medx_meds_count)) }
                val endCd = stringResource(R.string.med_end_cd, med.name)
                TextButton(
                    onClick = { actions.onEnd(med.id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = roles.text),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(medEndTag(med.id)).semantics {
                        contentDescription = endCd
                    },
                ) { Text(stringResource(R.string.med_end)) }
            }
        }
    }
}

/** FR-MA97 (gaps G-6): ending asks once; the records stay, and the change bar can undo it. */
@Composable
private fun EndDialog(med: MedicationEntity, onEnd: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        text = { Text(stringResource(R.string.medx_end_q, isolate(med.name))) },
        confirmButton = {
            TextButton(onClick = onEnd, modifier = Modifier.testTag(MED_END_YES_TAG)) {
                Text(stringResource(R.string.medx_end_yes))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** FR-MA63: start counting, correct what is left now, or stop counting. Digits only, typed one at a time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SupplySheet(
    med: MedicationEntity,
    left: Int?,
    onSave: (Int?, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var per by rememberSaveable { mutableStateOf(med.supplyPerPack?.toString().orEmpty()) }
    var now by rememberSaveable { mutableStateOf(left?.toString().orEmpty()) }
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_SUPPLY_SHEET_TAG)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.medx_meds_count),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(isolate(med.name), style = MaterialTheme.typography.bodyLarge)
            NumberField(per, R.string.medx_supply_per, MED_SUPPLY_PER_TAG) { per = it }
            NumberField(now, R.string.medx_supply_now, MED_SUPPLY_NOW_TAG) { now = it }
            val perValue = per.toIntOrNull()?.takeIf { it in 1..MedicationRepository.SUPPLY_MAX }
            Button(
                onClick = { onSave(perValue, now.toIntOrNull()) },
                enabled = perValue != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(MED_SUPPLY_SAVE_TAG),
            ) { Text(stringResource(R.string.action_save)) }
            if (med.supplyPerPack != null) {
                TextButton(
                    onClick = { onSave(null, null) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(MED_SUPPLY_STOP_TAG),
                ) { Text(stringResource(R.string.medx_meds_count_off)) }
            }
        }
    }
}

@Composable
internal fun NumberField(value: String, label: Int, tag: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        // FR-MA103: no cut in the UI — a non-digit or a fourth digit is simply not taken.
        onValueChange = { typed -> if (typed.length <= SUPPLY_DIGITS && typed.all(Char::isDigit)) onValue(typed) },
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** Row 8: per medication, the dose reminder and (weekly) the evening-before notice; the follow-up rule in words. */
@Composable
@Suppress("LongParameterList")
internal fun RemindersPage(
    ui: MedToolsUi,
    viewModel: MedToolsViewModel,
    snackbar: SnackbarHostState,
    onOpenChanges: () -> Unit,
    onBack: () -> Unit,
    onForm: (String) -> Unit,
    notificationsOff: Boolean,
    onFixNotifications: () -> Unit,
) {
    AreaScaffold(R.string.medx_t_reminders, onBack, onOpenChanges, snackbar) {
        item(key = "reminders") {
            RemindersContent(ui, notificationsOff, onFixNotifications, onForm, viewModel::setReminders)
        }
    }
}

/** The page's body (stateless; also its screenshot). */
@Composable
internal fun RemindersContent(
    ui: MedToolsUi,
    notificationsOff: Boolean,
    onFixNotifications: () -> Unit,
    onForm: (String) -> Unit,
    onSet: (MedicationEntity, Boolean, Boolean, Int) -> Unit,
) {
    app.kalil.ui.med.MedColors {
        var picking by rememberSaveable { mutableStateOf<String?>(null) }
        ui.active.firstOrNull { it.id == picking }?.let { med ->
            TimeDialog(med.eveMin, onDismiss = { picking = null }) {
                picking = null
                onSet(med, med.reminderOn, med.eveOn, it)
            }
        }
        val roles = KalilTheme.area.med
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // FR-L32: the area's own line (Android has the reminders off); „הפעל“ opens the system page.
            if (notificationsOff) NotificationsOff(onFixNotifications, Modifier)
            ui.active.forEach { med ->
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth().testTag(medReminderTag(med.id)),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(isolate(med.name), style = MaterialTheme.typography.titleMedium)
                        val time = med.timeMin
                        if (med.schedule == MedSchedule.NONE || time == null) {
                            Text(stringResource(R.string.medx_rem_none), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            SwitchRow(R.string.medx_rem_dose, med.reminderOn, medDoseSwitchTag(med.id)) {
                                onSet(med, it, med.eveOn, med.eveMin)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.medx_rem_at, ltr(hhmm(time))),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                val changeCd = stringResource(R.string.medx_rem_change_cd, med.name)
                                TextButton(
                                    onClick = { onForm(med.id) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = roles.text),
                                    modifier = Modifier.heightIn(
                                        min = 48.dp,
                                    ).testTag(medTimeChangeTag(med.id)).semantics {
                                        contentDescription = changeCd
                                    },
                                ) { Text(stringResource(R.string.medx_rem_change)) }
                            }
                            if (med.schedule == MedSchedule.WEEKLY) {
                                SwitchRow(R.string.medx_rem_eve, med.eveOn, medEveSwitchTag(med.id)) {
                                    onSet(med, med.reminderOn, it, med.eveMin)
                                }
                                if (med.eveOn) {
                                    TextButton(
                                        onClick = { picking = med.id },
                                        colors = ButtonDefaults.textButtonColors(contentColor = roles.text),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag(medEveTimeTag(med.id)),
                                    ) { Text(stringResource(R.string.medx_rem_at, ltr(hhmm(med.eveMin)))) }
                                }
                            }
                        }
                    }
                }
            }
            Text(
                stringResource(R.string.medx_rem_follow_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One switch, the whole 48 dp row (one TalkBack stop), in the area's berry. */
@Composable
internal fun SwitchRow(label: Int, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val roles = KalilTheme.area.med
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = roles.button, checkedThumbColor = roles.onButton),
        )
    }
}

private const val SUPPLY_DIGITS = 3

const val MED_MEDS_ADD_TAG = "med_meds_add"
const val MED_END_YES_TAG = "med_end_yes"
const val MED_SUPPLY_SHEET_TAG = "med_supply_sheet"
const val MED_SUPPLY_PER_TAG = "med_supply_per"
const val MED_SUPPLY_NOW_TAG = "med_supply_now"
const val MED_SUPPLY_SAVE_TAG = "med_supply_save"
const val MED_SUPPLY_STOP_TAG = "med_supply_stop"

fun medCardTag(id: String) = "med_card_$id"

fun medEditTag(id: String) = "med_edit_$id"

fun medEndTag(id: String) = "med_end_$id"

fun medEndedTag(id: String) = "med_ended_$id"

fun medCountTag(id: String) = "med_count_$id"

fun medMoveTag(id: String, up: Boolean) = "med_move_${if (up) "up" else "down"}_$id"

fun medReminderTag(id: String) = "med_rem_$id"

fun medDoseSwitchTag(id: String) = "med_rem_dose_$id"

fun medEveSwitchTag(id: String) = "med_rem_eve_$id"

fun medEveTimeTag(id: String) = "med_rem_eve_time_$id"

fun medTimeChangeTag(id: String) = "med_rem_change_$id"
