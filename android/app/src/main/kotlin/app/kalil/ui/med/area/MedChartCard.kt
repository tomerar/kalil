package app.kalil.ui.med.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalil.R
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.core.med.DoseLevel
import app.kalil.core.med.DosePeriod
import app.kalil.core.med.Ingredient
import app.kalil.core.med.MedChartTab
import app.kalil.ui.components.ChartBand
import app.kalil.ui.components.KalilChart
import app.kalil.ui.components.KalilSheet
import app.kalil.ui.components.isolate
import app.kalil.ui.components.shortDate
import app.kalil.ui.components.signedLtr
import app.kalil.ui.haptics.KalilHaptic
import app.kalil.ui.haptics.rememberKalilHaptics
import app.kalil.ui.theme.KalilTheme
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 016 T732 (FR-MA70…MA80): the chart card — a chip per medication when there are several (spec Assumed #6), the two
 * tabs „רמה משוערת“ / „משקל לפי מינון“ only when the level exists (FR-MA70), and each view with its readout and
 * „איך חישבתי“. Nothing on this card reads a value to decide anything (FR-MA73).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedChartCard(
    charts: List<MedChartUi>,
    zone: ZoneId,
    onHowLevel: (LevelUi) -> Unit,
    onHowWeight: () -> Unit,
    onOpenTable: (LevelUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val chart = charts.firstOrNull { it.med.id == chosen } ?: charts.first()
    Surface(
        modifier = modifier.fillMaxWidth().testTag(MED_CHART_TAG),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (charts.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    charts.forEach { c ->
                        FilterChip(
                            selected = c === chart,
                            onClick = { chosen = c.med.id },
                            label = { Text(isolate(c.med.name)) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("med_chart_chip_${c.med.id}"),
                        )
                    }
                }
            }
            val level = chart.level
            var tab by rememberSaveable(chart.med.id, level != null) { mutableStateOf(chart.initial) }
            if (level != null) Tabs(tab) { tab = it }
            if (level != null && tab == MedChartTab.LEVEL) {
                LevelView(level, zone, { onHowLevel(level) }, { onOpenTable(level) })
            } else {
                WeightView(chart.weight, onHowWeight)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(tab: MedChartTab, onTab: (MedChartTab) -> Unit) {
    val roles = KalilTheme.area.med
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        listOf(MedChartTab.LEVEL to R.string.medx_tab_level, MedChartTab.WEIGHT to R.string.medx_tab_weight)
            .forEachIndexed { i, (t, label) ->
                SegmentedButton(
                    selected = tab == t,
                    onClick = { onTab(t) },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = roles.button,
                        activeContentColor = roles.onButton,
                    ),
                    modifier = Modifier.fillMaxHeight().heightIn(min = 48.dp).testTag("med_tab_${t.name}"),
                    label = { Text(stringResource(label), maxLines = 2) },
                )
            }
    }
}

/** FR-MA72: the readout (now, or the scrubbed point) and the curve; one haptic tick per day while scrubbing. */
@Composable
private fun LevelView(level: LevelUi, zone: ZoneId, onHow: () -> Unit, onOpenTable: () -> Unit) {
    var selected by rememberSaveable(level.series.size, level.series.firstOrNull()?.first) {
        mutableStateOf<Int?>(null)
    }
    val haptics = rememberKalilHaptics()
    val locale = LocalConfiguration.current.locales[0]
    val mg = stringResource(R.string.medx_unit_mg)
    val point = selected?.let { level.series.getOrNull(it) }
    // A-13: the readout never sits in the same row as a dose text — only the estimate, its note and the link.
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).heightIn(min = 72.dp).semantics(mergeDescendants = true) {}) {
            Text(
                point?.let { (t, _) -> pointDay(t, zone, locale) } ?: stringResource(R.string.medx_level_now),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    app.kalil.ui.components.ltr(mgNumber(point?.second ?: level.now, locale)),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag(MED_LEVEL_VALUE_TAG),
                )
                Text(mg, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.medx_level_note),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HowLink(onHow)
        }
    }
    LevelChart(
        level,
        zone,
        selected,
        onSelect = { i ->
            val before = selected
            selected = i
            if (i != null && (before == null || before / POINTS_PER_DAY != i / POINTS_PER_DAY)) {
                haptics.perform(KalilHaptic.SEGMENT_FREQUENT_TICK)
            }
        },
        onOpenTable = onOpenTable,
    )
}

