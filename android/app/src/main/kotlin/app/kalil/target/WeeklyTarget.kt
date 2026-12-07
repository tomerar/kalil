package app.kalil.target

import app.kalil.core.target.AdaptiveInput
import app.kalil.core.target.AdaptiveResult
import app.kalil.core.target.AdaptiveTdee
import app.kalil.core.target.DayIntake
import app.kalil.core.target.NotEnoughReason
import app.kalil.core.trend.WeightPoint
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.WriteClock
import app.kalil.day.dayEntry
import app.kalil.day.rowState
import app.kalil.domain.ConfirmedWeights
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
        /** B1: the one stamper (Hilt injects the app's singleton; hand-built ones use the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
    ) {
        suspend fun runIfDue(): WeeklyOutcome? {
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val sunday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toString()
            val history = db.targetHistoryDao().all().filter { it.deletedAt == null }
            val profile = db.profileDao().get()
            // Already ran this week, or nothing to adapt from yet (no profile / no weight): write nothing.
            if (profile == null || history.any { it.weekStart >= sunday }) return null
            // A late run (missed Sunday) takes effect from today, never retroactively (review L2).
            val weekStart = today.toString()
            val rows = db.weightEntryDao().all().filter { it.deletedAt == null }
            val weights = rows.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) }
            val (previousTarget, previousEstimate) = baseline(profile, weights, history, today) ?: return null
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
                    confirmedDays = ConfirmedWeights.days(rows),
                    planStart = PlanStart.of(clock, profile, rows, history),
                ),
            )
            val now = clock.nowMillis()
            val stamp = stamps.stamp()
            val entry = when (result) {
                is AdaptiveResult.Updated -> TargetHistoryEntity(
                    DayClock.newId(),
                    now,
                    stamp,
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
                    stamp,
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

        /**
         * This week's starting point: current target and last estimate. Never seeded from a fallback
         * (no weight → null, keep the formula; review H2).
         */
        private fun baseline(
            profile: app.kalil.data.entity.ProfileEntity,
            weights: List<WeightPoint>,
            history: List<TargetHistoryEntity>,
            today: LocalDate,
        ): Pair<Int, Int>? {
            val latestKg = weights.filter { it.day <= today }.maxByOrNull { it.day }?.kg ?: return null
            val target = CurrentTarget.kcal(profile, latestKg, today.toString(), history)
            val estimate = history.maxByOrNull { it.weekStart }?.estimatedTdee
                ?: CurrentTarget.initial(profile, latestKg, today.toString())?.tdeeKcal
                ?: return null
            return target to estimate
        }

        /**
         * Maintenance accepted (US5 #5): from today the target is the estimated expenditure — no
         * ±150 walk over several weeks (review M3).
         */
        suspend fun startMaintenance() {
            val today = clock.stamp().logicalDay
            val profile = db.profileDao().get() ?: return
            val history = db.targetHistoryDao().all().filter { it.deletedAt == null }
            val latestKg = db.weightEntryDao().all().filter { it.deletedAt == null && it.logicalDay <= today }
                .maxByOrNull { it.logicalDay }?.kg
            val estimate = history.maxByOrNull { it.weekStart }?.estimatedTdee
                ?: latestKg?.let { CurrentTarget.initial(profile, it, today)?.tdeeKcal } ?: return
            val now = clock.nowMillis()
            val existing = history.firstOrNull { it.weekStart == today }
            val stamp = existing?.let { stamps.stamp(it.updatedAt) } ?: stamps.stamp()
            val target = maxOf(estimate, profile.calorieFloorKcal) // maintenance mode: D-91's cap is for LOSS only
            db.targetHistoryDao().upsert(
                (
                    existing
                        ?: TargetHistoryEntity(
                            DayClock.newId(),
                            now,
                            now,
                            null,
                            today,
                            estimate,
                            target,
                            0,
                            "",
                            ALGORITHM_VERSION,
                        )
                )
                    .copy(
                        updatedAt = stamp,
                        estimatedTdee = estimate,
                        targetKcal = target,
                        reason = "MAINTENANCE;estimate=$estimate",
                    ),
            )
        }

        /**
         * The 21 days before [today]: counted kcal, counted meals, "marked complete" (T074); 008 FR-E42: the day's
         * effective state and its pending photos (`DayState`). A day with nothing logged and no state stays out
         * (unknown ≠ 0); a FASTED or COMPLETE day with no entries is in at 0 kcal.
         */
        private suspend fun intake(today: LocalDate): List<DayIntake> {
            val rows = db.dayStatusDao().all().filter { it.deletedAt == null }.associateBy { it.logicalDay }
            val days = (1..AdaptiveTdee.WINDOW_DAYS).map { today.minusDays(it.toLong()) }.mapNotNull { day ->
                val all = food.observeDay(day.toString()).first()
                val counted = all.filter { it.counts }
                val row = rows[day.toString()]
                val reading = app.kalil.core.day.DayState.of(
                    row?.rowState(),
                    all.map { it.dayEntry() },
                    emptyList(),
                    null,
                    0,
                )
                if (counted.isEmpty() && reading.state == null) return@mapNotNull null // nothing logged → no data
                DayIntake(
                    day,
                    counted.sumOf { it.kcal }.roundToInt(),
                    counted.size,
                    markedComplete = reading.state == app.kalil.core.day.DayStateKind.COMPLETE,
                    state = reading.state,
                    pendingPhotos = reading.pendingPhotos.size,
                )
            }
            // Sick, Travel and Break days never move the target (FR-D09, D-36).
            return app.kalil.core.lifemode.LifeModeRules.countedForTdee(
                days,
                app.kalil.lifemode.LifeModeRepository(db, clock).periods(),
            )
        }

        companion object {
            const val ALGORITHM_VERSION = 1
        }
    }

