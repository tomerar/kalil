package app.kalil.coach

import app.kalil.core.coach.CoachDay
import app.kalil.core.coach.CoachGoal
import app.kalil.core.coach.CoachInput
import app.kalil.core.coach.CoachToday
import app.kalil.core.day.LoggedDay
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.CoachNoteSource
import app.kalil.core.model.FastingMode
import app.kalil.core.trend.WeightPoint
import app.kalil.core.trend.WeightTrend
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.day.rowState
import app.kalil.domain.ConfirmedWeights
import app.kalil.domain.CurrentTarget
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Gathers the owner's data for [app.kalil.core.coach.CoachContextBuilder] (T089). Reads only. */
@Singleton
class CoachContextLoader
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val food: FoodRepository,
        private val habits: HabitsRepository,
        private val movement: MovementRepository,
        private val insights: InsightsLoader,
        private val knowledge: FoodKnowledge,
        private val clock: DayClock,
    ) {
        /** Null before onboarding (no profile): the coach has nothing to go on. */
        suspend fun load(language: String): CoachInput? {
            val profile = db.profileDao().get() ?: return null
            val now = clock.stamp()
            val today = now.logicalDay
            val minute = LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin)
            val weights = db.weightEntryDao().all().filter { it.deletedAt == null }
            val trend = WeightTrend.compute(
                weights.map { WeightPoint(LocalDate.parse(it.logicalDay), it.kg) },
                ConfirmedWeights.days(weights),
            )
            val latest = weights.maxByOrNull { it.logicalDay }?.kg
            val history = db.targetHistoryDao().all()
            val target = CurrentTarget.kcal(profile, latest, today, history)
            val counted = food.observeDay(today).first().filter { it.counts }
            val eaten = counted.sumOf { it.kcal }.roundToInt()
            val sum = movement.summary()
            val days = (DAYS downTo 1).map { LocalDate.parse(today).minusDays(it.toLong()).toString() }.map { d ->
                day(d)
            }
            return CoachInput(
                language = language,
                goal = CoachGoal(
                    weightKg = latest,
                    trendKg = trend.lastOrNull()?.trendKg,
                    goalKg = profile.goalWeightKg,
                    mode = profile.mode.name,
                    targetKcal = target,
                    proteinTargetG = profile.proteinTargetG,
                    floorKcal = profile.calorieFloorKcal,
                ),
                today = CoachToday(
                    day = today,
                    time = "%02d:%02d".format(Locale.ROOT, minute / HOUR, minute % HOUR),
                    eatenKcal = eaten,
                    remainingKcal = (target - eaten).coerceAtLeast(0),
                    proteinG = counted.sumOf { it.proteinG }.roundToInt(),
                    waterMl = water(today),
                    waterGoalMl = profile.waterGoalMl,
                    mealsLogged = counted.size,
                    fasting = fasting(minute),
                    workoutsThisWeek = "${sum.week.done}/${sum.week.planned}",
                    steps = sum.steps,
                ),
                days = days,
                change14Kg = WeightTrend.change(trend, DAYS),
                patterns = patterns(),
                coachNotes = db.coachNoteDao().all()
                    .filter { it.deletedAt == null && it.source == CoachNoteSource.CLAUDE_REPO }
                    .maxByOrNull { it.fetchedAt }?.content,
                foodKnowledge = knowledge.read(),
            )
        }

        /**
         * One day's counted food, water, workout and steps (also used by the weekly summary); logged by the one rule
         * (008 FR-E60, G8-19).
         */
        suspend fun day(d: String): CoachDay {
            val live = food.observeDay(d).first()
            val counted = live.filter { it.counts }
            val row = db.dayStatusDao().byDay(d)?.takeIf { it.deletedAt == null }?.rowState()
            return CoachDay(
                day = d,
                kcal = counted.sumOf { it.kcal }.roundToInt(),
                proteinG = counted.sumOf { it.proteinG }.roundToInt(),
                waterMl = water(d),
                logged = LoggedDay.isLogged(live.map { it.entry.loggedAt }, clock.nowMillis(), row),
                counted = counted.isNotEmpty(),
                workout = db.workoutLogDao().all().any { it.deletedAt == null && it.logicalDay == d },
                steps = db.stepDayDao().all().firstOrNull { it.deletedAt == null && it.logicalDay == d }?.steps,
            )
        }

        private suspend fun water(day: String) =
            db.waterEntryDao().all().filter { it.deletedAt == null && it.logicalDay == day }.sumOf { it.ml }

        private suspend fun fasting(minute: Int): String? {
            val plan = habits.plan()
            if (plan.mode == FastingMode.OFF) return null
            val state = when (FastingStateMachine.state(plan, minute)) {
                is FastState.Eating, is FastState.Open -> "eating allowed now"
                is FastState.Fasting, is FastState.KitchenClosed -> "fasting / kitchen closed now"
                FastState.Off -> return null
            }
            val window = when (plan.mode) {
                FastingMode.CUTOFF -> "cut-off ${hhmm(plan.cutoffMin)}"
                else -> "window ${hhmm(plan.windowStartMin)}-${hhmm(plan.windowEndMin)}"
            }
            return "${plan.mode.name} $window, $state"
        }

        /** Facts only, in English (the model answers in the owner's language). */
        private suspend fun patterns(): List<String> {
            val i = insights.load().insights ?: return emptyList()
            return listOfNotNull(
                "${i.events} off-schedule eating moments in 30 days; ${i.afterNinePmPercent}% after 21:00",
                i.topReason?.let { "most common reason: ${it.name.lowercase(Locale.ROOT)} (${i.topReasonPercent}%)" },
                "busiest hour: ${i.busiestHour}:00",
                String.format(Locale.ROOT, "per day: weekdays %.1f, weekend %.1f", i.weekdayPerDay, i.weekendPerDay),
            )
        }

        private fun hhmm(m: Int?) = m?.let { "%02d:%02d".format(Locale.ROOT, it / HOUR, it % HOUR) } ?: "-"

        private companion object {
            const val DAYS = 14
            const val HOUR = 60
        }
    }