/** FR-MA77…MA79: „מאז שהתחלת“, the weight with the dose bands and ▲, and one line per long period. */
@Composable
private fun WeightView(weight: WeightByDoseUi, onHow: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    // A period ends the day before the next one starts (DosePeriod.end = the next start), so bands never overlap.
    val bands = weight.periods.mapIndexed { i, p ->
        val end = if (i < weight.periods.lastIndex) p.end.minusDays(1) else p.end
        ChartBand(p.start, maxOf(p.start, end), stringResource(R.string.medx_band, doseWords(p)))
    }
    val days = ChronoUnit.DAYS.between(weight.from, weight.points.lastOrNull()?.start ?: weight.from) + 1
    val range = when {
        days <= MONTH_SPAN -> ChartRange.MONTH
        days <= QUARTER_SPAN -> ChartRange.QUARTER
        else -> ChartRange.YEAR
    }
    KalilChart(
        topic = ChartTopic.WEIGHT,
        range = range,
        points = weight.points,
        goal = null,
        firstWeek = false,
        onRangeChange = {},
        bands = bands,
        marks = weight.marks,
        customFrom = weight.from,
        readout = { SinceStart(weight.sinceStart, locale, onHow) },
    )
    weight.changes.forEach { (period, change) ->
        val weeks = (ChronoUnit.DAYS.between(period.start, period.end) / WEEK).toInt()
        Text(
            pluralStringResource(
                R.plurals.medx_period_line,
                weeks,
                weeks,
                doseWords(period),
                signedKgNumber(change, locale),
            ),
            fontSize = 14.sp,
            modifier = Modifier.testTag(MED_PERIOD_LINE_TAG),
        )
    }
}

/** FR-MA78: the change since the start through `signedRun` (the minus on the left in Hebrew), never coloured. */
@Composable
private fun SinceStart(change: Double?, locale: Locale, onHow: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(
                stringResource(R.string.medx_since_start),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (change != null) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        signedKgNumber(change, locale),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag(MED_SINCE_TAG),
                    )
                    Text(stringResource(R.string.unit_kg), fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            } else {
                Text(stringResource(R.string.medx_need_weighins), fontSize = 14.sp)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.medx_weight_note),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HowLink(onHow)
        }
    }
}

@Composable
private fun HowLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(MED_HOW_TAG)) {
        Text(stringResource(R.string.medx_how), color = KalilTheme.area.med.text, fontWeight = FontWeight.Bold)
    }
}

/** plan §2.1: the one-time row for a weekly injection without an ingredient or mg, with „הבנתי“. */
@Composable
internal fun LevelHintRow(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    app.kalil.ui.med.MedColors {
        Surface(
            modifier = modifier.fillMaxWidth().testTag(MED_HINT_TAG),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.medx_need_mg), Modifier.weight(1f), fontSize = 14.sp)
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp).testTag(MED_HINT_OK_TAG)) {
                    Text(stringResource(R.string.medx_hint_ok))
                }
            }
        }
    }
}

