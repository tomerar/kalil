package app.kalil.habits

import app.kalil.core.habits.FastControls
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.habits.FastingStateMachine
import app.kalil.core.habits.FloorSafety
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.CheckInReason
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.CheckInEntity
import app.kalil.data.entity.FastLogEntity
import app.kalil.data.entity.FastingConfigEntity
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.DayClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Organized eating (US4): meal windows, off-schedule check-ins, fasting plan and fast log. */
@Suppress("TooManyFunctions") // one home for meal windows, check-ins, the fasting plan and its log
@Singleton
class HabitsRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) {
        fun observeWindows(): Flow<List<MealWindowEntity>> = db.mealWindowDao().observeAll()

        suspend fun saveWindow(window: MealWindowEntity) = db.mealWindowDao().upsert(
            window.copy(updatedAt = clock.nowMillis()),
        )

        /** An off-schedule entry without a check-in yet → ask once (FR-030, skippable). */
        suspend fun needsCheckIn(entryId: String): Boolean {
            val entry = db.foodEntryDao().get(entryId) ?: return false
            return entry.deletedAt == null && entry.offSchedule && db.checkInDao().all().none { it.entryId == entryId }
        }

        suspend fun checkIn(entryId: String, reason: CheckInReason) {
            val s = clock.stamp()
            db.checkInDao().upsert(
                CheckInEntity(DayClock.newId(), s.epochMillis, s.epochMillis, null, s.epochMillis, reason, entryId),
            )
        }

        fun observePlan(): Flow<FastingPlan> = db.fastingConfigDao().observe().map { it.toPlan() }

        suspend fun plan(): FastingPlan = db.fastingConfigDao().all().firstOrNull { it.deletedAt == null }.toPlan()

        suspend fun savePlan(plan: FastingPlan, preset: String? = null) {
            val now = clock.nowMillis()
            val existing = db.fastingConfigDao().all().firstOrNull()
            db.fastingConfigDao().upsert(
                (existing ?: FastingConfigEntity(createdAt = now, updatedAt = now)).copy(
                    updatedAt = now,
                    deletedAt = null,
                    mode = plan.mode,
                    cutoffMin = plan.cutoffMin,
                    windowStartMin = plan.windowStartMin,
                    windowEndMin = plan.windowEndMin,
                    preset = preset,
                ),
            )
        }

        /**
         * "Break the fast now?" is asked only when logging now is inside the fast — and never when
         * the day would stay under the calorie floor (FR-035: the fast lifts for today instead).
         */
        suspend fun shouldAskToBreakFast(eatenKcal: Int, floorKcal: Int): Boolean {
            val plan = plan()
            val minute = minuteNow()
            val state = currentState()
            if (state !is FastState.Fasting && state !is FastState.KitchenClosed) return false
            return !FloorSafety.liftToday(eatenKcal, floorKcal, FloorSafety.eatingTimeOver(plan, minute))
        }

        /** The owner chose to eat inside the fast: recorded neutrally as broken early (US4 #6). */
        suspend fun breakFastNow() = breakFastAt(db, clock.nowMillis())

        /** The fast as he lives it: the plan plus "Start fast" / "End fast" from Today (003 T319, U-D-18). */
        suspend fun currentState(): FastState {
            val now = clock.nowMillis()
            return FastControls.state(plan(), minuteNow(), manualFrom(db.fastLogDao().all(), now))
        }

        /**
         * "Start fast" on Today inside the eating window: tonight's fast starts now and ends when the window
         * opens as usual. Intermittent plans only; never a second fast.
         */
        suspend fun startFastNow(): Boolean {
            val plan = plan()
            val minute = minuteNow()
            // The card offers Start whenever it shows eating — also after a fast ended early (review M2).
            if (plan.mode != FastingMode.INTERMITTENT || currentState() !is FastState.Eating) {
                return false
            }
            if (activeFast() != null) return false
            val now = clock.nowMillis()
            db.fastLogDao().upsert(
                FastLogEntity(
                    DayClock.newId(),
                    now,
                    now,
                    null,
                    now,
                    now + FastControls.minutesUntilOpen(plan, minute) * MINUTE,
                    null,
                    FastStatus.ACTIVE,
                ),
            )
            return true
        }

