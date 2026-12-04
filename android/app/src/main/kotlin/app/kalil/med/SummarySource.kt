package app.kalil.med

import app.kalil.core.day.DayStateKind
import app.kalil.core.med.DoseChange
import app.kalil.core.med.DoseChanges
import app.kalil.core.med.LowIntake
import app.kalil.core.med.SummaryDoseInput
import app.kalil.core.med.SummaryEatingDay
import app.kalil.core.med.SummaryInput
import app.kalil.core.med.SummaryMedInput
import app.kalil.core.med.SummaryTaskInput
import app.kalil.core.med.SummaryWalkWeek
import app.kalil.core.med.VisitSummary
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.day.CloseDaySource
import app.kalil.domain.ConfirmedWeights
import app.kalil.movement.MovementRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The summary's range choices (FR-RX44): since the last shared summary (the default; the start when there is none),
 * 4, 8 or 12 weeks, or since the first medication's start — never more than 12 weeks.
 */
enum class SummaryRange(val weeks: Long?) { SINCE_LAST(null), W4(4), W8(8), W12(12), SINCE_START(null) }

/**
 * 009 T572 (FR-RX44): reads everything [VisitSummary.build] needs for a range from Room, on the phone only. The
 * builder is pure `:core`; this only collects rows (counted kcal and protein per day, complete days, the trend, …).
 */
@Singleton
class SummarySource
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val repo: MedicationRepository,
        private val food: FoodRepository,
        private val closeDay: CloseDaySource,
        private val movement: MovementRepository,
        private val clock: DayClock,
    ) {
        /** The first and last logical day of [range], ending today. */
        suspend fun days(range: SummaryRange): Pair<LocalDate, LocalDate> {
            val today = LocalDate.parse(clock.today())
            val longest = today.minusWeeks(MAX_WEEKS).plusDays(1)
            val start = repo.medications().minOfOrNull { LocalDate.parse(it.startDay) }?.coerceAtLeast(longest)
                ?: today.minusWeeks(DEFAULT_WEEKS).plusDays(1)
            val from = when {
                range == SummaryRange.SINCE_LAST -> lastShared()?.coerceIn(longest, today) ?: start
                range.weeks == null -> start
                else -> today.minusWeeks(range.weeks).plusDays(1)
            }
            return from to today
        }

        /** D9-05: the end day of the last summary he shared (`lastSummaryTo`) — the next one starts there. */
        suspend fun lastShared(): LocalDate? =
            repo.settings()?.lastSummaryTo?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        /** D9-05 (FR-RX44): a summary of [range] was shared. */
        suspend fun shared(range: SummaryRange) = repo.markSummaryShared(days(range).second.toString())

        suspend fun input(range: SummaryRange, name: String?, questions: String?): SummaryInput {
            val (from, to) = days(range)
            val profile = db.profileDao().get()
            val settings = repo.settings()
            return SummaryInput(
                from = from,
                to = to,
                now = clock.nowMillis(),
                zone = clock.zone(),
                dayStartHour = clock.dayStartHour(),
                name = name,
                // His own words keep their own direction inside a Hebrew page („?Example question“ otherwise).
                questions = questions?.takeIf { it.isNotBlank() }?.lines()
                    ?.joinToString("\n") { app.kalil.ui.components.isolate(it) },
                medications = repo.medications().map { m ->
                    val timeline = DoseChanges.decode(m.doseChangesJson)
                        .ifEmpty { listOf(DoseChange(LocalDate.parse(m.startDay), m.doseText)) }
                    SummaryMedInput(m.plan(), m.name, m.form, timeline, DoseChanges.decodeSchedules(m.doseChangesJson))
                },
                doses = repo.doses().map { d ->
                    SummaryDoseInput(
                        d.id,
                        d.medicationId,
                        LocalDate.parse(d.logicalDay),
                        d.dueAt,
                        d.takenAt,
                        d.status,
                        d.site,
                    )
                },
                offRanges = repo.offRanges(settings),
                trend = trend(),
                eating = eating(from, to, profile?.calorieFloorKcal ?: 0),
                proteinTargetG = profile?.proteinTargetG?.takeIf { it > 0 }?.toDouble(),
                waterMl = db.waterEntryDao().observeDayTotals(from.toString(), to.toString()).first()
                    .associate { LocalDate.parse(it.day) to it.ml },
                waterGoalMl = profile?.waterGoalMl,
                walking = walking(from, to),
                workouts = db.workoutLogDao().all()
                    .filter {
                        it.deletedAt == null && it.logicalDay >= from.toString() && it.logicalDay <= to.toString()
                    }
                    .map { LocalDate.parse(it.logicalDay) to it.type },
                steps = db.stepDayDao().all().filter { it.deletedAt == null }
                    .associate { LocalDate.parse(it.logicalDay) to it.steps },
                symptoms = repo.sideEffectsSince(from.toString()).map { it.log() },
                tasks = repo.tasks().map { t ->
                    SummaryTaskInput(
                        t.kind,
                        t.title,
                        t.dueDay?.let(LocalDate::parse),
                        t.doneAt?.let {
                            app.kalil.core.logicalday.LogicalDay.of(it, clock.zone(), clock.dayStartHour())
                        },
                    )
                },
            )
        }

        private suspend fun trend(): Map<LocalDate, Double> {
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            return WeightTrend.compute(
                weights.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(weights),
            ).associate { it.day to it.trendKg }
        }

        /** One row per day with food or a state: counted kcal and protein, complete, logged, low (FR-RX23). */
        private suspend fun eating(from: LocalDate, to: LocalDate, floor: Int): List<SummaryEatingDay> =
            (0..ChronoUnit.DAYS.between(from, to)).mapNotNull { i ->
                val day = from.plusDays(i)
                val data = closeDay.read(day.toString())
                if (!data.hasEntries && data.reading.state == null) return@mapNotNull null
                val counted = food.observeDay(day.toString()).first().filter { it.counts }
                val kcal = counted.sumOf { it.kcal }.toInt()
                SummaryEatingDay(
                    day = day,
                    kcal = kcal,
                    proteinG = counted.sumOf { it.proteinG },
                    complete = data.reading.state == DayStateKind.COMPLETE,
                    logged = true,
                    low = floor > 0 && LowIntake.lowDay(kcal, floor, data.reading),
                )
            }

        private suspend fun walking(from: LocalDate, to: LocalDate): List<SummaryWalkWeek> {
            val days = movement.walkMinutes(VisitSummary.weekStart(from))
            val goal = runCatching { movement.walkWeek(keep = false).goal }.getOrNull()
            val last = VisitSummary.weekStart(to)
            return generateSequence(VisitSummary.weekStart(from)) { it.plusWeeks(1) }.takeWhile { !it.isAfter(last) }
                .map { w ->
                    SummaryWalkWeek(w, app.kalil.core.habits.WalkMinutes.week(days, w), goal.takeIf { w == last })
                }
                .filter { it.minutes > 0 || it.goal != null }
                .toList()
        }

        private companion object {
            const val MAX_WEEKS = 12L
            const val DEFAULT_WEEKS = 4L
        }
    }
