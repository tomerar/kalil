package app.kalil.ui.med.area

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MarkTime
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.WhenChip
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.enabledSites
import app.kalil.notify.MedAlarmPlanner
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.isolate
import app.kalil.ui.theme.KalilShapeScale
import app.kalil.ui.theme.KalilTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 016 FR-MA40: what the sheet marks — [target] of [med] (the LATE or DUE dose, else the next open one), whether it is
 * [late] (the LATE chips), the A-17 [floor], the suggested and last week's sites.
 */
data class MarkSheetUi(
    val med: MedicationEntity,
    val target: DueDose,
    val late: Boolean,
    val floor: Long,
    val suggested: InjectionSite? = null,
    val lastSite: InjectionSite? = null,
    /** 016 T734d: an unscheduled dose („מנה נוספת“, an as-needed „רשום מנה“) — written by `logExtra`, no due. */
    val extra: Boolean = false,
    /**
     * 1.9.8 BUG-207: a History correction of a dose already taken opens on its own time and site, so „סיום“ without a
     * touch changes nothing (never the due time or the rotation's next site instead).
     */
    val keepAt: Long? = null,
    val keepSite: InjectionSite? = null,
    /**
     * 1.9.8 T738 (BUG-212): an extra dose of a weekly medication whose dose was already marked taken in the last six
     * days — the sheet says when, before „סיום“. The fact only, never advice (D-80).
     */
    val weekTakenAt: Long? = null,
)

const val MED_EXTRA_WEEK_LINE_TAG = "med_extra_week_line"