/** FR-MA74 (A-13, A-14, A-30): the level's „איך חישבתי“ — his marks only, the model, what it doesn't say. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HowLevelSheet(level: LevelUi, onDismiss: () -> Unit) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_HOW_LEVEL_TAG)) {
        HowLevelContent(level)
    }
}

@Composable
internal fun HowLevelContent(level: LevelUi) {
    val p = DoseLevel.PARAMS.getValue(level.ingredient)
    val tirz = level.ingredient == Ingredient.TIRZEPATIDE
    val hours = p.peakHours
    val model = stringResource(
        R.string.medx_how_level_model,
        stringResource(if (tirz) R.string.medx_ing_tirz else R.string.medx_ing_sema),
        stringResource(if (tirz) R.string.medx_half_tirz else R.string.medx_half_sema),
        p.bioavailabilityPercent,
        pluralStringResource(R.plurals.medx_hours, hours, hours),
        stringResource(if (tirz) R.string.medx_src_tirz else R.string.medx_src_sema),
    )
    SheetColumn {
        SheetTitle(stringResource(R.string.medx_how))
        Text(stringResource(R.string.medx_how_level_lead), fontSize = 15.sp)
        Section(R.string.medx_how_level_in_h, stringResource(R.string.medx_how_level_in))
        level.since?.let { Text(stringResource(R.string.medx_how_level_since, shortDate(it)), fontSize = 14.sp) }
        Section(R.string.medx_how_level_model_h, model)
        Section(R.string.medx_how_level_adds_h, stringResource(R.string.medx_how_level_adds))
        Section(R.string.medx_how_level_not_h, stringResource(R.string.medx_how_level_not))
        Section(R.string.medx_how_level_other_h, stringResource(R.string.medx_how_level_other))
    }
}

/** FR-MA80: the weight's „איך חישבתי“ with the link to Kalil's trend method. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HowWeightSheet(onDismiss: () -> Unit, onOpenTrend: () -> Unit) {
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_HOW_WEIGHT_TAG)) {
        SheetColumn {
            SheetTitle(stringResource(R.string.medx_how))
            Text(stringResource(R.string.medx_how_weight_lead), fontSize = 15.sp)
            Text(stringResource(R.string.medx_how_weight_body), fontSize = 15.sp)
            TextButton(onClick = onOpenTrend, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.medx_how_weight_link), color = KalilTheme.area.med.text)
            }
        }
    }
}

/** FR-MA72 („פתח את הטבלה“): the estimate at 12:00 of each of the 28 days, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevelTableSheet(level: LevelUi, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val mg = stringResource(R.string.medx_unit_mg)
    KalilSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MED_TABLE_TAG)) {
        SheetTitle(stringResource(R.string.medx_table_title), Modifier.padding(horizontal = 24.dp))
        LazyColumn(Modifier.padding(horizontal = 24.dp)) {
            items(level.table.asReversed(), key = { it.first.toString() }) { (day, v) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)} ${shortDate(day)}",
                        Modifier.weight(1f),
                    )
                    Text("${app.kalil.ui.components.ltr(mgNumber(v, locale))} $mg")
                }
            }
        }
    }
}

@Composable
private fun SheetColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.semantics { heading() },
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun Section(heading: Int, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(heading),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.semantics { heading() },
        )
        Text(body, fontSize = 15.sp)
    }
}

/** „2.5 מ״ג“ when the period has mg, its dose text otherwise. */
@Composable
private fun doseWords(p: DosePeriod): String = p.mg?.let {
    stringResource(R.string.medx_mg_value, app.kalil.ui.components.ltr(mgWhole(it)))
} ?: isolate(p.text)

/** 2.5 → „2.5“, 5.0 → „5“. */
private fun mgWhole(v: Double): String =
    if (v == kotlin.math.floor(v)) v.toLong().toString() else v.toBigDecimal().stripTrailingZeros().toPlainString()

/** FR-MA78: „−2.4“ through `signedRun` in Hebrew; the real minus sign, never a colour. */
@Composable
private fun signedKgNumber(v: Double, locale: Locale): String =
    signedLtr(String.format(locale, "%+.1f", v).replace('-', '−'))

private const val MONTH_SPAN = 56L
private const val QUARTER_SPAN = 98L
private const val WEEK = 7L
const val MED_CHART_TAG = "med_chart"
const val MED_HOW_TAG = "med_chart_how"
const val MED_HOW_LEVEL_TAG = "med_how_level"
const val MED_HOW_WEIGHT_TAG = "med_how_weight"
const val MED_TABLE_TAG = "med_level_table"
const val MED_HINT_TAG = "med_level_hint"
const val MED_HINT_OK_TAG = "med_level_hint_ok"
const val MED_LEVEL_VALUE_TAG = "med_level_value"
const val MED_SINCE_TAG = "med_since_start"
const val MED_PERIOD_LINE_TAG = "med_period_line"
