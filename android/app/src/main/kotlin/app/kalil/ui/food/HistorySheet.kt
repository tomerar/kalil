package app.kalil.ui.food

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.history.DayMark
import app.kalil.core.history.MonthGrid
import app.kalil.ui.diary.HistoryUiState
import app.kalil.ui.diary.HistoryViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** T416: the day's dot — filled = complete day, hollow = some logging, none = nothing (never colour alone). */
@Composable
fun DayDot(mark: DayMark, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val base = modifier.size(DOT)
    when (mark) {
        DayMark.COMPLETE -> Box(base.background(color, CircleShape))
        // FR-E43: a FASTED day is hollow too — the difference is said in words („צום“), not by colour.
        DayMark.LOGGED, DayMark.FASTED -> Box(base.border(DOT_STROKE, color, CircleShape))
        DayMark.NONE -> Spacer(base)
    }
}

/** The full date and status TalkBack reads for a day ("Sunday, November 1, 2026, complete day"). */
@Composable
fun dayDescription(day: LocalDate, mark: DayMark, today: LocalDate?): String {
    val locale = LocalConfiguration.current.locales[0]
    val date = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val status = stringResource(
        when (mark) {
            DayMark.COMPLETE -> R.string.history_day_cd_complete
            DayMark.LOGGED -> R.string.history_day_cd_logged
            DayMark.FASTED -> R.string.history_day_cd_fasted
            DayMark.NONE -> R.string.history_day_cd_none
        },
        date,
    )
    return when {
        day == today -> stringResource(R.string.history_day_cd_today, status)
        today != null && day > today -> stringResource(R.string.history_planned_cd, status) // FT2-14
        else -> status
    }
}

/**
 * T416 (US-L8, ux-flows §4): a month with a dot per day. Weeks start on the locale's first day (Sunday in Hebrew);
 * the row mirrors in RTL. Days up to today open on Today; [shown] is the day Today shows now.
 */
@Composable
fun MonthCalendar(
    month: YearMonth,
    marks: Map<LocalDate, DayMark>,
    today: LocalDate,
    oldest: LocalDate,
    shown: LocalDate?,
    onMonth: (YearMonth) -> Unit,
    onOpen: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = MonthGrid.firstDayOfWeek(locale)
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = MonthGrid.hasPrevious(month, oldest)) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.history_previous_month),
                )
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = MonthGrid.hasNext(month, today)) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.history_next_month),
                )
            }
        }
        // Weekday initials: decoration only — every day reads its full date (TalkBack).
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            List(WEEK) { firstDay.plus(it.toLong()) }.forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        MonthGrid.weeks(month, firstDay).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCell(
                            day,
                            marks[day] ?: DayMark.NONE,
                            today,
                            open = MonthGrid.canOpen(day, today, oldest),
                            isShown = day == shown,
                            onOpen = { onOpen(day) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Legend()
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    mark: DayMark,
    today: LocalDate,
    open: Boolean,
    isShown: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cd = dayDescription(day, mark, today)
    val label = stringResource(R.string.history_open_day)
    val colors = MaterialTheme.colorScheme
    Column(
        // The whole cell (≥ 48 dp high) is the touch target; the shown day's highlight sits inside it.
        modifier.heightIn(min = 48.dp)
            .then(if (open) Modifier.clickable(onClickLabel = label, onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = cd
                selected = isShown
                if (open) {
                    onClick(label) {
                        onOpen()
                        true
                    }
                }
            }
            .padding(2.dp)
            .background(if (isShown) colors.secondaryContainer else Color.Transparent, CircleShape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // FT2-14: a day ahead (planned meals only) is muted and slanted — never read as a past day.
        val ahead = day > today
        Text(
            app.kalil.ui.components.formatNumber(day.dayOfMonth),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (ahead) FontStyle.Italic else FontStyle.Normal,
            color = when {
                !open -> colors.onSurface.copy(alpha = DISABLED_ALPHA)
                ahead -> colors.onSurfaceVariant
                else -> colors.onSurface
            },
        )
        DayDot(mark, Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Legend() {
    // P5-05 (BUG-083): a FlowRow — at 200 % text a Row squeezed „Planned“ to a letter per line.
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            DayMark.COMPLETE to R.string.history_legend_complete,
            DayMark.LOGGED to R.string.history_legend_logged,
        ).forEach { (mark, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                DayDot(mark)
                Text(
                    stringResource(text),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
        // FT2-14: what a muted, slanted day means.
        Text(
            stringResource(R.string.today_ahead_planned),
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** T416: "Go to a day" — the calendar over Today; a tap opens that day on Today and closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryCalendarSheet(
    state: HistoryUiState,
    shown: LocalDate?,
    onOpen: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.history_calendar_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            )
            HistoryCalendar(state, shown, onOpen = {
                onOpen(it)
                onDismiss()
            })
        }
    }
}

/** The month calendar on [state], opening on the month of [shown] (or today). */
@Composable
fun HistoryCalendar(state: HistoryUiState, shown: LocalDate?, onOpen: (LocalDate) -> Unit) {
    val today = state.today ?: return
    val oldest = state.oldest ?: today
    var month by rememberSaveable { mutableStateOf(YearMonth.from(shown ?: today).toString()) }
    MonthCalendar(
        month = YearMonth.parse(month),
        marks = state.marks,
        today = today,
        oldest = oldest,
        shown = shown,
        onMonth = { month = it.toString() },
        onOpen = onOpen,
    )
}

/** Wiring for Today's calendar icon (T416). */
@Composable
fun HistoryCalendarRoute(shown: LocalDate?, onDismiss: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryCalendarSheet(state, shown, onOpen = viewModel::open, onDismiss = onDismiss)
}

private const val WEEK = 7
private const val DISABLED_ALPHA = 0.38f
private val DOT = 8.dp
private val DOT_STROKE = 1.5.dp