/**
 * 016 T731 (FR-MA40…MA42, A-15, A-17; ux §3, screens 05/12): „מתי“ chips and, for an injection, „איפה“ — the site
 * grid (belly / thigh, + arm when on; right first in RTL; 60 dp buttons) — then „סיום“. The subtitle names the dose the
 * mark answers. The time is his: never the future, never before the floor. Writes only through [onDone].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedMarkSheet(
    sheet: MarkSheetUi,
    now: Long,
    zone: ZoneId,
    onDone: (takenAt: Long, site: InjectionSite?) -> Unit,
    onDismiss: () -> Unit,
) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_MARK_SHEET_TAG)) {
        MarkSheetContent(sheet, now, zone, onDone)
    }
}

/** The sheet's content (tests and goldens draw it without the modal). */
@Composable
internal fun MarkSheetContent(
    sheet: MarkSheetUi,
    now: Long,
    zone: ZoneId,
    onDone: (takenAt: Long, site: InjectionSite?) -> Unit,
) {
    val roles = KalilTheme.area.med
    val f = HeroFormat(LocalConfiguration.current.locales[0], zone)
    val chips = MarkTime.chips(sheet.late, sheet.target, now)
    var chip by rememberSaveable(sheet.target.id) {
        mutableStateOf(keptChip(sheet) ?: MarkTime.preselected(sheet.late))
    }
    var picked by rememberSaveable(sheet.target.id) { mutableStateOf(sheet.keepAt) }
    var picking by rememberSaveable { mutableStateOf<WhenChip?>(null) }
    val injection = sheet.med.form == MedForm.INJECTION
    val enabled = sheet.med.enabledSites()
    var site by rememberSaveable(sheet.target.id) {
        mutableStateOf((sheet.keepSite ?: sheet.suggested)?.takeIf { injection && it in enabled })
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(if (sheet.extra) extraTitleOf(sheet.med.schedule) else titleOf(sheet.med.form)),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (sheet.extra) {
                isolate(sheet.med.name)
            } else {
                stringResource(R.string.medx_mark_for, f.day(sheet.target.at), f.date(sheet.target.at))
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // 1.8 FR-RX13, kept: an extra dose of a scheduled medication says once whose decision it is.
        if (sheet.extra && sheet.med.schedule != MedSchedule.NONE) {
            Text(stringResource(R.string.med_extra_line), style = MaterialTheme.typography.bodyMedium)
        }
        sheet.weekTakenAt?.takeIf { sheet.extra }?.let { at ->
            Text(
                stringResource(R.string.medx_extra_week_line, f.day(at), f.time(at)),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(MED_EXTRA_WEEK_LINE_TAG),
            )
        }
        if (sheet.late) {
            Text(stringResource(R.string.medx_mark_late_sub), style = MaterialTheme.typography.bodyMedium)
        }
        Label(R.string.medx_when)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEach { c ->
                val label = chipLabel(c, sheet.target, now, f, picked.takeIf { chip == c })
                FilterChip(
                    selected = chip == c,
                    onClick = {
                        if (c == WhenChip.OTHER || c == WhenChip.OTHER_DAY) picking = c else chip = c
                    },
                    label = { Text(label, style = MaterialTheme.typography.titleSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = roles.container,
                        selectedLabelColor = roles.onContainer,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = chip == c,
                        selectedBorderColor = roles.accent,
                        selectedBorderWidth = 1.5.dp,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag(whenTag(c)),
                )
            }
        }
        if (injection) {
            Label(R.string.medx_where)
            SiteGrid(enabled, site, sheet.suggested, sheet.lastSite) { site = it }
        }
        val takenAt = MarkTime.timeOf(chip, sheet.target, now) ?: picked ?: now
        // A-26 (D16-01): an early mark more than a day before its due says, before „סיום“, that its reminder won't
        // ring — the fact only, never advice.
        val markedOn = java.time.Instant.ofEpochMilli(MarkTime.clamp(takenAt, sheet.floor, now)).atZone(zone)
            .toLocalDate()
        if (!sheet.extra && sheet.med.reminderOn && markedOn.isBefore(sheet.target.date.minusDays(1))) {
            Text(
                stringResource(R.string.medx_mark_early_note, f.day(sheet.target.at), f.date(sheet.target.at)),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(MED_MARK_EARLY_NOTE_TAG),
            )
        }
        Button(
            onClick = { onDone(MarkTime.clamp(takenAt, sheet.floor, now), site.takeIf { injection }) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = roles.button, contentColor = roles.onButton),
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).testTag(MED_MARK_DONE_TAG),
        ) { Text(stringResource(R.string.medx_done), style = MaterialTheme.typography.titleMedium) }
    }
    picking?.let { which ->
        TimePick(
            day = which == WhenChip.OTHER_DAY,
            sheet = sheet,
            now = now,
            zone = zone,
            onPicked = { at ->
                picked = MarkTime.clamp(at, sheet.floor, now)
                chip = which
                picking = null
            },
            onCancel = { picking = null },
        )
    }
}

private fun extraTitleOf(schedule: MedSchedule) =
    if (schedule == MedSchedule.NONE) R.string.medx_row_log else R.string.med_extra

private fun titleOf(form: MedForm) = when (form) {
    MedForm.INJECTION -> R.string.medx_mark_title
    MedForm.PILL -> R.string.medx_mark_title_pill
    else -> R.string.medx_mark_title_dose
}

@Composable
private fun Label(id: Int) = Text(
    stringResource(id),
    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
    modifier = Modifier.padding(top = 4.dp),
)

@Composable
private fun chipLabel(c: WhenChip, target: DueDose, now: Long, f: HeroFormat, picked: Long?): String = when (c) {
    WhenChip.NOW -> stringResource(R.string.medx_when_now, f.time(now))
    WhenChip.ON_TIME -> stringResource(R.string.medx_when_due, f.time(target.at))
    WhenChip.DUE_DAY -> stringResource(R.string.medx_when_due_day, f.time(target.at))
    WhenChip.TODAY_NOW -> stringResource(R.string.medx_when_today_now, f.time(now))
    WhenChip.OTHER -> picked?.let {
        stringResource(R.string.medx_when_picked, stringResource(R.string.medx_when_other), f.time(it))
    }
        ?: stringResource(R.string.medx_when_other)
    WhenChip.OTHER_DAY -> picked?.let {
        stringResource(R.string.medx_when_picked, "${f.day(it)} ${f.date(it)}", f.time(it))
    } ?: stringResource(R.string.medx_when_other_day)
}

/**
 * FR-MA41 „שעה אחרת“ (a time today) / „יום ושעה אחרים“ (a day from the floor's day to today, then a time). The
 * result is clamped by the caller; a future time becomes now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePick(
    day: Boolean,
    sheet: MarkSheetUi,
    now: Long,
    zone: ZoneId,
    onPicked: (Long) -> Unit,
    onCancel: () -> Unit,
) {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val first = Instant.ofEpochMilli(minOf(sheet.floor, now)).atZone(zone).toLocalDate()
    var date by rememberSaveable { mutableStateOf(if (day) null else today.toString()) }
    val chosen = date
    if (chosen == null) {
        val dates = androidx.compose.runtime.remember(first, today) { markDates(first, today) }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Instant.ofEpochMilli(sheet.target.at).atZone(zone).toLocalDate()
                .atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = dates,
        )
        DatePickerDialog(
            onDismissRequest = onCancel,
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state) }
        return
    }
    val start = Instant.ofEpochMilli(if (day) sheet.target.at else now).atZone(zone).toLocalTime()
    val picker = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            TextButton(onClick = {
                val at = LocalDate.parse(chosen).atTime(LocalTime.of(picker.hour, picker.minute)).atZone(zone)
                onPicked(at.toInstant().toEpochMilli())
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(if (day) R.string.medx_when_other_day else R.string.medx_when_other)) },
        text = { TimeInput(picker) },
    )
}

/** F93 B1 (A-17): the picker offers the days from the floor's day ([first]) to [today] — never a future day. */
@OptIn(ExperimentalMaterial3Api::class)
internal fun markDates(first: LocalDate, today: LocalDate): SelectableDates = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return !d.isBefore(first) && !d.isAfter(today)
    }

    override fun isSelectableYear(year: Int): Boolean = year in first.year..today.year
}