/** target_history.reason: a stable code + numbers, rendered in the owner's language by the UI. */
object Reason {
    fun updated(r: AdaptiveResult.Updated) =
        "${r.reason.name};observed=${r.observedKcal};estimate=${r.estimateKcal};trend=${"%.2f".format(
            java.util.Locale.ROOT,
            r.trendChangeKg,
        )}" +
            (if (r.proposeMaintenance) ";maintenance" else "") + (if (r.regainAlert) ";regain" else "")

    /** 013 A-8: `EARLY_WEEKS` wins over `NO_WEIGH_INS`; same keys after the code. */
    fun notEnough(r: AdaptiveResult.NotEnoughData) =
        notEnoughCode(r) + ";" +
            "weighins=${r.weighIns};complete=${r.completeDays};required=${r.required};history=${r.historyDays}"

    /** The one order (A-8: EARLY_WEEKS wins) for the stored code and the notification text (013 review PT-9). */
    internal fun notEnoughCode(r: AdaptiveResult.NotEnoughData) = when {
        r.reason == NotEnoughReason.EARLY_WEEKS -> "EARLY_WEEKS"
        r.weighIns < 2 -> "NO_WEIGH_INS"
        else -> "NOT_ENOUGH_DATA"
    }

    /** Parses [updated]/[notEnough] back: code + key/values + flags. */
    fun parse(text: String): Pair<String, Map<String, String>> {
        val parts = text.split(';')
        val values = parts.drop(1).associate { p -> p.substringBefore('=') to p.substringAfter('=', "") }
        return parts.first() to values
    }
}

/**
 * 013 FR-C01 (A-1, review R-1): day 0 of the plan = the earliest of the profile's logical creation day, the day the
 * first live weigh-in was **written** and the first live target week — so a reinstall + Merge restore (a fresh profile
 * `createdAt`; restored rows keep theirs) never restarts the learning, and 30 days of past scale readings imported from
 * Health Connect (or a weigh-in typed for an earlier day) never pull day 0 back. Null for an existing plan.
 */
object PlanStart {
    suspend fun of(
        clock: DayClock,
        profile: app.kalil.data.entity.ProfileEntity,
        weights: List<app.kalil.data.entity.WeightEntryEntity>,
        history: List<TargetHistoryEntity>,
    ): LocalDate? = of(clock, profile, weights.filter { it.deletedAt == null }.minOfOrNull { it.createdAt }, history)

    /** The same with only the write time of the first live weigh-in (013 review PT-3: About needs no weigh-in list). */
    suspend fun of(
        clock: DayClock,
        profile: app.kalil.data.entity.ProfileEntity,
        firstWeightWrittenAt: Long?,
        history: List<TargetHistoryEntity>,
    ): LocalDate? = AdaptiveTdee.planStart(
        clock.day(profile.createdAt),
        firstWeightWrittenAt?.let { clock.day(it) },
        history.filter { it.deletedAt == null }.minOfOrNull { it.weekStart }?.let(LocalDate::parse),
    )

    private suspend fun DayClock.day(millis: Long): LocalDate = LocalDate.parse(stamp(millis).logicalDay)
}
