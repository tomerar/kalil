package app.kalil.core.med

import app.kalil.core.habits.WorkoutStats
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.WorkoutType
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * A medication as the summary needs it: its plan (schedule), words, dose text timeline (FR-RX11) and (010 FR-L44)
 * its schedule changes — each past day counts by the plan in force then.
 */
data class SummaryMedInput(
    val plan: MedPlan,
    val name: String,
    val form: MedForm,
    val timeline: List<DoseChange>,
    val schedules: List<ScheduleChange> = emptyList(),
)

/** A live dose row (FR-RX13): [logicalDay] the due date for a scheduled answer, the log day for an extra. */
data class SummaryDoseInput(
    val id: String,
    val medicationId: String,
    val logicalDay: LocalDate,
    val dueAt: Long?,
    val takenAt: Long?,
    val status: DoseStatus?,
    val site: InjectionSite?,
)

/**
 * One day of eating (FR-E41/E42): counted kcal and protein, [complete] = a closed COMPLETE day (the only days the
 * averages use), [logged] = counts for consistency (FR-E60), [low] = a very-low-intake day (FR-RX23).
 */
data class SummaryEatingDay(
    val day: LocalDate,
    val kcal: Int,
    val proteinG: Double,
    val complete: Boolean,
    val logged: Boolean,
    val low: Boolean,
)

/** A walking week (FR-RX42): its Sunday, the minutes and the goal Kalil showed (null = none yet). */
data class SummaryWalkWeek(val weekStart: LocalDate, val minutes: Int, val goal: Int?)

data class SummaryTaskInput(val kind: MedTaskKind, val title: String?, val dueDay: LocalDate?, val doneDay: LocalDate?)

/** Everything [VisitSummary.build] reads, for the range [from]…[to] (logical days, inclusive). */
data class SummaryInput(
    val from: LocalDate,
    val to: LocalDate,
    val now: Long,
    val zone: ZoneId,
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    val name: String? = null,
    val questions: String? = null,
    val medications: List<SummaryMedInput> = emptyList(),
    val doses: List<SummaryDoseInput> = emptyList(),
    val offRanges: List<OffRange> = emptyList(),
    /** Trend values per day (the weight trend line), any order. */
    val trend: Map<LocalDate, Double> = emptyMap(),
    val eating: List<SummaryEatingDay> = emptyList(),
    val proteinTargetG: Double? = null,
    val waterMl: Map<LocalDate, Int> = emptyMap(),
    val waterGoalMl: Int? = null,
    val walking: List<SummaryWalkWeek> = emptyList(),
    val workouts: List<Pair<LocalDate, WorkoutType>> = emptyList(),
    val steps: Map<LocalDate, Int> = emptyMap(),
    val symptoms: List<SymptomLog> = emptyList(),
    val tasks: List<SummaryTaskInput> = emptyList(),
)

/** How one dose line reads: answered, skipped, unmarked (neutral, never „החמצת“), unknown status, or an extra log. */
enum class DoseLineKind { TAKEN, SKIPPED, UNMARKED, UNKNOWN, EXTRA }

data class DoseLine(
    val medicationId: String,
    val date: LocalDate,
    val at: Long?,
    val kind: DoseLineKind,
    val site: InjectionSite?,
)

/** Section 2–3 for one medication: the dose texts in effect in the range, and taken X of Y due. */
data class MedSummary(
    val id: String,
    val name: String,
    val form: MedForm,
    val schedule: MedSchedule,
    val weekday: Int?,
    val timeMin: Int?,
    val timeline: List<DoseChange>,
    val taken: Int,
    val due: Int,
    /** F52 M2: an ended medication stays listed, marked with its last day. */
    val endedDay: LocalDate? = null,
)

data class WeightSummary(
    val first: Double,
    val last: Double,
    val changeKg: Double,
    val changePct: Double,
    val weeklyKg: Double?,
    val fastLoss: Boolean,
)

data class EatingSummary(
    val avgKcal: Int?,
    val avgProteinG: Int?,
    val completeDays: Int,
    val proteinDays: Int?,
    val lowDays: Int,
    val loggedDays: Int,
    val days: Int,
) {
    val loggedPerWeek: Double get() = if (days == 0) 0.0 else loggedDays * DAYS_IN_WEEK / days

    private companion object {
        const val DAYS_IN_WEEK = 7.0
    }
}

data class WaterSummary(val avgMl: Int, val goalMl: Int?, val days: Int)

data class ActivitySummary(
    val walkAvgMin: Int?,
    val walkGoal: Int?,
    val workoutsPerWeek: Double,
    val strengthPerWeek: Double,
    val stepsAvg: Int?,
)

data class SymptomRow(val symptom: Symptom, val days: Int, val worst: Severity)

