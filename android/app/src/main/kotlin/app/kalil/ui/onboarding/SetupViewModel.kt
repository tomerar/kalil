package app.kalil.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.Language
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.core.target.ActivityLevel
import app.kalil.core.target.Bmr
import app.kalil.core.target.Onboarding
import app.kalil.core.target.SafeTarget
import app.kalil.core.target.Sex
import app.kalil.core.target.TargetCalculator
import app.kalil.core.target.TargetInput
import app.kalil.core.target.TargetResult
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** 003 FR-E12 (U-O-13): each error names the field and says the range or the reason. */
enum class FieldError { REQUIRED, OUT_OF_RANGE, GOAL_NOT_BELOW }

/** Raw form text (numbers accept "," or "."), plus the derived preview from :core. */
data class SetupUiState(
    val step: Int = 0,
    val sex: Sex = Sex.MALE,
    val birthYear: String = "",
    val heightCm: String = "",
    val weightKg: String = "",
    /** 013 FR-C02: new profiles start at SEDENTARY; editing loads the stored level. */
    val activity: ActivityLevel = Onboarding.DEFAULT_ACTIVITY,
    val goalWeightKg: String = "",
    val paceKgPerWeek: Double = DEFAULT_PACE,
    val manualTargetOn: Boolean = false,
    val manualTarget: String = "",
    val errors: Map<String, FieldError> = emptyMap(),
    val preview: TargetResult? = null,
    val maxPace: Double = DEFAULT_MAX_PACE,
    val weeksToGoal: Int? = null,
    /** Projected date to reach the goal (from the injected clock, not the composable). */
    val goalDate: LocalDate? = null,
    val saving: Boolean = false,
    /** Opened from Settings › My goal (re-audit A-02): the last button says "Save". */
    val editing: Boolean = false,
    /** 010 FR-L20 (A-8): the stored floor when editing; null on a new profile (the per-body default is used). */
    val floorKcal: Int? = null,
    /** A floor under 1,200 waiting for the second warning's „כן“ (A-7). */
    val pendingFloor: Int? = null,
    /** 010 FR-L21: the goal is under BMI 18.5 — the confirm dialog is open. */
    val lowGoalAsk: Boolean = false,
    /** He confirmed this low goal once (reset when the goal or height changes). */
    val lowGoalConfirmed: Boolean = false,
) {
    /** 010 FR-L21: the age (from the birth year and [currentYear]) is under 18 — a kind note on the goal step. */
    fun minor(currentYear: Int): Boolean =
        birthYear.toIntOrNull()?.let { app.kalil.core.target.GoalCheck.minor(currentYear - it) } ?: false

    companion object {
        const val DEFAULT_PACE = 0.5
        const val DEFAULT_MAX_PACE = 1.0
        const val MIN_PACE = 0.1
    }
}

sealed interface SetupEvent {
    data class SexChanged(val sex: Sex) : SetupEvent

    data class Field(val key: String, val value: String) : SetupEvent

    data class ActivityChanged(val level: ActivityLevel) : SetupEvent

    data class PaceChanged(val kg: Double) : SetupEvent

    data class ManualTargetToggled(val on: Boolean) : SetupEvent

    /** 010 FR-L20: the floor's −/+ (steps of 50, 1,000–3,000). */
    data class FloorChanged(val kcal: Int) : SetupEvent

    /** The second warning (under 1,200): [apply] true = „כן, לשנות“. */
    data class FloorConfirmed(val apply: Boolean) : SetupEvent

    /** 010 FR-L21: the low-goal dialog — [keep] true = save this goal anyway. */
    data class LowGoalConfirmed(val keep: Boolean, val language: Language) : SetupEvent

    data object Next : SetupEvent

    data object Back : SetupEvent

    data class Finish(val language: Language) : SetupEvent
}

/** What survives process death (F01 I1): the owner's typed values and the step. */
@kotlinx.serialization.Serializable
private data class SetupDraft(
    val step: Int,
    val sex: Sex,
    val birthYear: String,
    val heightCm: String,
    val weightKg: String,
    val activity: ActivityLevel,
    val goalWeightKg: String,
    val paceKgPerWeek: Double,
    val manualTargetOn: Boolean,
    val manualTarget: String,
    val floorKcal: Int? = null,
)