/** BUG-207: the chip that holds a kept time — „שעה אחרת“ (late chips: the day too); null = no kept time. */
private fun keptChip(sheet: MarkSheetUi): WhenChip? = sheet.keepAt?.let {
    if (sheet.late) WhenChip.OTHER_DAY else WhenChip.OTHER
}

/**
 * FR-MA42: rows „בטן“ and „ירך“ (+ „זרוע“ when arms are on), columns „ימין“ then „שמאל“ — the right column first in
 * RTL. The suggested site says „מוצע“ in the accent, last week's says „בשבוע שעבר“; the selected one has the container
 * fill, an accent border and a ✓. No body figure anywhere (owner fault 3).
 */
@Composable
internal fun SiteGrid(
    enabled: Set<InjectionSite>,
    selected: InjectionSite?,
    suggested: InjectionSite?,
    last: InjectionSite?,
    onSelect: (InjectionSite) -> Unit,
) {
    val arms = InjectionSite.ARM_R in enabled || InjectionSite.ARM_L in enabled
    val rows = listOfNotNull(
        R.string.medx_site_belly to (InjectionSite.ABDOMEN_R to InjectionSite.ABDOMEN_L),
        R.string.medx_site_thigh to (InjectionSite.THIGH_R to InjectionSite.THIGH_L),
        (R.string.medx_site_arm to (InjectionSite.ARM_R to InjectionSite.ARM_L)).takeIf { arms },
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = KalilShapeScale.large,
        modifier = Modifier.fillMaxWidth().testTag(MED_SITE_GRID_TAG),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { (label, pair) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.widthIn(min = 48.dp).clearAndSetSemantics {},
                    )
                    listOf(pair.first, pair.second).forEach { s ->
                        SiteButton(
                            site = s,
                            side = if (s.name.endsWith("_R")) R.string.medx_site_right else R.string.medx_site_left,
                            on = s in enabled,
                            selected = s == selected,
                            tag = when (s) {
                                suggested -> R.string.medx_site_tag_suggested
                                last -> R.string.medx_site_tag_last
                                else -> null
                            },
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
    if (!arms) {
        Text(
            stringResource(R.string.medx_arms_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SiteButton(
    site: InjectionSite,
    side: Int,
    on: Boolean,
    selected: Boolean,
    tag: Int?,
    onSelect: (InjectionSite) -> Unit,
    modifier: Modifier,
) {
    val roles = KalilTheme.area.med
    val name = stringResource(MedAlarmPlanner.siteName(site))
    val tagText = tag?.let { stringResource(it) }
    val spoken = listOfNotNull(name, tagText).joinToString(", ")
    Surface(
        color = if (selected) roles.container else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) roles.onContainer else MaterialTheme.colorScheme.onSurface,
        shape = KalilShapeScale.medium,
        border = if (selected) BorderStroke(2.dp, roles.accent) else null,
        modifier = modifier.heightIn(min = 60.dp).testTag(siteTag(site))
            .selectable(selected = selected, enabled = on, role = Role.RadioButton) { onSelect(site) }
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.RadioButton
                this.selected = selected
            },
    ) {
        Box(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            if (selected) {
                Box(
                    Modifier.size(22.dp).background(roles.accent, CircleShape).align(Alignment.TopStart),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = roles.onButton) }
            }
            Column(
                Modifier.fillMaxWidth().align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(side),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (on) Color.Unspecified else MaterialTheme.colorScheme.outline,
                )
                tagText?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (tag ==
                            R.string.medx_site_tag_suggested
                        ) {
                            roles.text
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

const val MED_MARK_SHEET_TAG = "med_mark_sheet"
const val MED_MARK_DONE_TAG = "med_mark_done"
const val MED_MARK_EARLY_NOTE_TAG = "med_mark_early_note"
const val MED_SITE_GRID_TAG = "med_site_grid"

fun whenTag(chip: WhenChip) = "med_when_${chip.name}"

fun siteTag(site: InjectionSite) = "medx_site_${site.name}"