data class TaskLine(val kind: MedTaskKind, val title: String?, val day: LocalDate?)

/** FR-RX44: the eleven sections as values (no words) — `null` = unknown, never 0. */
data class SummaryReport(
    val from: LocalDate,
    val to: LocalDate,
    val name: String?,
    val medications: List<MedSummary>,
    val doses: List<DoseLine>,
    val offRanges: List<Pair<LocalDate, LocalDate?>>,
    val weight: WeightSummary?,
    val eating: EatingSummary,
    val water: WaterSummary?,
    val activity: ActivitySummary,
    val symptoms: List<SymptomRow>,
    val tasksDone: List<TaskLine>,
    val tasksOpen: List<TaskLine>,
    val questions: String?,
)

/**
 * 009 FR-RX44 (A-10): the visit summary, pure and deterministic. Dues in an off range are neither due nor unmarked
 * (the range is listed instead); averages use complete days only; nothing unknown reads as 0. Kalil reports the
 * user's own dose text and never computes anything about a dose (FR-RX70).
 */
object VisitSummary {
    private const val DAYS_IN_WEEK = 7.0
    private const val LAST_WEEKDAY = 6L
    private const val PERCENT = 100.0
    const val FAST_LOSS_PCT = 1.0
    const val FAST_LOSS_WEEKS = 3.0

    /** A due still open (under 4 h, no answer) is not counted yet — it is neither taken nor unmarked. */
    private const val OPEN_MILLIS = DoseSchedule.UNMARKED_AFTER_MIN * 60_000L

    fun build(input: SummaryInput): SummaryReport {
        val days = ChronoUnit.DAYS.between(input.from, input.to).toInt() + 1
        val inRange = { d: LocalDate -> !d.isBefore(input.from) && !d.isAfter(input.to) }
        val (medications, doses) = doses(input, inRange)
        return SummaryReport(
            from = input.from,
            to = input.to,
            name = input.name?.trim()?.ifEmpty { null },
            medications = medications,
            doses = doses,
            offRanges = offRanges(input),
            weight = weight(input.trend.filterKeys(inRange)),
            eating = eating(input.eating.filter { inRange(it.day) }, input.proteinTargetG, days),
            water = water(input.waterMl.filterKeys(inRange).filterValues { it > 0 }, input.waterGoalMl),
            activity = activity(input, inRange, days),
            symptoms = input.symptoms.filter { inRange(it.day) }.groupBy { it.symptom }.toSortedMap()
                .map { (s, logs) -> SymptomRow(s, logs.map { it.day }.toSet().size, logs.maxOf { it.severity }) },
            tasksDone = input.tasks.filter { it.doneDay?.let(inRange) == true }
                .map { TaskLine(it.kind, it.title, it.doneDay) }.sortedBy { it.day },
            tasksOpen = input.tasks.filter { it.doneDay == null }
                .map { TaskLine(it.kind, it.title, it.dueDay) }.sortedWith(compareBy(nullsLast()) { it.day }),
            questions = input.questions?.trim()?.ifEmpty { null },
        )
    }

    private fun doses(input: SummaryInput, inRange: (LocalDate) -> Boolean): Pair<List<MedSummary>, List<DoseLine>> {
        val start = LogicalDay.bounds(input.from, input.zone, input.dayStartHour).first
        val end = LogicalDay.bounds(input.to, input.zone, input.dayStartHour).second
        val lines = mutableListOf<DoseLine>()
        val meds = input.medications.map { med ->
            val rows = input.doses.filter { it.medicationId == med.plan.id }
            val byId = rows.associateBy { it.id }
            val all = ScheduleTimeline.dues(med.plan, med.schedules, start, end, input.zone, input.dayStartHour)
            val dues = all.filter { d ->
                input.offRanges.none { it.contains(d.at) } && (d.id in byId || d.at + OPEN_MILLIS <= input.now)
            }
            var taken = 0
            dues.forEach { due ->
                val row = byId[due.id]
                val kind = when {
                    row == null -> DoseLineKind.UNMARKED
                    row.status == DoseStatus.TAKEN -> DoseLineKind.TAKEN.also { taken++ }
                    row.status == DoseStatus.SKIPPED -> DoseLineKind.SKIPPED
                    else -> DoseLineKind.UNKNOWN
                }
                lines += DoseLine(med.plan.id, due.date, row?.takenAt ?: due.at, kind, row?.site)
            }
            val dueIds = dues.map { it.id }.toSet()
            rows.filter { it.id !in dueIds && inRange(it.logicalDay) && it.status == DoseStatus.TAKEN }
                .forEach { lines += DoseLine(med.plan.id, it.logicalDay, it.takenAt, DoseLineKind.EXTRA, it.site) }
            MedSummary(
                id = med.plan.id,
                name = med.name,
                form = med.form,
                schedule = med.plan.schedule,
                weekday = med.plan.weekday,
                timeMin = med.plan.timeMin,
                timeline = timeline(med.timeline, input.from, input.to),
                taken = taken,
                due = dues.size,
                endedDay = med.plan.endedDay,
            )
        }
        return meds to lines.sortedWith(compareBy<DoseLine> { it.date }.thenBy { it.at ?: Long.MAX_VALUE })
    }