/** Onboarding steps 3–4 (ux-flows §9, T035): profile + goal → TargetCalculator (:core). */
@HiltViewModel
class SetupViewModel
    @Inject
    constructor(
        private val handle: androidx.lifecycle.SavedStateHandle,
        private val db: KalilDatabase,
        private val profiles: ProfileRepository,
        private val weights: WeightRepository,
        private val settings: SettingsStore,
        private val clock: DayClock,
        /** B1 (BUG-023): the profile and the first meal windows are stamped by the one WriteClock. */
        private val stamps: app.kalil.data.repo.WriteClock = app.kalil.data.repo.WriteClock.forDatabase(clock, db),
    ) : ViewModel() {
        private val _state = MutableStateFlow(SetupUiState())
        val state: StateFlow<SetupUiState> = _state.asStateFlow()

        /** SM-F-02: one event per save, consumed once — Back to this step never bounces forward again. */
        private val _done = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.BUFFERED)
        val done: kotlinx.coroutines.flow.Flow<Unit> = _done.receiveAsFlow()

        init {
            handle.get<String>(DRAFT)?.let {
                runCatching { draftJson.decodeFromString<SetupDraft>(it) }.getOrNull()
            }?.let { d ->
                _state.update {
                    it.copy(
                        step = d.step,
                        sex = d.sex,
                        birthYear = d.birthYear,
                        heightCm = d.heightCm,
                        weightKg = d.weightKg,
                        activity = d.activity,
                        goalWeightKg = d.goalWeightKg,
                        paceKgPerWeek = d.paceKgPerWeek,
                        manualTargetOn = d.manualTargetOn,
                        manualTarget = d.manualTarget,
                        floorKcal = d.floorKcal,
                    )
                }
                recompute()
            } ?: viewModelScope.launch { resumeSaved() }
            // 013 T647 (A-2) + R-6: a safety offer accepted after this step (Settings › „היעד שלי“, or onboarding's
            // check and then Back to the goal) changes the stored pace / floor / manual target — show them, so „סיום“
            // never writes the old values back.
            viewModelScope.launch { profiles.observe().collect { it?.let(::storedChanged) } }
            // Every change is mirrored into the saved state.
            viewModelScope.launch {
                _state.collect { s ->
                    handle[DRAFT] = draftJson.encodeToString(
                        SetupDraft(
                            s.step,
                            s.sex,
                            s.birthYear,
                            s.heightCm,
                            s.weightKg,
                            s.activity,
                            s.goalWeightKg,
                            s.paceKgPerWeek,
                            s.manualTargetOn,
                            s.manualTarget,
                            s.floorKcal,
                        ),
                    )
                }
            }
        }

        /**
         * Re-audit A-02: Settings › My goal opens the same two steps, filled in from his profile and last weigh-in;
         * saving keeps everything else in the profile (language, floor, goals for water and steps).
         */
        fun editExisting() = viewModelScope.launch {
            if (editing) return@launch
            val p = profiles.get() ?: return@launch
            editing = true
            stored = p
            if (handle.get<String>(DRAFT) != null && _state.value.heightCm.isNotEmpty()) return@launch
            val kg = weights.observeLatest().first()?.kg
            loadedWeight = kg
            _state.update {
                it.copy(
                    editing = true,
                    step = 0,
                    sex = p.sex,
                    birthYear = p.birthYear.toString(),
                    heightCm = p.heightCm.fmtKg(),
                    weightKg = kg?.fmtKg().orEmpty(),
                    activity = p.activityLevel,
                    goalWeightKg = p.goalWeightKg.fmtKg(),
                    paceKgPerWeek = p.paceKgPerWeek,
                    manualTargetOn = p.manualTargetKcal != null,
                    manualTarget = p.manualTargetKcal?.toString().orEmpty(),
                    floorKcal = p.calorieFloorKcal, // A-8: the stored floor, never recomputed
                )
            }
            recompute()
        }

        private var editing = false

        /** The stored profile as last seen (the first one is only remembered; later changes are shown). */
        private var stored: ProfileEntity? = null

        private fun storedChanged(now: ProfileEntity) {
            val was = stored
            stored = now
            if (was == null) return
            val pace = now.paceKgPerWeek != was.paceKgPerWeek
            val floor = now.calorieFloorKcal != was.calorieFloorKcal
            val manual = now.manualTargetKcal != was.manualTargetKcal
            if (!pace && !floor && !manual) return
            _state.update {
                it.copy(
                    paceKgPerWeek = if (pace) now.paceKgPerWeek else it.paceKgPerWeek,
                    floorKcal = if (floor) now.calorieFloorKcal else it.floorKcal,
                    manualTargetOn = if (manual) now.manualTargetKcal != null else it.manualTargetOn,
                    manualTarget = if (manual) now.manualTargetKcal?.toString() ?: it.manualTarget else it.manualTarget,
                )
            }
            recompute()
        }

        /**
         * SM-F-01: onboarding resumed at this step after a swipe-away. The typed values are gone with the process;
         * a profile saved earlier (Back from Day) fills the form, and the goal sub-step comes back only then.
         */
        private suspend fun resumeSaved() {
            val sub = settings.onboardingProgress()?.takeIf { it.step == OnboardingStep.PROFILE }?.profileSubStep
            val p = profiles.get()
            if (sub == null || p == null || editing) return
            val kg = weights.observeLatest().first()?.kg ?: return
            _state.update {
                it.copy(
                    step = sub,
                    sex = p.sex,
                    birthYear = p.birthYear.toString(),
                    heightCm = p.heightCm.fmtKg(),
                    weightKg = kg.fmtKg(),
                    activity = p.activityLevel,
                    goalWeightKg = p.goalWeightKg.fmtKg(),
                    paceKgPerWeek = p.paceKgPerWeek,
                    manualTargetOn = p.manualTargetKcal != null,
                    manualTarget = p.manualTargetKcal?.toString().orEmpty(),
                )
            }
            recompute()
        }

        /** The last weigh-in shown when editing: saving the same number again is not a new weigh-in. */
        private var loadedWeight: Double? = null

        fun onEvent(e: SetupEvent) {
            when (e) {
                is SetupEvent.SexChanged -> update { copy(sex = e.sex) }
                is SetupEvent.ActivityChanged -> update { copy(activity = e.level) }
                is SetupEvent.PaceChanged -> update { copy(paceKgPerWeek = e.kg) }
                is SetupEvent.ManualTargetToggled -> update { copy(manualTargetOn = e.on) }
                is SetupEvent.FloorChanged -> floorChanged(e.kcal)
                is SetupEvent.LowGoalConfirmed -> lowGoalConfirmed(e)
                is SetupEvent.FloorConfirmed -> update {
                    copy(floorKcal = if (e.apply) pendingFloor ?: floorKcal else floorKcal, pendingFloor = null)
                }
                is SetupEvent.Field -> update { fieldChanged(e.key, e.value) }
                SetupEvent.Next -> next()
                SetupEvent.Back -> {
                    _state.update { it.copy(step = 0) }
                    viewModelScope.launch { settings.setOnboardingProfileSubStep(0) }
                }
                is SetupEvent.Finish -> finish(e.language)
            }
        }

        /** 010 FR-L21: the low-goal question answered — keeping the goal saves at once. */
        private fun lowGoalConfirmed(e: SetupEvent.LowGoalConfirmed) {
            _state.update { it.copy(lowGoalAsk = false, lowGoalConfirmed = e.keep) }
            if (e.keep) finish(e.language)
        }

        /** 010 FR-L20, A-7: a floor below the warning line asks a second time before it is used. */
        private fun floorChanged(raw: Int) {
            val kcal = SafeTarget.clampFloor(raw)
            val current = _state.value.floorKcal ?: kcal
            if (kcal < SafeTarget.FLOOR_WARN_BELOW && current >= SafeTarget.FLOOR_WARN_BELOW) {
                _state.update { it.copy(pendingFloor = kcal) } // A-7: the second warning first
            } else {
                update { copy(floorKcal = kcal) }
            }
        }

        /** A changed goal or height asks the low-goal question again (FR-L21). */
        private fun SetupUiState.fieldChanged(key: String, value: String): SetupUiState {
            val changed = withField(key, value)
            return if (key == GOAL || key == HEIGHT) changed.copy(lowGoalConfirmed = false) else changed
        }

        private fun SetupUiState.withField(key: String, value: String): SetupUiState = when (key) {
            BIRTH_YEAR -> copy(birthYear = value.digitsOnly(YEAR_DIGITS))
            HEIGHT -> copy(heightCm = value.decimal())
            WEIGHT -> copy(weightKg = value.decimal())
            GOAL -> copy(goalWeightKg = value.decimal())
            MANUAL -> copy(manualTarget = value.digitsOnly(KCAL_DIGITS))
            else -> this
        }.copy(errors = errors - key)

        private fun next() {
            val errs = validateProfile(_state.value)
            _state.update { it.copy(errors = errs, step = if (errs.isEmpty()) 1 else 0) }
            recompute()
            if (errs.isEmpty()) viewModelScope.launch { settings.setOnboardingProfileSubStep(1) }
        }

        private fun update(block: SetupUiState.() -> SetupUiState) {
            _state.update(block)
            recompute()
        }

        /** Live preview: target, pace cap (1%/week) and weeks to goal — all from :core. */
        private fun recompute() {
            val s = _state.value
            // Hotfix 1.0.1: recompute runs on every keystroke, so "9" (on the way to "92") is a real
            // value here. Ignore weights outside the valid range, and never let the pace range be empty
            // (1% of 9 kg = 0.09 < MIN_PACE made coerceIn throw → crash on the first digit).
            val weight = s.weightKg.toKg()
                ?.takeIf { it in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG } ?: return
            val maxPace = TargetCalculator.maxPaceKgPerWeek(weight)
                .coerceIn(SetupUiState.MIN_PACE, SetupUiState.DEFAULT_MAX_PACE)
            val pace = s.paceKgPerWeek.coerceIn(SetupUiState.MIN_PACE, maxPace)
            val weeks = s.goalWeightKg.toKg()?.let { goal -> TargetCalculator.weeksToGoal(weight, goal, pace) }
            val input = input(s.copy(paceKgPerWeek = pace))
            _state.update {
                it.copy(
                    maxPace = maxPace,
                    paceKgPerWeek = pace,
                    preview = input?.let { i -> runCatching { TargetCalculator.compute(i) }.getOrNull() },
                    weeksToGoal = weeks,
                    goalDate = weeks?.let { w -> today().plusWeeks(w.toLong()) },
                )
            }
        }

        private fun input(s: SetupUiState): TargetInput? {
            val year = s.birthYear.toIntOrNull()
            val height = s.heightCm.toKg()
            val weight = s.weightKg.toKg()
            if (year == null || height == null || weight == null) return null
            return TargetInput(
                sex = s.sex,
                age = TargetCalculator.ageFrom(year, today().year),
                heightCm = height,
                weightKg = weight,
                activity = s.activity,
                goalWeightKg = s.goalWeightKg.toKg() ?: weight,
                paceKgPerWeek = s.paceKgPerWeek,
                manualTargetKcal = if (s.manualTargetOn) s.manualTarget.toIntOrNull() else null,
                calorieFloorKcal = s.floorKcal ?: defaultFloor(s.sex, weight, height, year),
            )
        }

        /** 010 FR-L20 (A-7): a new profile's floor — max(1,200, BMR) rounded to 50. */
        private fun defaultFloor(sex: Sex, weight: Double, height: Double, birthYear: Int): Int {
            val age = TargetCalculator.ageFrom(birthYear, today().year)
            return SafeTarget.defaultFloor(Bmr.mifflinStJeor(sex, weight, height, age))
        }

        private fun validateProfile(s: SetupUiState): Map<String, FieldError> = buildMap {
            val year = today().year.toDouble()
            check(BIRTH_YEAR, s.birthYear.toIntOrNull()?.toDouble(), (year - MAX_AGE)..(year - MIN_AGE))
            check(HEIGHT, s.heightCm.toKg(), MIN_HEIGHT..MAX_HEIGHT)
            check(WEIGHT, s.weightKg.toKg(), TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG)
        }

        private fun MutableMap<String, FieldError>.check(
            key: String,
            value: Double?,
            range: ClosedFloatingPointRange<Double>,
        ) {
            when {
                value == null -> put(key, FieldError.REQUIRED)
                value !in range -> put(key, FieldError.OUT_OF_RANGE)
            }
        }

        private fun finish(language: Language) = viewModelScope.launch {
            val s = _state.value
            val goal = s.goalWeightKg.toKg()
            val errs = finishErrors(s, goal)
            val height = s.heightCm.toKg()
            val weight = s.weightKg.toKg()
            val complete = goal != null && height != null && weight != null
            if (errs.isNotEmpty() || !complete) {
                _state.update { it.copy(errors = errs) }
                return@launch
            }
            // 010 FR-L21 (K-8): a goal under BMI 18.5 asks once more (never silent, never blocked).
            if (app.kalil.core.target.GoalCheck.lowGoal(goal, height) && !s.lowGoalConfirmed) {
                _state.update { it.copy(errors = emptyMap(), lowGoalAsk = true) }
                return@launch
            }
            _state.update { it.copy(saving = true) }
            val now = clock.nowMillis()
            val existing = profiles.get()
            db.withTransaction {
                val at = stamps.stampAll(listOfNotNull(existing?.updatedAt))
                profiles.save(
                    existing?.copy(
                        updatedAt = at,
                        sex = s.sex,
                        birthYear = s.birthYear.toInt(),
                        heightCm = height,
                        activityLevel = s.activity,
                        goalWeightKg = goal,
                        paceKgPerWeek = s.paceKgPerWeek,
                        manualTargetKcal = if (s.manualTargetOn) s.manualTarget.toIntOrNull() else null,
                        calorieFloorKcal = s.floorKcal ?: existing.calorieFloorKcal, // A-8
                    ) ?: ProfileEntity(
                        createdAt = now,
                        updatedAt = at,
                        sex = s.sex,
                        birthYear = s.birthYear.toInt(),
                        heightCm = height,
                        activityLevel = s.activity,
                        goalWeightKg = goal,
                        paceKgPerWeek = s.paceKgPerWeek,
                        manualTargetKcal = if (s.manualTargetOn) s.manualTarget.toIntOrNull() else null,
                        proteinTargetG = TargetCalculator.defaultProteinG(goal),
                        language = language,
                        calorieFloorKcal = s.floorKcal ?: defaultFloor(s.sex, weight, height, s.birthYear.toInt()),
                    ),
                )
                if (!editing || weight != loadedWeight) weights.logToday(weight)
                seedMealWindows(now, at)
            }
            // SM-F-01: not "done" yet — that is written only when he leaves the last onboarding step.
            _state.update { it.copy(saving = false) }
            _done.send(Unit)
        }

        private fun finishErrors(s: SetupUiState, goal: Double?): Map<String, FieldError> = buildMap {
            check(GOAL, goal, TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG)
            // F01 B2: a weight-loss goal must be below today's weight.
            val current = s.weightKg.toKg()
            if (goal != null && current != null && goal >= current) put(GOAL, FieldError.GOAL_NOT_BELOW)
            if (s.manualTargetOn) check(MANUAL, s.manualTarget.toIntOrNull()?.toDouble(), MIN_MANUAL..MAX_MANUAL)
        }

        private suspend fun seedMealWindows(now: Long, at: Long) {
            if (db.mealWindowDao().all().isNotEmpty()) return
            db.mealWindowDao().upsertAll(
                DefaultSchedule.mealWindows.map {
                    MealWindowEntity(DayClock.newId(), now, at, null, it.slot.name, it.slot, it.startMin, it.endMin)
                },
            )
        }

        private fun today(): LocalDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone()).toLocalDate()

        companion object {
            const val BIRTH_YEAR = "birthYear"
            const val HEIGHT = "height"
            const val WEIGHT = "weight"
            const val GOAL = "goal"
            const val MANUAL = "manual"
            private const val DRAFT = "setup_draft"
            private val draftJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            const val MIN_AGE = 16
            const val MAX_AGE = 100
            const val MIN_HEIGHT = 120.0
            const val MAX_HEIGHT = 230.0
            const val MIN_MANUAL = 1000.0
            const val MAX_MANUAL = 5000.0
            private const val YEAR_DIGITS = 4
            private const val KCAL_DIGITS = 4
            private const val DECIMAL_CHARS = 6

            fun String.toKg(): Double? = replace(',', '.').toDoubleOrNull()

            private fun Double.fmtKg(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

            private fun String.decimal(): String = filter { it.isDigit() || it == '.' || it == ',' }.take(DECIMAL_CHARS)

            private fun String.digitsOnly(max: Int): String = filter(Char::isDigit).take(max)
        }
    }
