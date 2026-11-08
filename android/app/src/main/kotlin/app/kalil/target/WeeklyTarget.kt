package app.kalil.target

import app.kalil.core.target.AdaptiveInput
import app.kalil.core.target.AdaptiveResult
import app.kalil.core.target.AdaptiveTdee
import app.kalil.core.target.DayIntake
import app.kalil.core.trend.WeightPoint
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.domain.CurrentTarget
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** What happened this week, for the notification and the Progress screen. */
data class WeeklyOutcome(val entry: TargetHistoryEntity, val result: AdaptiveResult, val previousTargetKcal: Int)

/**
 * The weekly adaptive update (T072, plan.md §2): once per week (Sunday, or the first day after a
 * missed Sunday) it feeds the last 21 days into [AdaptiveTdee] and writes one target_history row
 * — also when the target stays the same, so the owner always sees why.
 */
@Singleton
class WeeklyTarget
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val clock: DayClock,
    ) {
        suspend fun runIfDue(): WeeklyOutcome? {
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toString()
            val history = db.targetHistoryDao().all().filter { it.deletedAt == null }
            if (history.any { it.weekStart == weekStart }) return null
            val profile = db.profileDao().get() ?: return null

            val weights = db.weightEntryDao().all().filter {
                it.deletedAt == null
            }.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) }
            val latestKg = weights.filter { it.day < today }.maxByOrNull { it.day }?.kg
            val previousTarget = CurrentTarget.kcal(profile, latestKg, today.toString(), history)
            val previousEstimate = history.maxByOrNull { it.weekStart }?.estimatedTdee
                ?: latestKg?.let { CurrentTarget.initial(profile, it, today.toString())?.tdeeKcal }
                ?: previousTarget
            val result = AdaptiveTdee.weekly(
                AdaptiveInput(
                    today = today,
                    intake = intake(today),
                    weights = weights,
                    previousEstimateKcal = previousEstimate,
                    previousTargetKcal = previousTarget,
                    mode = profile.mode,
                    goalWeightKg = profile.goalWeightKg,
                    paceKgPerWeek = profile.paceKgPerWeek,
                    calorieFloorKcal = profile.calorieFloorKcal,
                ),
            )
            val now = clock.nowMillis()
            val entry = when (result) {
                is AdaptiveResult.Updated -> TargetHistoryEntity(
                    DayClock.newId(),
                    now,
                    now,
                    null,
                    weekStart,
                    result.estimateKcal,
                    result.targetKcal,
                    completeDays = result.completeDays,
                    reason = Reason.updated(result),
                    algorithmVersion = ALGORITHM_VERSION,
                )
                is AdaptiveResult.NotEnoughData -> TargetHistoryEntity(
                    DayClock.newId(),
                    now,
                    now,
                    null,
                    weekStart,
                    previousEstimate,
                    previousTarget,
                    completeDays = result.completeDays,
                    reason = Reason.notEnough(result),
                    algorithmVersion = ALGORITHM_VERSION,
                )
            }
            db.targetHistoryDao().upsert(entry)
            return WeeklyOutcome(entry, result, previousTarget)
        }

        /** The 21 days before [today]: counted kcal, counted meals, "marked complete" (T074). */
        private suspend fun intake(today: LocalDate): List<DayIntake> {
            val marked = db.dayStatusDao().all().filter {
                it.deletedAt == null && it.markedComplete
            }.map { it.logicalDay }.toSet()
            return (1..AdaptiveTdee.WINDOW_DAYS).map { today.minusDays(it.toLong()) }.mapNotNull { day ->
                val counted = food.observeDay(day.toString()).first().filter { it.counts }
                if (counted.isEmpty() && day.toString() !in marked) return@mapNotNull null // nothing logged → no data
                DayIntake(day, counted.sumOf { it.kcal }.roundToInt(), counted.size, day.toString() in marked)
            }
        }

        companion object {
            const val ALGORITHM_VERSION = 1
        }
    }

/** target_history.reason: a stable code + numbers, rendered in the owner's language by the UI. */
object Reason {
    fun updated(r: AdaptiveResult.Updated) =
        "${r.reason.name};observed=${r.observedKcal};trend=${"%.2f".format(java.util.Locale.ROOT, r.trendChangeKg)}" +
            (if (r.proposeMaintenance) ";maintenance" else "") + (if (r.regainAlert) ";regain" else "")

    fun notEnough(r: AdaptiveResult.NotEnoughData) =
        "NOT_ENOUGH_DATA;complete=${r.completeDays};required=${r.required};history=${r.historyDays}"

    /** Parses [updated]/[notEnough] back: code + key/values + flags. */
    fun parse(text: String): Pair<String, Map<String, String>> {
        val parts = text.split(';')
        val values = parts.drop(1).associate { p -> p.substringBefore('=') to p.substringAfter('=', "") }
        return parts.first() to values
    }
}
