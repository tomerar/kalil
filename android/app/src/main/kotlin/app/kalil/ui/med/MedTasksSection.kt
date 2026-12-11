package app.kalil.ui.med

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.MedTaskKind
import app.kalil.core.med.MedTasks
import app.kalil.core.med.TaskRow
import app.kalil.data.entity.MedTaskEntity
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.hhmm
import app.kalil.ui.components.isolate
import app.kalil.ui.components.ltr
import app.kalil.ui.settings.TimeDialog
import app.kalil.ui.theme.CardShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A new task as the editor fills it (FR-RX60…RX62); saved on „שמור“. */
data class TaskDraft(
    val kind: MedTaskKind,
    val title: String = "",
    val dueDay: String? = null,
    val remindDaysBefore: Int? = null,
    val remindAtMin: Int = MedTasks.DEFAULT_REMIND_MIN,
    val repeatMonths: Int? = null,
)

/** What the section's buttons do (T571). */
class MedTaskActions(
    val onSave: (TaskDraft) -> Unit = {},
    val onDone: (String, Boolean) -> Unit = { _, _ -> },
    /** 016 T734b (gaps G-13): tap a task to change it, or delete it; null = read only (the 1.9.6 place). */
    val onEdit: ((String, TaskDraft) -> Unit)? = null,
    val onDelete: ((String) -> Unit)? = null,
)

/**
 * 009 T571 (FR-RX60…RX63): „משימות רפואיות“ on the medication screen — a kind chip opens the new task (save = 2 taps
 * without a date); an optional title, date, reminder (on the day · a day before · 3 days before, at 09:00) and
 * repeat (1 · 3 · 6 · 12 months). Rows: dated by date, then undated, done at the bottom (the last 10); „בוצע“ in one
 * tap with Undo in the snackbar.
 */