        /**
         * Keeps the fast log in step with the plan (app start, fasting alarms): a fast starts when the
         * eating window closes and completes when it opens again.
         */
        suspend fun syncFastLog() {
            val plan = plan()
            val now = clock.stamp()
            val minute = LogicalDay.minuteOfDay(now.epochMillis, now.tzOffsetMin)
            val found = activeFast()
            val state = FastingStateMachine.state(plan, minute)
            val active = found?.takeUnless { state is FastState.Fasting && closeIfStale(it, state, now.epochMillis) }
            when (state) {
                is FastState.Fasting -> {
                    val start = now.epochMillis - state.fastedMin * MINUTE
                    // One fast per night: a fast already broken (or logged) for this start isn't recreated (review H1).
                    // …nor when tonight is already covered by a fast he started early (review H1: End fast must stick).
                    val known = db.fastLogDao().all().any {
                        it.deletedAt == null &&
                            (
                                kotlin.math.abs(it.startAt - start) < SAME_START ||
                                    it.startAt <= start &&
                                    it.plannedEndAt > start
                            )
                    }
                    if (active == null && !known) {
                        val planned = (FastingStateMachine.plannedFast(plan).plannedHours * MINUTES_PER_HOUR).toLong()
                        db.fastLogDao().upsert(
                            FastLogEntity(
                                DayClock.newId(),
                                now.epochMillis,
                                now.epochMillis,
                                null,
                                start,
                                start + planned * MINUTE,
                                null,
                                FastStatus.ACTIVE,
                            ),
                        )
                    }
                }
                // A fast he started early today (inside the window) keeps running until tomorrow's opening.
                is FastState.Eating -> if (active != null &&
                    !startedInsideWindow(active, plan, now.epochMillis, minute)
                ) {
                    closeAtOpening(active, plan, now.epochMillis, minute)
                }
                else -> if (active != null && plan.mode != FastingMode.INTERMITTENT) {
                    // The plan was turned off or changed to a cut-off: an unfinished fast is just removed (review M4).
                    db.fastLogDao().upsert(active.copy(deletedAt = now.epochMillis, updatedAt = now.epochMillis))
                }
            }
        }

        /**
         * A fast left "active" from an earlier night (the app didn't run when the window opened) is closed as it
         * ended then — so tonight's fast can start (review HIGH 1). True when it was closed.
         */
        private suspend fun closeIfStale(found: FastLogEntity, state: FastState.Fasting, now: Long): Boolean {
            if (found.plannedEndAt > now - state.fastedMin * MINUTE) return false
            val ate = firstFoodBetween(found.startAt, found.plannedEndAt)
            db.fastLogDao().upsert(
                found.copy(
                    actualEndAt = ate ?: found.plannedEndAt,
                    status = if (ate == null) FastStatus.COMPLETED else FastStatus.BROKEN_EARLY,
                    updatedAt = now,
                ),
            )
            return true
        }

        /**
         * The fast ended when the eating window opened (not when the app noticed). Food logged inside it — from any
         * screen, widget or tile — means it was broken then (review H4, M5).
         */
        private suspend fun closeAtOpening(active: FastLogEntity, plan: FastingPlan, nowMillis: Long, minute: Int) {
            val sinceOpen = Math.floorMod(minute - (plan.windowStartMin ?: minute), MINUTES_PER_DAY)
            val end = nowMillis - sinceOpen * MINUTE
            val ate = firstFoodBetween(active.startAt, end)
            db.fastLogDao().upsert(
                active.copy(
                    actualEndAt = ate ?: end,
                    status = if (ate == null) FastStatus.COMPLETED else FastStatus.BROKEN_EARLY,
                    updatedAt = nowMillis,
                ),
            )
        }

        private fun startedInsideWindow(active: FastLogEntity, plan: FastingPlan, now: Long, minute: Int): Boolean {
            val sinceOpen = Math.floorMod(minute - (plan.windowStartMin ?: minute), MINUTES_PER_DAY)
            return active.startAt >= now - sinceOpen * MINUTE && active.plannedEndAt > now
        }

