package app.kalil.ui.changes

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.journal.Kind
import app.kalil.core.journal.RowAction
import app.kalil.core.journal.RowKey
import app.kalil.core.journal.Source
import app.kalil.ui.components.ltrRun
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 011 T606 (FR-H43, ux §7, design-system §P): the changes sheet over any screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesSheet(
    viewModel: ChangesViewModel,
    onDismiss: () -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
    onOpenRow: ((RowKey) -> Unit)? = null,
    /** 011 ux §7: 🕒 in an area opens the sheet pre-filtered to that area (and the day it shows); null = all. */
    area: app.kalil.core.journal.Area? = null,
    day: String? = null,
) {
    androidx.compose.runtime.LaunchedEffect(area, day) {
        viewModel.area(area)
        day?.let { viewModel.showDay(it) }
    }
    val ui by viewModel.state.collectAsStateWithLifecycle()
    app.kalil.ui.components.KalilSheet(onDismissRequest = onDismiss) {
        ui?.let { ChangesContent(it, viewModel, onOpenRecentlyDeleted, onOpenRow) }
    }
}

@Composable
fun ChangesContent(
    ui: ChangesUi,
    viewModel: ChangesViewModel,
    onOpenRecentlyDeleted: () -> Unit,
    onOpenRow: ((RowKey) -> Unit)? = null,
) {
    val res = LocalContext.current.resources
    var moreDays by rememberSaveable { mutableStateOf(false) }
    val yesterday = LocalDate.parse(ui.today).minusDays(1).toString()
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.changes_title), style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { DayChip(R.string.changes_today, ui.day == ui.today) { viewModel.showDay(null) } }
            item { DayChip(R.string.changes_yesterday, ui.day == yesterday) { viewModel.showDay(yesterday) } }
            item { DayChip(R.string.changes_more_days, moreDays) { moreDays = !moreDays } }
        }
        // P5-07 (BUG-084): a FlowRow — at 200 % Hebrew „הכל · רק מחיקות · נמחקו לאחרונה“ did not fit one line.
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(!ui.deletedOnly, {
                viewModel.deletedOnly(false)
            }, { Text(stringResource(R.string.changes_filter_all)) })
            FilterChip(ui.deletedOnly, { viewModel.deletedOnly(true) }, {
                Text(stringResource(R.string.changes_filter_deleted))
            })
            // The 1.8 screen keeps the deletes made before 1.9 (C-7).
            if (ui.deletedOnly) {
                TextButton(onClick = onOpenRecentlyDeleted) { Text(stringResource(R.string.recently_deleted_title)) }
            }
        }
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            if (moreDays) {
                items(ui.days, key = { "day-${it.first}" }) { (day, n) ->
                    TextButton(onClick = {
                        viewModel.showDay(day)
                        moreDays = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("${ltrRun(LocalDate.parse(day).format(DAY))} · ${stringResource(R.string.change_all, n)}")
                    }
                }
            }
            if (ui.afterRestore) {
                item(key = "restore") { Info(stringResource(R.string.changes_after_restore)) }
            }
            if (ui.rows.isEmpty()) {
                item(key = "empty") {
                    // 013 FR-B05 (E8): SETTINGS above the one calm line.
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        app.kalil.ui.components.KalilBubble(
                            app.kalil.ui.components.BubbleKind.SETTINGS,
                            app.kalil.ui.components.BubbleSize.LARGE,
                            Modifier.padding(top = 16.dp),
                        )
                        Info(stringResource(R.string.changes_empty))
                    }
                }
            }
            items(ui.rows, key = {
                it.row.group.groupId
            }) { row -> ChangeRow(res, row, { viewModel.revert(it) }, onOpenRow) }
            item(key = "kept") { Info(stringResource(R.string.changes_kept_days)) }
        }
    }
}

@Composable
private fun DayChip(label: Int, selected: Boolean, onClick: () -> Unit) =
    FilterChip(selected, onClick, { Text(stringResource(label)) })