@Composable
fun MedTasksSection(
    tasks: List<MedTaskEntity>,
    today: LocalDate,
    actions: MedTaskActions,
    modifier: Modifier = Modifier,
) {
    app.kalil.ui.med.MedColors {
        var adding by rememberSaveable { mutableStateOf<MedTaskKind?>(null) }
        var editingId by rememberSaveable { mutableStateOf<String?>(null) }
        val row: @Composable (MedTaskEntity) -> Unit = { task ->
            val edit = actions.onEdit
            if (edit != null && editingId == task.id) {
                TaskEditor(
                    task.kind,
                    today,
                    onSave = {
                        editingId = null
                        edit(task.id, it)
                    },
                    onCancel = { editingId = null },
                    initial = task,
                    onDelete = actions.onDelete?.let { delete ->
                        {
                            editingId = null
                            delete(task.id)
                        }
                    },
                )
            } else {
                TaskRowView(task, today, actions, onOpen = edit?.let { { editingId = task.id } })
            }
        }
        Column(modifier.fillMaxWidth().testTag("med_tasks"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val rows = MedTasks.order(
                tasks.map {
                    TaskRow(it.id, it.dueDay?.let(LocalDate::parse), it.createdAt, it.doneAt)
                },
            )
            val byId = tasks.associateBy { it.id }
            val open = rows.filter { it.doneAt == null }.mapNotNull { byId[it.id] }
            val done = rows.filter { it.doneAt != null }.mapNotNull { byId[it.id] }
            if (tasks.isEmpty() && adding == null) {
                Text(stringResource(R.string.med_tasks_empty), style = MaterialTheme.typography.bodyMedium)
            }
            open.forEach { row(it) }
            val kind = adding
            if (kind == null) {
                Text(stringResource(R.string.med_tasks_add_hint), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MedTaskKind.entries.forEach { k ->
                        AssistChip(
                            onClick = { adding = k },
                            label = { Text(stringResource(MedAlarmPlanner.taskKindName(k))) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("task_kind_${k.name}"),
                        )
                    }
                }
            } else {
                TaskEditor(kind, today, onSave = {
                    adding = null
                    actions.onSave(it)
                }, onCancel = { adding = null })
            }
            if (done.isNotEmpty()) {
                Text(stringResource(R.string.med_task_done_title), style = MaterialTheme.typography.labelLarge)
                done.forEach { row(it) }
            }
        }
    }
}

@Composable
private fun TaskRowView(
    t: MedTaskEntity,
    today: LocalDate,
    actions: MedTaskActions,
    onOpen: (() -> Unit)? = null,
) {
    val name = stringResource(MedAlarmPlanner.taskKindName(t.kind))
    val line = taskLine(t, today)
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("task_row_${t.id}"),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val openLabel = stringResource(R.string.medx_task_edit_cd, name)
            val open = onOpen?.let {
                Modifier.clickable(onClickLabel = openLabel, onClick = it).heightIn(min = 48.dp)
            } ?: Modifier
            Column(Modifier.weight(1f).then(open).semantics(mergeDescendants = true) { contentDescription = line }) {
                Text(
                    t.title?.takeIf { it.isNotBlank() }?.let { "$name · ${isolate(it)}" } ?: name,
                    style = MaterialTheme.typography.titleSmall.copy(textDirection = uiDirection()),
                )
                taskDetails(t, today)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium.copy(textDirection = uiDirection()))
                }
            }
            if (t.doneAt == null) {
                val cd = stringResource(R.string.med_task_done_cd, name)
                OutlinedButton(
                    onClick = { actions.onDone(t.id, true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("task_done_${t.id}").semantics {
                        contentDescription =
                            cd
                    },
                ) { Text(stringResource(R.string.med_task_done)) }
            } else {
                TextButton(
                    onClick = { actions.onDone(t.id, false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("task_reopen_${t.id}"),
                ) { Text(stringResource(R.string.med_task_reopen)) }
            }
        }
    }
}

/** TalkBack: „בדיקת דם, 15 בדצמבר, תזכורת יום לפני ב-09:00“ (F51 U1). */
@Composable
private fun taskLine(t: MedTaskEntity, today: LocalDate): String {
    val name = stringResource(MedAlarmPlanner.taskKindName(t.kind))
    return listOfNotNull(name, t.title?.takeIf { it.isNotBlank() }, taskDetails(t, today)).joinToString(", ")
}

@Composable
private fun taskDetails(t: MedTaskEntity, today: LocalDate): String? {
    val parts = buildList {
        t.dueDay?.let { add(ltr(taskDate(LocalDate.parse(it), today))) }
        val at = t.remindAtMin ?: MedTasks.DEFAULT_REMIND_MIN
        when (t.remindDaysBefore) {
            0 -> add(stringResource(R.string.med_task_row_remind_0, ltr(hhmm(at))))
            1 -> add(stringResource(R.string.med_task_row_remind_1, ltr(hhmm(at))))
            3 -> add(stringResource(R.string.med_task_row_remind_3, ltr(hhmm(at))))
            else -> Unit
        }
        t.repeatMonths?.let { add(pluralStringResource(R.plurals.med_task_row_repeat, it, it)) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun taskDate(day: LocalDate, today: LocalDate): String =
    if (day.year == today.year) app.kalil.ui.components.shortDate(day) else shortDate(day)

/** The new task: kind chosen; everything else optional. „שמור“ saves at once (2 taps). */
@Composable
@Suppress("LongParameterList")
private fun TaskEditor(
    kind: MedTaskKind,
    today: LocalDate,
    onSave: (TaskDraft) -> Unit,
    onCancel: () -> Unit,
    /** 016 T734b: the task being changed (its fields start filled); null = a new one. */
    initial: MedTaskEntity? = null,
    onDelete: (() -> Unit)? = null,
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(initial?.dueDay) }
    var remind by rememberSaveable { mutableStateOf(initial?.remindDaysBefore) }
    var at by rememberSaveable { mutableStateOf(initial?.remindAtMin ?: MedTasks.DEFAULT_REMIND_MIN) }
    var repeat by rememberSaveable { mutableStateOf(initial?.repeatMonths) }
    var pickDay by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag("task_editor"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(
                    if (initial == null) R.string.med_task_new_title else R.string.medx_task_edit_title,
                    stringResource(MedAlarmPlanner.taskKindName(kind)),
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            // FR-MA103 (drift D16-04): a visible limit, never a silent cut.
            app.kalil.ui.med.area.LimitedField(
                title,
                { title = it },
                TITLE_MAX,
                app.kalil.ui.med.area.FieldLook(R.string.med_task_title_hint, "task_title"),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    due?.let { ltr(taskDate(LocalDate.parse(it), today)) } ?: stringResource(R.string.med_task_no_date),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { pickDay = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("task_date"),
                ) { Text(stringResource(R.string.med_task_date)) }
            }
            if (due != null) {
                Text(stringResource(R.string.med_task_remind), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        null to R.string.med_task_remind_none,
                        0 to R.string.med_task_remind_0,
                        1 to R.string.med_task_remind_1,
                        3 to R.string.med_task_remind_3,
                    ).forEach { (d, label) ->
                        FilterChip(
                            selected = remind == d,
                            onClick = { remind = d },
                            label = { Text(stringResource(label)) },
                            leadingIcon = chosenMark(remind == d),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("task_remind_${d ?: "none"}"),
                        )
                    }
                }
                if (remind != null) {
                    TextButton(
                        onClick = { pickTime = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("task_time"),
                    ) { Text(stringResource(R.string.med_task_remind_at, ltr(hhmm(at)))) }
                }
                Text(stringResource(R.string.med_task_repeat), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf<Int?>(null) + MedTasks.REPEAT_MONTHS).forEach { m ->
                        FilterChip(
                            selected = repeat == m,
                            onClick = { repeat = m },
                            label = {
                                Text(
                                    if (m == null) {
                                        stringResource(R.string.med_task_repeat_none)
                                    } else {
                                        pluralStringResource(R.plurals.med_task_repeat_n, m, m)
                                    },
                                )
                            },
                            leadingIcon = chosenMark(repeat == m),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("task_repeat_${m ?: "none"}"),
                        )
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSave(
                            TaskDraft(
                                kind,
                                title.trim(),
                                due,
                                remind.takeIf { due != null },
                                at,
                                repeat.takeIf { due != null },
                            ),
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("task_save"),
                ) {
                    Text(
                        stringResource(
                            if (initial ==
                                null
                            ) {
                                R.string.med_task_save
                            } else {
                                R.string.medx_task_save_changes
                            },
                        ),
                    )
                }
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.med_task_cancel))
                }
                onDelete?.let {
                    TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp).testTag("task_delete")) {
                        Text(stringResource(R.string.medx_task_delete))
                    }
                }
            }
        }
    }
    if (pickDay) {
        val initial = (due?.let(LocalDate::parse) ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickDay = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        due = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickDay = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { pickDay = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        TimeDialog(at, onDismiss = { pickTime = false }) {
            at = it
            pickTime = false
        }
    }
}

private const val TITLE_MAX = 60