        private suspend fun firstFoodBetween(from: Long, to: Long): Long? =
            db.foodEntryDao().all().filter {
                it.deletedAt == null && it.loggedAt in from until to
            }.minOfOrNull { it.loggedAt }

        /** Life modes (002 FR-D09). */
        val lifeModes by lazy { app.kalil.lifemode.LifeModeRepository(db, clock) }

        /** Sick and Break pause fasting reminders and the ongoing fast notification. */
        suspend fun fastingPaused(): Boolean = lifeModes.effects().fastingWorkoutsPaused

        /**
         * Today's life mode and whether NextActionCard should offer one (2 quiet days), recomputed when food or
         * modes change and when [days] (the logical day) rolls over.
         */
        fun observeLife(days: kotlinx.coroutines.flow.Flow<String>): kotlinx.coroutines.flow.Flow<LifeToday> =
            kotlinx.coroutines.flow.combine(
                days,
                db.invalidationTracker.createFlow("food_entry", "water_entry", "weight_entry", "life_mode"),
            ) { day, _ -> day }.map { day ->
                val today = java.time.LocalDate.parse(day)
                val mode = lifeModes.current()
                // Any logging counts as "not quiet": food, water or a weigh-in (review L13).
                val logged = (
                    db.foodEntryDao().all().filter { it.deletedAt == null }.map { it.logicalDay } +
                        db.waterEntryDao().all().filter { it.deletedAt == null }.map { it.logicalDay } +
                        db.weightEntryDao().all().filter { it.deletedAt == null }.map { it.logicalDay }
                ).map { java.time.LocalDate.parse(it) }.toSet()
                LifeToday(mode, app.kalil.core.lifemode.LifeModeRules.suggestAfterQuietDays(logged, today, mode))
            }

        /** Every change to the fast log (End fast in Today, a meal breaking the fast, a restore). */
        fun observeFastLog() = db.fastLogDao().observeAll()

        /** A fast is running right now (not ended early with "End fast" or a meal). */
        suspend fun hasActiveFast(): Boolean = activeFast() != null

        private suspend fun activeFast() = db.fastLogDao().all().firstOrNull {
            it.deletedAt == null &&
                it.status == FastStatus.ACTIVE
        }

        private suspend fun minuteNow() = clock.stamp().let { LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin) }

        private fun FastingConfigEntity?.toPlan(): FastingPlan = if (this == null || deletedAt != null) {
            FastingPlan(FastingMode.OFF)
        } else {
            FastingPlan(mode, windowStartMin, windowEndMin, cutoffMin)
        }

        companion object {
            /**
             * Food logged at [at] inside the active fast ends it there as broken early (called when an
             * entry is saved, whatever screen it came from — review H4).
             */
            suspend fun breakFastAt(db: KalilDatabase, at: Long) {
                val active =
                    db.fastLogDao().all().firstOrNull { it.deletedAt == null && it.status == FastStatus.ACTIVE }
                        ?: return
                if (at < active.startAt || at >= active.plannedEndAt) return
                db.fastLogDao().upsert(active.copy(actualEndAt = at, status = FastStatus.BROKEN_EARLY, updatedAt = at))
            }

            /** What the owner did to the current fast, from the fast log (pure; tested). */
            fun manualFrom(logs: List<FastLogEntity>, now: Long): FastControls.Manual? {
                val live = logs.filter { it.deletedAt == null && it.startAt <= now && now < it.plannedEndAt }
                live.firstOrNull { it.status == FastStatus.ACTIVE }?.let {
                    return FastControls.Manual.StartedEarly(((now - it.startAt) / MINUTE).toInt())
                }
                return if (live.any { it.status == FastStatus.BROKEN_EARLY && (it.actualEndAt ?: now) <= now }) {
                    FastControls.Manual.EndedEarly
                } else {
                    null
                }
            }

            private const val MINUTE = 60_000L
            private const val SAME_START = 2 * MINUTE
            private const val MINUTES_PER_HOUR = 60
            private const val MINUTES_PER_DAY = 24 * 60
        }
    }

/** Today's life mode (+ the 2-quiet-days suggestion). */
data class LifeToday(
    val mode: app.kalil.core.layout.LifeMode = app.kalil.core.layout.LifeMode.NORMAL,
    val suggest: Boolean = false,
)
