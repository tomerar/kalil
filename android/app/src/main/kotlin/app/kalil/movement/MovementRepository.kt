package app.kalil.movement

import app.kalil.core.habits.Adherence
import app.kalil.core.habits.WorkoutStats
import app.kalil.core.model.ExerciseUnit
import app.kalil.core.model.MeasureSource
import app.kalil.core.model.MicroStatus
import app.kalil.core.model.ReminderType
import app.kalil.core.model.WorkoutType
import app.kalil.core.reminders.QuietHours
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.MicroExerciseEntity
import app.kalil.data.entity.MicroWorkoutLogEntity
import app.kalil.data.entity.ReminderConfigEntity
import app.kalil.data.entity.StepDayEntity
import app.kalil.data.entity.WorkoutLogEntity
import app.kalil.data.entity.WorkoutPlanEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.WriteClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Workout reminders, the evening nudge, micro-workout prompts and the walk reminder (FR-054, US6 #1, #3, #6). */
data class MovementSettings(
    val workoutReminders: Boolean = true,
    val eveningNudge: Boolean = true,
    val microEnabled: Boolean = true,
    val microPerDay: Int = DEFAULT_MICRO,
    val microStartMin: Int = MICRO_FROM,
    val microEndMin: Int = MICRO_UNTIL,
    val walkReminder: Boolean = false,
    val walkAtMin: Int = WALK_AT,
) {
    companion object {
        const val MAX_MICRO = 8
        private const val DEFAULT_MICRO = 3
        private const val MICRO_FROM = 10 * 60
        private const val MICRO_UNTIL = 19 * 60
        private const val WALK_AT = 17 * 60
    }
}

/** What Today shows for movement (FR-051, FR-055). */
data class MovementSummary(
    val week: Adherence,
    val streakWeeks: Int,
    val plannedToday: WorkoutPlanEntity?,
    val doneToday: Boolean,
    val microDone: Int,
    val steps: Int?,
)

/**
 * Workouts, micro-workouts and steps (US6). Defaults (3 workouts a week: Run Sun, Gym Tue, Home Thu;
 * five micro-exercises) are written the first time they are needed, so the owner can edit them and
 * they travel with backups.
 */
@Singleton
@Suppress("TooManyFunctions") // one place for every movement table: plan, log, exercises, settings, steps
class MovementRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        /** B1 (BUG-023): every write is stamped by the one WriteClock, so a clock set back can't hide it from push. */
        private val stamps: WriteClock = WriteClock.forDatabase(clock, db),
    ) {
        fun observeSummary(): Flow<MovementSummary> =
            db.invalidationTracker.createFlow("workout_plan", "workout_log", "micro_workout_log", "step_day").map {
                summary()
            }

        /** For collaborators built by hand around this repository (a local AlarmCoordinator in tests). */
        val database: KalilDatabase get() = db

        suspend fun summary(): MovementSummary {
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val plans = plans()
            val logs = db.workoutLogDao().all().filter { it.deletedAt == null }
            val weekStart = WorkoutStats.weekStart(today)

            fun doneDays(from: LocalDate, to: LocalDate) =
                logs.filter { LocalDate.parse(it.logicalDay) in from..to }.map { it.logicalDay }.toSet().size
            val planned = WorkoutStats.plannedDays(plans.map { it.daysMask })
            val current = WorkoutStats.adherence(planned, doneDays(weekStart, today))
            val pastWeeks = (WEEKS_BACK downTo 1).map { n ->
                val start = weekStart.minusWeeks(n.toLong())
                WorkoutStats.adherence(planned, doneDays(start, start.plusDays(DAYS_IN_WEEK - 1)))
            }
            // A week with a Sick/Travel/Break day neither breaks nor adds to the streak (FR-D09).
            val periods = app.kalil.lifemode.LifeModeRepository(db, clock).periods()
            val paused = (WEEKS_BACK downTo 1).withIndex().filter { (_, n) ->
                val start = weekStart.minusWeeks(n.toLong())
                app.kalil.core.lifemode.LifeModeRules.pausesStreak(
                    (0L until DAYS_IN_WEEK).map {
                        start.plusDays(it)
                    },
                    periods,
                )
            }.map { it.index }.toSet()
            return MovementSummary(
                week = current,
                streakWeeks = app.kalil.core.lifemode.LifeModeRules.weekStreak(pastWeeks, paused, current),
                plannedToday = plannedToday(plans, today),
                doneToday = logs.any { it.logicalDay == today.toString() },
                microDone = db.microWorkoutLogDao().all().count {
                    it.deletedAt == null && it.logicalDay == today.toString() && it.status == MicroStatus.DONE
                },
                steps = db.stepDayDao().all().firstOrNull {
                    it.deletedAt == null && it.logicalDay == today.toString()
                }?.steps,
            )
        }

        /** Today's plan: the latest one whose time has come, else the first of the day (review M2). */
        private suspend fun plannedToday(plans: List<WorkoutPlanEntity>, today: LocalDate): WorkoutPlanEntity? {
            val minute = clock.stamp().let {
                app.kalil.core.logicalday.LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin)
            }
            val todays = plans.filter { it.daysMask and maskOf(today.dayOfWeek) != 0 }.sortedBy { it.timeMin }
            return todays.lastOrNull { it.timeMin <= minute } ?: todays.firstOrNull()
        }

        /** Seeding runs once, even when the app start and a screen ask at the same time (review H2). */
        private val seedLock = kotlinx.coroutines.sync.Mutex()

        suspend fun plans(): List<WorkoutPlanEntity> = seedLock.withLock {
            val rows = db.workoutPlanDao().all().filter { it.deletedAt == null }
            if (rows.isNotEmpty() || db.workoutPlanDao().all().isNotEmpty()) return@withLock rows
            // Fixed ids + timestamp 0: a merged backup row (edit or deletion) always wins over a seed (review H2).
            val now = SEED_TIME
            val defaults = listOf(
                WorkoutPlanEntity(
                    "seed-plan-run",
                    now,
                    now,
                    null,
                    maskOf(DayOfWeek.SUNDAY),
                    MORNING,
                    WorkoutType.RUN,
                    RUN_MIN,
                ),
                WorkoutPlanEntity(
                    "seed-plan-gym",
                    now,
                    now,
                    null,
                    maskOf(DayOfWeek.TUESDAY),
                    EVENING,
                    WorkoutType.GYM,
                    GYM_MIN,
                ),
                WorkoutPlanEntity(
                    "seed-plan-home",
                    now,
                    now,
                    null,
                    maskOf(DayOfWeek.THURSDAY),
                    EVENING,
                    WorkoutType.HOME,
                    HOME_MIN,
                ),
            )
            db.workoutPlanDao().upsertAll(defaults)
            defaults
        }

        suspend fun savePlan(plan: WorkoutPlanEntity) = db.workoutPlanDao().upsert(
            plan.copy(updatedAt = stamps.stamp(plan.updatedAt)),
        )

        suspend fun deletePlan(plan: WorkoutPlanEntity) {
            val at = stamps.stamp(plan.updatedAt)
            db.workoutPlanDao().upsert(plan.copy(deletedAt = at, updatedAt = at))
        }

        /** FR-053: run = distance + duration (pace derived); others = type, duration, optional note. */
        suspend fun logWorkout(type: WorkoutType, durationMin: Int, distanceM: Int?, note: String?): String {
            require(durationMin in 1..MAX_DURATION_MIN) { "duration out of range" }
            val s = clock.stamp()
            val id = DayClock.newId()
            db.workoutLogDao().upsert(
                WorkoutLogEntity(
                    id,
                    s.epochMillis,
                    stamps.stamp(),
                    null,
                    s.logicalDay,
                    type,
                    durationMin,
                    distanceM?.takeIf {
                        type == WorkoutType.RUN || type == WorkoutType.WALK
                    },
                    note?.trim()?.ifBlank { null }?.take(MAX_NOTE),
                    MeasureSource.MANUAL,
                ),
            )
            return id
        }

        /** Every exercise (settings); the seed list is written the first time. */
        suspend fun allExercises(): List<MicroExerciseEntity> = seedLock.withLock {
            val rows = db.microExerciseDao().all()
            if (rows.isNotEmpty()) return@withLock rows.filter { it.deletedAt == null }
            val defaults = DEFAULT_EXERCISES.map { (name, amount, unit) ->
                // "@pushups" → "seed-ex-pushups"; timestamp 0 so a merged backup row wins (review H2).
                MicroExerciseEntity(
                    "seed-ex-" + name.removePrefix(SEED_PREFIX),
                    SEED_TIME,
                    SEED_TIME,
                    null,
                    name,
                    amount,
                    unit,
                )
            }
            db.microExerciseDao().upsertAll(defaults)
            defaults
        }

        /** Custom exercises are removed (soft delete); seeded ones can only be turned off. */
        suspend fun deleteExercise(e: MicroExerciseEntity) {
            if (e.name.startsWith(SEED_PREFIX)) return
            val at = stamps.stamp(e.updatedAt)
            db.microExerciseDao().upsert(e.copy(deletedAt = at, updatedAt = at))
        }

        /** Undo / correct a workout logged by mistake (review M4): soft delete, travels with backups. */
        suspend fun deleteWorkout(id: String) {
            val row = db.workoutLogDao().all().firstOrNull { it.id == id && it.deletedAt == null } ?: return
            val at = stamps.stamp(row.updatedAt)
            db.workoutLogDao().upsert(row.copy(deletedAt = at, updatedAt = at))
        }

        /** DR-04: workouts deleted since [since], newest first. */
        suspend fun deletedWorkoutsSince(since: Long): List<WorkoutLogEntity> = db.workoutLogDao().deletedSince(since)

        /** DR-04: brings a deleted workout back to its day; updatedAt is newer than the tombstone's (G20). */
        suspend fun restoreWorkout(id: String): Boolean {
            val row = db.workoutLogDao().get(id) ?: return false
            if (row.deletedAt == null) return true
            // Newer than the tombstone it replaces (G20) and than anything written before (B1).
            val at = stamps.stamp(row.updatedAt, row.deletedAt ?: Long.MIN_VALUE)
            db.workoutLogDao().upsert(row.copy(deletedAt = null, updatedAt = at))
            return true
        }

        suspend fun deleteMicro(id: String) {
            val row = db.microWorkoutLogDao().all().firstOrNull { it.id == id && it.deletedAt == null } ?: return
            val at = stamps.stamp(row.updatedAt)
            db.microWorkoutLogDao().upsert(row.copy(deletedAt = at, updatedAt = at))
        }

        /** DR-B03: the last [days] days of steps and micro-workouts done, oldest first (Progress › Workouts). */
        suspend fun history(days: Int): List<app.kalil.core.habits.DayMovement> {
            val today = LocalDate.parse(clock.stamp().logicalDay)
            val from = today.minusDays(days.toLong()).toString()
            val steps = db.stepDayDao().all().filter { it.deletedAt == null && it.logicalDay > from }
                .associate { LocalDate.parse(it.logicalDay) to it.steps }
            val micro = db.microWorkoutLogDao().all()
                .filter { it.deletedAt == null && it.status == MicroStatus.DONE && it.logicalDay > from }
                .map { LocalDate.parse(it.logicalDay) }
            return WorkoutStats.dailyMovement(today, days, steps, micro)
        }

        /** Today's steps only if read in the last hour — a background reminder never quotes old numbers (review M3). */
        suspend fun freshSteps(): Int? {
            val day = clock.stamp().logicalDay
            return db.stepDayDao().all().firstOrNull { it.deletedAt == null && it.logicalDay == day }
                ?.takeIf { clock.nowMillis() - it.updatedAt <= FRESH_MILLIS }?.steps
        }

        suspend fun exercises(): List<MicroExerciseEntity> = allExercises().filter { it.enabled }

        suspend fun saveExercise(e: MicroExerciseEntity) = db.microExerciseDao().upsert(
            e.copy(updatedAt = stamps.stamp(e.updatedAt)),
        )

        suspend fun addExercise(name: String, amount: Int, unit: ExerciseUnit) {
            val clean = name.trim().take(MAX_NAME)
            require(clean.isNotEmpty() && !clean.startsWith(SEED_PREFIX) && amount in 1..MAX_AMOUNT)
            val now = clock.nowMillis()
            db.microExerciseDao().upsert(
                MicroExerciseEntity(DayClock.newId(), now, stamps.stamp(), null, clean, amount, unit),
            )
        }

        fun observeSettings(): Flow<MovementSettings> =
            db.invalidationTracker.createFlow("reminder_config").map { settings() }

        /** Workout / micro-workout / walk settings live in the WORKOUT and WALK reminder rows (backed up). */
        suspend fun settings(): MovementSettings {
            val rows = db.reminderConfigDao().all().filter { it.deletedAt == null }
            val d = MovementSettings()
            val w = rows.firstOrNull { it.type == ReminderType.WORKOUT }
            val walk = rows.firstOrNull { it.type == ReminderType.WALK }
            val wj = w?.let { runCatching { json.parseToJsonElement(it.scheduleJson).jsonObject }.getOrNull() }
            val kj = walk?.let { runCatching { json.parseToJsonElement(it.scheduleJson).jsonObject }.getOrNull() }

            fun int(o: kotlinx.serialization.json.JsonObject?, k: String, def: Int) =
                o?.get(k)?.jsonPrimitive?.intOrNull ?: def

            fun bool(o: kotlinx.serialization.json.JsonObject?, k: String, def: Boolean) =
                o?.get(k)?.jsonPrimitive?.booleanOrNull ?: def
            return MovementSettings(
                workoutReminders = w?.enabled ?: d.workoutReminders,
                eveningNudge = bool(wj, "nudge", d.eveningNudge),
                microEnabled = bool(wj, "micro", d.microEnabled),
                microPerDay = int(wj, "microPerDay", d.microPerDay).coerceIn(1, MovementSettings.MAX_MICRO),
                microStartMin = int(wj, "microStartMin", d.microStartMin),
                microEndMin = int(wj, "microEndMin", d.microEndMin),
                walkReminder = walk?.enabled ?: d.walkReminder,
                walkAtMin = int(kj, "atMin", d.walkAtMin),
            )
        }

        private val settingsLock = kotlinx.coroutines.sync.Mutex()

        /** Read-modify-write under a lock, so two quick toggles never undo each other (review L3). */
        suspend fun updateSettings(quiet: QuietHours, change: (MovementSettings) -> MovementSettings) =
            settingsLock.withLock { saveSettings(change(settings()), quiet) }

        suspend fun saveSettings(s: MovementSettings, quiet: QuietHours) {
            val workout = buildJsonObject {
                put("nudge", s.eveningNudge)
                put("micro", s.microEnabled)
                put("microPerDay", s.microPerDay)
                put("microStartMin", s.microStartMin)
                put("microEndMin", s.microEndMin)
            }.toString()
            write(ReminderType.WORKOUT, s.workoutReminders, workout, quiet)
            write(ReminderType.WALK, s.walkReminder, buildJsonObject { put("atMin", s.walkAtMin) }.toString(), quiet)
        }

        private suspend fun write(type: ReminderType, enabled: Boolean, schedule: String, quiet: QuietHours) {
            val now = clock.nowMillis()
            val existing = db.reminderConfigDao().all().firstOrNull { it.type == type }
            val at = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
            db.reminderConfigDao().upsert(
                (
                    existing
                        ?: ReminderConfigEntity(
                            DayClock.newId(),
                            now,
                            now,
                            null,
                            type,
                            enabled,
                            schedule,
                            quiet.startMin,
                            quiet.endMin,
                        )
                )
                    .copy(
                        updatedAt = at,
                        deletedAt = null,
                        enabled = enabled,
                        scheduleJson = schedule,
                        quietStartMin = quiet.startMin,
                        quietEndMin = quiet.endMin,
                    ),
            )
        }

        /** Rotates through the list by day and prompt so the suggestions vary. */
        suspend fun suggestion(promptIndex: Int): MicroExerciseEntity? {
            val list = exercises()
            if (list.isEmpty()) return null
            val day = LocalDate.parse(clock.stamp().logicalDay).toEpochDay().toInt()
            return list[Math.floorMod(day * PROMPTS_PER_DAY_HINT + promptIndex, list.size)]
        }

        suspend fun logMicro(exerciseId: String, status: MicroStatus): String? {
            val s = clock.stamp()
            val ex = db.microExerciseDao().all().firstOrNull { it.id == exerciseId } ?: return null
            val id = DayClock.newId()
            db.microWorkoutLogDao().upsert(
                MicroWorkoutLogEntity(
                    id,
                    s.epochMillis,
                    stamps.stamp(),
                    null,
                    s.epochMillis,
                    s.logicalDay,
                    ex.id,
                    ex.amount,
                    status,
                ),
            )
            return id
        }

        suspend fun stepGoal(): Int = db.profileDao().get()?.stepGoal ?: DEFAULT_STEP_GOAL

        suspend fun saveStepGoal(goal: Int) {
            val p = db.profileDao().get() ?: return
            db.profileDao().upsert(
                p.copy(stepGoal = goal.coerceIn(MIN_STEP_GOAL, MAX_STEP_GOAL), updatedAt = stamps.stamp(p.updatedAt)),
            )
        }

        /** Steps cache from Health Connect: one row per logical day, updated in place. */
        suspend fun saveSteps(day: String, steps: Int) {
            val now = clock.nowMillis()
            val existing = db.stepDayDao().all().firstOrNull { it.logicalDay == day && it.deletedAt == null }
            if (existing?.steps == steps) return
            val at = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
            db.stepDayDao().upsert(
                existing?.copy(steps = steps, updatedAt = at)
                    ?: StepDayEntity(DayClock.newId(), now, at, null, day, steps),
            )
        }

        companion object {
            private const val WEEKS_BACK = 26
            private const val DAYS_IN_WEEK = 7L
            private const val MORNING = 7 * 60
            private const val EVENING = 18 * 60
            private const val RUN_MIN = 30
            private const val GYM_MIN = 45
            private const val HOME_MIN = 30
            private const val MAX_DURATION_MIN = 600
            private const val MAX_NOTE = 200
            private const val PROMPTS_PER_DAY_HINT = 3
            private const val MAX_NAME = 40
            private const val SEED_TIME = 0L
            private const val FRESH_MILLIS = 60 * 60_000L
            const val DEFAULT_STEP_GOAL = 8000
            const val MIN_STEP_GOAL = 1000
            const val MAX_STEP_GOAL = 40000
            private const val MAX_AMOUNT = 999
            private val json = Json { ignoreUnknownKeys = true }

            /** Seeded names are keys ("@pushups"), shown in the owner's language; custom names as typed. */
            const val SEED_PREFIX = "@"
            private val DEFAULT_EXERCISES = listOf(
                Triple("@pushups", 10, ExerciseUnit.REPS),
                Triple("@squats", 20, ExerciseUnit.REPS),
                Triple("@plank", 30, ExerciseUnit.SECONDS),
                Triple("@lunges", 10, ExerciseUnit.REPS),
                Triple("@stairs", 2, ExerciseUnit.REPS),
            )

            /** Bit 0 = Monday … bit 6 = Sunday (ISO order, as meal_window.daysMask). */
            fun maskOf(day: DayOfWeek) = 1 shl (day.value - 1)
        }
    }