    /** The text in effect at [from] (else the first), then every change up to [to]. */
    fun timeline(changes: List<DoseChange>, from: LocalDate, to: LocalDate): List<DoseChange> {
        val sorted = changes.sortedBy { it.fromDay }
        val inEffect = sorted.lastOrNull { !it.fromDay.isAfter(from) }
        val later = sorted.filter { it.fromDay.isAfter(from) && !it.fromDay.isAfter(to) }
        return listOfNotNull(inEffect) + later
    }

    private fun offRanges(input: SummaryInput): List<Pair<LocalDate, LocalDate?>> {
        val start = LogicalDay.bounds(input.from, input.zone, input.dayStartHour).first
        val end = LogicalDay.bounds(input.to, input.zone, input.dayStartHour).second
        return input.offRanges.filter { it.from < end && (it.to == null || it.to > start) }.sortedBy { it.from }
            .map { r ->
                LogicalDay.of(r.from, input.zone, input.dayStartHour) to
                    r.to?.let { LogicalDay.of(it, input.zone, input.dayStartHour) }
            }
    }

    private fun weight(trend: Map<LocalDate, Double>): WeightSummary? {
        if (trend.isEmpty()) return null
        val firstDay = trend.keys.min()
        val lastDay = trend.keys.max()
        val first = trend.getValue(firstDay)
        val last = trend.getValue(lastDay)
        val weeks = ChronoUnit.DAYS.between(firstDay, lastDay) / DAYS_IN_WEEK
        val weekly = if (weeks > 0) (last - first) / weeks else null
        val weeklyLossPct = weekly?.let { -it / first * PERCENT } ?: 0.0
        return WeightSummary(
            first = first,
            last = last,
            changeKg = last - first,
            changePct = (last - first) / first * PERCENT,
            weeklyKg = weekly,
            fastLoss = weeks >= FAST_LOSS_WEEKS && weeklyLossPct > FAST_LOSS_PCT,
        )
    }

    private fun eating(days: List<SummaryEatingDay>, proteinTarget: Double?, rangeDays: Int): EatingSummary {
        val complete = days.filter { it.complete }
        return EatingSummary(
            avgKcal = complete.takeIf { it.isNotEmpty() }?.let { c -> Math.round(c.map { it.kcal }.average()).toInt() },
            avgProteinG = complete.takeIf { it.isNotEmpty() }
                ?.let { c -> Math.round(c.map { it.proteinG }.average()).toInt() },
            completeDays = complete.size,
            proteinDays = proteinTarget?.takeIf { complete.isNotEmpty() }
                ?.let { t -> complete.count { it.proteinG >= t } },
            lowDays = days.count { it.low },
            loggedDays = days.count { it.logged },
            days = rangeDays,
        )
    }

    private fun water(days: Map<LocalDate, Int>, goal: Int?): WaterSummary? =
        if (days.isEmpty()) null else WaterSummary(Math.round(days.values.average()).toInt(), goal, days.size)

    private fun activity(input: SummaryInput, inRange: (LocalDate) -> Boolean, days: Int): ActivitySummary {
        val weeks = days / DAYS_IN_WEEK
        val walks = input.walking.filter { inRange(it.weekStart) || inRange(it.weekStart.plusDays(LAST_WEEKDAY)) }
        val workouts = input.workouts.filter { inRange(it.first) }
        val steps = input.steps.filterKeys(inRange).values.filter { it > 0 }
        return ActivitySummary(
            walkAvgMin = walks.takeIf { it.isNotEmpty() }?.let { w ->
                Math.round(w.map { it.minutes }.average()).toInt()
            },
            walkGoal = walks.lastOrNull()?.goal,
            workoutsPerWeek = workouts.size / weeks,
            strengthPerWeek = workouts.count { it.second == WorkoutType.GYM || it.second == WorkoutType.HOME } / weeks,
            stepsAvg = steps.takeIf { it.isNotEmpty() }?.let { s -> Math.round(s.average()).toInt() },
        )
    }

    /** The Sunday of [day]'s week — the same weeks as walking and consistency. */
    fun weekStart(day: LocalDate): LocalDate = WorkoutStats.weekStart(day)
}
