package app.kalil.ui.med.area

import androidx.compose.runtime.Immutable
import app.kalil.core.chart.ChartPoint
import app.kalil.core.chart.ChartSeries
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.DoseLevel
import app.kalil.core.med.DosePeriod
import app.kalil.core.med.DosePeriods
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.HeroKind
import app.kalil.core.med.Ingredient
import app.kalil.core.med.MedChart
import app.kalil.core.med.MedChartTab
import app.kalil.core.med.MedSchedule
import app.kalil.data.entity.MedDoseEntity
import app.kalil.data.entity.MedicationEntity
import app.kalil.med.mark
import java.time.LocalDate
import java.time.ZoneId

/**
 * 016 FR-MA72 (D-120): the estimated level of one medication — an average model, never a measurement, never read by
 * anything but this card, its TalkBack summary, its table and its „איך חישבתי“ sheet (FR-MA73, SC-MA6). [series] is a
 * point every 3 hours over the last 28 days up to now (oldest first), [doses] the counted marks' times, [since] the day
 * counting starts when older marks of another ingredient were left out (A-30).
 */
@Immutable
data class LevelUi(
    val ingredient: Ingredient,
    val series: List<Pair<Long, Double>>,
    val doses: List<Long>,
    val now: Double,
    val ticks: List<Double>,
    val since: LocalDate?,
    val table: List<Pair<LocalDate, Double>>,
)

/**
 * 016 FR-MA77…MA79: weight by dose — the weight [points] from [from] to today, the dose [periods] behind them, ▲ on the
 * [marks] days, the change „מאז שהתחלת“ ([sinceStart], null with fewer than 2 trend days) and each long enough period's
 * change ([changes], newest first).
 */
@Immutable
data class WeightByDoseUi(
    val points: List<ChartPoint>,
    val from: LocalDate,
    val periods: List<DosePeriod>,
    val marks: List<LocalDate>,
    val sinceStart: Double?,
    val changes: List<Pair<DosePeriod, Double>>,
) {
    val hasData: Boolean get() = points.any { it.trend != null || it.value != null }
}

/** 016 FR-MA70…MA80: one medication's chart card — the level tab only when [level] exists. */
@Immutable
data class MedChartUi(
    val med: MedicationEntity,
    val level: LevelUi?,
    val weight: WeightByDoseUi,
    val initial: MedChartTab,
) {
    /** FR-MA11 (6): the card shows only when it has something to show. */
    val shown: Boolean get() = level != null || weight.hasData
}

/** 016 T732: the chart cards of the area, from the module's rows and his weight (plan §6). */
object MedCharts {
    private const val DAY = 86_400_000L

    /**
     * Every active scheduled medication by `sortOrder` that has something to show, the curve-eligible ones first
     * (spec Assumed #6: the chart opens on the first, a chip switches). [kinds] = each medication's hero state now.
     */
    @Suppress("LongParameterList")
    fun build(
        meds: List<MedicationEntity>,
        doses: List<MedDoseEntity>,
        kinds: Map<String, HeroKind>,
        weighIns: Map<LocalDate, Double>,
        trend: Map<LocalDate, Double>,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): List<MedChartUi> {
        val today = LogicalDay.of(now, zone, dsh)
        return meds.filter { it.schedule != MedSchedule.NONE }
            .filter { m -> m.endedDay?.let { !LocalDate.parse(it).isBefore(today) } ?: true }
            .sortedBy { it.sortOrder }
            .map { chartOf(it, doses, kinds[it.id], weighIns, trend, now, zone, dsh) }
            .filter { it.shown }
            .sortedBy { if (it.level != null) 0 else 1 }
    }

    @Suppress("LongParameterList")
    private fun chartOf(
        med: MedicationEntity,
        doses: List<MedDoseEntity>,
        kind: HeroKind?,
        weighIns: Map<LocalDate, Double>,
        trend: Map<LocalDate, Double>,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): MedChartUi {
        val today = LogicalDay.of(now, zone, dsh)
        val marks = doses.filter { it.medicationId == med.id && it.deletedAt == null }.map { it.mark() }
        val level = levelOf(med, marks, now, zone, dsh)
        val start = LocalDate.parse(med.startDay)
        val from = MedChart.weightFrom(start, today)
        val periods = DosePeriods.periods(marks, zone, dsh, today)
        val weight = WeightByDoseUi(
            points = ChartSeries.weightSpan(weighIns, trend, from, today),
            from = from,
            periods = periods,
            marks = marks.filter { it.status == DoseStatus.TAKEN }
                .mapNotNull { m -> m.takenAt?.let { LogicalDay.of(it, zone, dsh) } },
            sinceStart = DosePeriods.sinceStart(trend.filterKeys { !it.isAfter(today) }, start),
            changes = periods.mapNotNull { p -> DosePeriods.change(trend, p)?.let { p to it } }.asReversed(),
        )
        val withMg = marks.count { it.status == DoseStatus.TAKEN && it.doseMg != null && it.takenAt != null }
        return MedChartUi(med, level, weight, MedChart.initialTab(level != null, withMg, kind))
    }

    /** FR-MA70…MA72 (A-30): null unless the medication may have a curve. */
    private fun levelOf(
        med: MedicationEntity,
        marks: List<app.kalil.core.med.DoseMark>,
        now: Long,
        zone: ZoneId,
        dsh: Int,
    ): LevelUi? {
        val ingredient = med.ingredient?.takeIf { DoseLevel.eligible(med.form, med.schedule, it, marks) }
            ?: return null
        val params = DoseLevel.PARAMS[ingredient] ?: return null
        val changes = DoseChanges.decode(med.doseChangesJson)
            .ifEmpty { listOf(DoseChange(LocalDate.parse(med.startDay), med.doseText, med.doseMg, ingredient)) }
        val (counted, since) = DoseLevel.dosesOf(med.id, marks, changes, ingredient, zone, dsh)
        if (counted.isEmpty()) return null
        val from = now - DoseLevel.WINDOW_DAYS * DAY
        val series = DoseLevel.series(from, now, counted, params)
        val today = LogicalDay.of(now, zone, dsh)
        return LevelUi(
            ingredient = ingredient,
            series = series,
            doses = counted.map { it.first }.filter { it >= from },
            now = DoseLevel.at(now, counted, params),
            ticks = MedChart.levelTicks(series.maxOfOrNull { it.second } ?: 0.0),
            since = since,
            table = MedChart.dailyNoon(today.minusDays(DoseLevel.WINDOW_DAYS - 1L), today, counted, params, zone),
        )
    }
}