@Composable
private fun Info(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(vertical = 12.dp),
)

@Composable
private fun ChangeRow(res: Resources, ui: ChangeRowUi, onRevert: (String) -> Unit, onOpenRow: ((RowKey) -> Unit)?) {
    val row = ui.row
    val zone = ZoneId.systemDefault()
    val sentence = if (ui.changedSince != null) {
        res.getString(R.string.change_changed_since, ChangeSentence.subjectOf(res, ui.summary))
    } else {
        ChangeSentence.of(res, ui.summary, row.group.madeDay)
    }
    // P5-07 (BUG-084): at 200 % text the button goes under the sentence instead of squeezing it to a word per line.
    val stacked =
        androidx.compose.ui.platform.LocalDensity.current.fontScale >= app.kalil.ui.components.STACK_FONT_SCALE
    val text: @Composable (Modifier) -> Unit = { m ->
        Row(m, verticalAlignment = Alignment.CenterVertically) {
            Text(
                ltrRun(time(row.group.at, zone)),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 12.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(sentence, style = MaterialTheme.typography.bodyMedium)
                sourceLine(row.group.source)?.let {
                    Text(stringResource(it), style = MaterialTheme.typography.labelMedium)
                }
                row.revertedAt?.let {
                    Text(
                        stringResource(R.string.changes_reverted_at, ltrRun(time(it, zone))),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    val buttons: @Composable () -> Unit = {
        // "changed since": the row opens where it can be edited (T606 accept), nothing is written.
        ui.changedSince?.firstOrNull()?.takeIf { onOpenRow != null }?.let { key ->
            RowButton(stringResource(R.string.change_open), sentence) { onOpenRow?.invoke(key) }
        }
        row.action?.takeIf { ui.changedSince == null }?.let { action ->
            RowButton(label(res, action, ui), sentence) { onRevert(row.group.groupId) }
        }
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.End) {
            text(Modifier.fillMaxWidth())
            buttons()
        }
    } else {
        // O-1 (BUG-173): under the sentence when beside the button it would get < 60 % of the row.
        app.kalil.ui.components.WordsAndAction(
            { text(Modifier) },
            buttons,
            Modifier.fillMaxWidth().heightIn(min = 56.dp),
            gap = 0.dp,
        )
    }
}

/** P5-11 (BUG-082): TalkBack hears what the button acts on — „Remove — Added: Toast · 160 kcal“, not „Remove“. */
@Composable
private fun RowButton(label: String, sentence: String, onClick: () -> Unit) {
    val spoken = stringResource(R.string.changes_row_action_cd, label, sentence)
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spoken },
    ) { Text(label) }
}

private fun label(res: Resources, action: RowAction, ui: ChangeRowUi): String = when (action) {
    RowAction.Remove -> res.getString(R.string.changes_row_remove)
    RowAction.Restore -> res.getString(R.string.changes_row_restore)
    RowAction.RestoreValue ->
        ui.summary?.kcalBefore
            ?.let { res.getString(R.string.changes_row_restore_value, kcalText(res, it)) }
            ?: res.getString(R.string.change_undo)
    is RowAction.Redo -> res.getString(
        when (action.originalKind) {
            Kind.DELETE -> R.string.change_redo_delete
            Kind.ADD, Kind.COPY -> R.string.change_redo_add
            else -> R.string.change_redo_edit
        },
    )
}

private fun kcalText(res: Resources, kcal: Int) = ltrRun("$kcal ${res.getString(R.string.unit_kcal)}")

private fun sourceLine(source: Source): Int? = when (source) {
    Source.APP -> null
    Source.NOTIFICATION -> R.string.change_source_notification
    Source.CLAUDE -> R.string.change_source_claude
    Source.HEALTH_CONNECT -> R.string.change_source_hc
    Source.WIDGET -> R.string.change_source_widget
    Source.SHORTCUT -> R.string.change_source_shortcut
}

private fun time(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalTime().format(TIME)

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("d.M.yyyy")
