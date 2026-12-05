package app.kalil.ui.diary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.history.DayMark
import app.kalil.core.history.DayRow
import app.kalil.ui.components.EmptyState
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.food.DayDot
import app.kalil.ui.food.HistoryCalendarSheet
import app.kalil.ui.food.dayDescription
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Owner 2026-12-05 (T612 day list, SC-H4): Food's 📅 „ימים קודמים“ opens the 1.8 day list as it was — newest first,
 * kcal vs target, a complete mark, its own calendar icon — full screen, no new design. A tapped day opens on Food and
 * closes the list; Back closes it.
 */
@Composable
fun PastDaysRoute(onDismiss: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            DiaryScreen(state, title = stringResource(R.string.food_calendar), onOpen = {
                viewModel.open(it)
                onDismiss()
            })
        }
    }
}

/** T416 wiring: a tapped day opens on Today ([onOpenDay] switches to the Today tab). */
@Composable
fun DiaryRoute(onOpenDay: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DiaryScreen(state, onOpen = {
        viewModel.open(it)
        onOpenDay()
    })
}

/**
 * T416 (US-L8, L9): the Diary tab is the day list — newest first, each day with kcal vs its target and a complete
 * mark; the calendar icon opens the month view (P8: two ways to any day, with Today's calendar icon).
 */
@Composable
fun DiaryScreen(
    state: HistoryUiState,
    onOpen: (LocalDate) -> Unit,
    title: String = stringResource(R.string.nav_diary),
) {
    var calendar by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = { calendar = true }, enabled = !state.loading) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = stringResource(R.string.history_open_calendar))
            }
        }
        when {
            state.loading -> Unit
            state.rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.history_empty_title),
                body = stringResource(R.string.history_empty_body),
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(state.rows, key = { it.day.toString() }) { row ->
                    DayListItem(row, state.today, onOpen = { onOpen(row.day) })
                    HorizontalDivider()
                }
            }
        }
    }
    if (calendar) {
        HistoryCalendarSheet(state, shown = null, onOpen = onOpen, onDismiss = { calendar = false })
    }
}

@Composable
private fun DayListItem(row: DayRow, today: LocalDate?, onOpen: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val date = row.day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val kcal = stringResource(
        R.string.today_consumed_of,
        ltr("${formatNumber(row.kcal)} / ${formatNumber(row.targetKcal)}"),
    )
    val cd = stringResource(
        R.string.history_row_cd,
        dayDescription(row.day, row.mark, today),
        formatNumber(row.kcal),
        formatNumber(row.targetKcal),
    )
    val label = stringResource(R.string.history_open_day)
    ListItem(
        leadingContent = { DayDot(row.mark) },
        headlineContent = { Text(date, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(kcal) },
        trailingContent = if (row.mark == DayMark.COMPLETE) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.history_complete),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.clickable(onClickLabel = label, onClick = onOpen).clearAndSetSemantics {
            contentDescription = cd
            onClick(label) {
                onOpen()
                true
            }
        },
    )
}
