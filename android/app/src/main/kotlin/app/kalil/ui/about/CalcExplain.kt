package app.kalil.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Bmr
import app.kalil.core.target.Mode
import app.kalil.core.target.SafeTarget
import app.kalil.core.target.Sex
import app.kalil.core.target.TargetCalculator
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.repo.DayClock
import app.kalil.domain.CurrentTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 013 FR-I01 page 2 (A-10): what „איך קליל מחשב“ shows — read-only, every number an existing `:core` result:
 * BMR, formula maintenance and the planned deficit from [CurrentTarget.initial] (`TargetResult`), today's target from
 * [CurrentTarget.kcal], the learned maintenance = the latest live `target_history.estimatedTdee`, the stored protein,
 * water and step goals. [example] = no profile yet (first run): a sample, marked as one (F76 B1).
 */
data class CalcExplainUi(
    val example: Boolean,
    val bmrKcal: Int,
    /** The formula's maintenance (BMR × activity). */
    val maintenanceKcal: Int,
    val activity: ActivityLevel,
    val paceKgPerWeek: Double,
    /** `TargetResult.deficitKcal`: the deficit actually planned after the floor / maintenance rule. */
    val deficitKcal: Int,
    val floorKcal: Int,
    /** D-91: the floor is at or above maintenance → the target is maintenance ([capKcal]). */
    val atMaintenance: Boolean,
    /** The maintenance in effect: the learned estimate, else the formula's. */
    val capKcal: Int,
    val targetKcal: Int,
    val manualTargetKcal: Int?,
    val learnedKcal: Int?,
    val proteinG: Int,
    /** The starting rule (1.6 g per kg of goal weight); differs from [proteinG] once he or an offer changed it. */
    val proteinRuleG: Int,
    val waterMl: Int,
    val steps: Int,
    /**
     * Review R-11: the plan started with 1.9.3 (`PlanStart` not null), so the early-weeks rule applies to him. False
     * for an existing plan — that one learned from week two, and the page never says otherwise.
     */
    val newPlan: Boolean = true,
)

object CalcExplain {
    /**
     * The page's numbers for [profile]; null when the formula has no answer (no weigh-in, or out of its bounds) — the
     * page then shows the [example].
     */
    fun of(
        profile: ProfileEntity,
        weightKg: Double?,
        history: List<TargetHistoryEntity>,
        today: String,
        newPlan: Boolean = true,
    ): CalcExplainUi? {
        val kg = weightKg ?: return null
        val initial = CurrentTarget.initial(profile, kg, today) ?: return null
        val live = history.filter { it.deletedAt == null && it.weekStart <= today }
        // The maintenance in effect is the one CurrentTarget caps with (PT-2: one rule): learned, else the formula.
        val cap = CurrentTarget.learnedMaintenance(history, today) ?: initial.tdeeKcal
        // "After learning from you" only once a weekly update really learned (not a "not enough data" row).
        val learned = cap.takeIf { live.any { app.kalil.target.Reason.parse(it.reason).first in LEARNED } }
        val target = CurrentTarget.kcal(profile, kg, today, history)
        return CalcExplainUi(
            example = false,
            bmrKcal = initial.bmrKcal,
            maintenanceKcal = initial.tdeeKcal,
            activity = profile.activityLevel,
            paceKgPerWeek = profile.paceKgPerWeek,
            deficitKcal = initial.deficitKcal,
            floorKcal = profile.calorieFloorKcal,
            // The same rule the target used (SafeTarget.of, D-91), read back — never a second formula.
            atMaintenance = profile.mode == Mode.LOSS &&
                profile.manualTargetKcal == null &&
                SafeTarget.of(target, profile.calorieFloorKcal, cap).atMaintenance,
            capKcal = cap,
            targetKcal = target,
            manualTargetKcal = profile.manualTargetKcal,
            learnedKcal = learned,
            proteinG = profile.proteinTargetG,
            proteinRuleG = TargetCalculator.defaultProteinG(profile.goalWeightKg),
            waterMl = profile.waterGoalMl,
            steps = profile.stepGoal,
            newPlan = newPlan,
        )
    }

    /** F76 B1: before setup — a sample person (90 kg, 180 cm, 35, lightly active, goal 80, 0.5 kg a week). */
    fun example(year: Int = EXAMPLE_YEAR): CalcExplainUi {
        val bmr = Bmr.mifflinStJeor(Sex.MALE, EXAMPLE_WEIGHT, EXAMPLE_HEIGHT, EXAMPLE_AGE)
        val sample = ProfileEntity(
            createdAt = 0,
            updatedAt = 0,
            sex = Sex.MALE,
            birthYear = year - EXAMPLE_AGE,
            heightCm = EXAMPLE_HEIGHT,
            activityLevel = ActivityLevel.LIGHT,
            goalWeightKg = EXAMPLE_GOAL,
            paceKgPerWeek = EXAMPLE_PACE,
            calorieFloorKcal = SafeTarget.defaultFloor(bmr), // a new profile's floor (FR-L20)
            proteinTargetG = TargetCalculator.defaultProteinG(EXAMPLE_GOAL),
        )
        return checkNotNull(of(sample, EXAMPLE_WEIGHT, emptyList(), "$year-06-01")).copy(example = true)
    }

    private val LEARNED = app.kalil.core.target.TargetReason.entries.map { it.name }.toSet()

    private const val EXAMPLE_YEAR = 2026
    private const val EXAMPLE_AGE = 35
    private const val EXAMPLE_HEIGHT = 180.0
    private const val EXAMPLE_WEIGHT = 90.0
    private const val EXAMPLE_GOAL = 80.0
    private const val EXAMPLE_PACE = 0.5
}

/** 013 FR-I01: the calc page's numbers, live from Room (read-only; nothing is written). */
@HiltViewModel
class AboutViewModel
    @Inject
    constructor(
        db: KalilDatabase,
        private val clock: DayClock,
    ) : ViewModel() {
        val calc: StateFlow<CalcExplainUi?> = combine(
            db.profileDao().observe(),
            db.weightEntryDao().observeLatest(),
            db.weightEntryDao().observeFirstWrittenAt(),
            db.targetHistoryDao().observeAll(),
        ) { profile, latest, firstWrittenAt, history ->
            profile?.let {
                // R-11: day 0 follows the first weigh-in's write time (PlanStart), not the whole list (PT-3).
                val newPlan = app.kalil.target.PlanStart.of(clock, it, firstWrittenAt, history) != null
                CalcExplain.of(it, latest?.kg, history, clock.today(), newPlan)
            } ?: CalcExplain.example()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null) // null = still reading

        private companion object {
            const val STOP_MS = 5_000L
        }
    }
