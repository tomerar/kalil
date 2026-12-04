package app.kalil.habits

import androidx.room.withTransaction
import app.kalil.core.habits.FastControls
import app.kalil.core.habits.FastLog
import app.kalil.core.habits.FastRow
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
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
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.record
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FastAction
import app.kalil.data.repo.FastBreakThreshold
import app.kalil.data.repo.FoodFastStep
import app.kalil.data.repo.WriteClock
import app.kalil.data.settings.SettingsStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Organized eating (US4): meal windows, off-schedule check-ins, fasting plan and fast log. Every fast-log write — the
 * plan's sync, Start fast, End fast, a plan change, an edited time — goes through `:core` [FastLog] inside one Room
 * transaction (T445; B5: no Mutex inside it), stamped by the [WriteClock] (B1).
 */
@Suppress("TooManyFunctions") // one home for meal windows, check-ins, the fasting plan and its log
@Singleton
class HabitsRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        private val writeClock: WriteClock = WriteClock(clock, WriteClock.databaseHighWater(db)),
        private val fastBreak: FastBreakThreshold = FastBreakThreshold(),
        /** 011 T603: a check-in (and the meal-move answer, A-24) is one journaled change. */
        private val changes: ChangeWriter = ChangeWriter(db, clock, writeClock),
    ) {
        private val fastStep = FoodFastStep(db, clock, writeClock)

        /** For collaborators built by hand around this repository (a local AlarmCoordinator in tests). */
        val database: KalilDatabase get() = db

        fun observeWindows(): Flow<List<MealWindowEntity>> = db.mealWindowDao().observeAll()

        /** 011 A-24: the meal-move answer is a journaled change (DAY, an edit); other window edits are settings. */
        suspend fun moveWindow(window: MealWindowEntity) = changes.change { saveWindow(window) }

        suspend fun saveWindow(window: MealWindowEntity) = db.mealWindowDao().upsert(
            window.copy(updatedAt = writeClock.stamp(window.updatedAt)),
        )

        /** An off-schedule entry without a check-in yet → ask once (FR-030, skippable). */
        suspend fun needsCheckIn(entryId: String): Boolean {
            val entry = db.foodEntryDao().get(entryId) ?: return false
            return entry.deletedAt == null && entry.offSchedule && db.checkInDao().all().none { it.entryId == entryId }
        }

        suspend fun checkIn(entryId: String, reason: CheckInReason) =
            changes.record { checkInNow(entryId, reason) }

        private suspend fun checkInNow(entryId: String, reason: CheckInReason) {
            val s = clock.stamp()
            val at = writeClock.stamp()
            db.checkInDao().upsert(
                CheckInEntity(DayClock.newId(), s.epochMillis, at, null, s.epochMillis, reason, entryId),
            )
        }

        fun observePlan(): Flow<FastingPlan> = db.fastingConfigDao().observe().map { it.toPlan() }

        suspend fun plan(): FastingPlan = db.fastingConfigDao().all().firstOrNull { it.deletedAt == null }.toPlan()

        /** A plan change and the fast log that follows it, in one transaction (T445: the plan-change path). */
        suspend fun savePlan(plan: FastingPlan, preset: String? = null) {
            val threshold = fastBreak.kcal()
            val legacyBefore = fastBreak.legacyBefore()
            inTransaction {
                val existing = db.fastingConfigDao().all().firstOrNull()
                val at = writeClock.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
                db.fastingConfigDao().upsert(
                    (existing ?: FastingConfigEntity(createdAt = clock.nowMillis(), updatedAt = at)).copy(
                        updatedAt = at,
                        deletedAt = null,
                        mode = plan.mode,
                        cutoffMin = plan.cutoffMin,
                        windowStartMin = plan.windowStartMin,
                        windowEndMin = plan.windowEndMin,
                        preset = preset,
                    ),
                )
                fastStep.run(threshold, legacyBefore = legacyBefore)
            }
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

        /** "End fast" (Today, the notification): the running fast ends by hand now; food never reopens it. */
        suspend fun endFastNow(): Boolean =
            fastWrite { rows, _, now -> FastLog.endNow(rows, now.toInstant().toEpochMilli()) }

        /** The fast as he lives it: the plan plus "Start fast" / "End fast" from Today (003 T319, U-D-18). */
        suspend fun currentState(): FastState {
            val plan = plan()
            val manual = manualOf(db.fastLogDao().all(), plan, clock.nowMillis(), clock.zone())
            return FastControls.state(plan, minuteNow(), manual)
        }

        /**
         * "Start fast" on Today (D-55): an EARLY fast from now to the next eating-window opening. Intermittent plans
         * only; never a second running fast (SM-T-01); also after a broken planned fast (G15).
         */
        suspend fun startFastNow(): Boolean = fastWrite { rows, plan, now -> FastLog.startEarly(rows, plan, now) }

        /**
         * Keeps the fast log in step with the plan and the food (app start, alarms, the ongoing notification):
         * `:core` [FastLog.recompute] from saved state, idempotent (SM-T-01; SM-T-08: zoned instants, never
         * "now − minutes"; SM-T-09: the planned fast still starts after a broken early one).
         */
        suspend fun syncFastLog() {
            fastWrite(null)
        }

        /**
         * DR-33: the owner corrects the start or the end of fast [id] (an end is a hand end there). False when the
         * edit is impossible (in the future, end before start) — then nothing is written.
         */
        suspend fun editFastTimes(id: String, startAt: Long?, endAt: Long?): Boolean =
            fastWrite { rows, _, now -> FastLog.editTimes(rows, id, startAt, endAt, now.toInstant().toEpochMilli()) }

        /**
         * T445: once after the upgrade from 1.3, hand-ended fasts (stored like a meal) are re-encoded so a food write
         * never reopens them ([FastLog.markLegacyHandEnds]). Guarded by a DataStore flag.
         */
        suspend fun markLegacyFastsOnce(settings: SettingsStore): Int {
            if (settings.legacyFastsMarked()) {
                // NEW-04: a flag from before the cut-off was recorded gets one now (rows up to here count as 1.3).
                if (settings.legacyFastsMarkedAt() == null) settings.setLegacyFastsMarked(writeClock.stamp())
                return 0
            }
            // NEW-04: every row stamped after this cut-off was written by 1.4 and says what it is.
            val cutoff = writeClock.stamp()
            val marked = inTransaction { fastStep.markLegacyHandEnds() }
            settings.setLegacyFastsMarked(cutoff)
            return marked
        }

        /** SM-T-13: an EARLY fast is running → "window closes soon" has nothing to say. */
        suspend fun earlyFastRunning(): Boolean = FastControls.earlyFastRunning(rows(db.fastLogDao().all()))

        private suspend fun fastWrite(action: FastAction?): Boolean {
            val threshold = fastBreak.kcal() // read before the transaction (B5)
            val legacyBefore = fastBreak.legacyBefore()
            return inTransaction { fastStep.run(threshold, action, legacyBefore) }
        }

        private suspend fun <R> inTransaction(block: suspend () -> R): R =
            withContext(NonCancellable) { db.withTransaction { block() } }

        /** Life modes (002 FR-D09). */
        val lifeModes by lazy { app.kalil.lifemode.LifeModeRepository(db, clock, writeClock) }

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
        suspend fun hasActiveFast(): Boolean = db.fastLogDao().all().any {
            it.deletedAt == null && it.status == FastStatus.ACTIVE
        }

        private suspend fun minuteNow() = clock.stamp().let { LogicalDay.minuteOfDay(it.epochMillis, it.tzOffsetMin) }

        private fun FastingConfigEntity?.toPlan(): FastingPlan = if (this == null || deletedAt != null) {
            FastingPlan(FastingMode.OFF)
        } else {
            FastingPlan(mode, windowStartMin, windowEndMin, cutoffMin)
        }

        companion object {
            /** What the owner did to the current fast, from the fast log (T445: `:core` [FastControls.manualOf]). */
            fun manualOf(logs: List<FastLogEntity>, plan: FastingPlan, now: Long, zone: ZoneId): FastControls.Manual? =
                FastControls.manualOf(rows(logs), plan, ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone))

            /** The live rows as `:core` sees them. */
            fun rows(logs: List<FastLogEntity>): List<FastRow> = logs.filter { it.deletedAt == null }.map {
                FastRow(it.id, it.kind, it.startAt, it.plannedEndAt, it.actualEndAt, it.status)
            }
        }
    }

/** Today's life mode (+ the 2-quiet-days suggestion). */
data class LifeToday(
    val mode: app.kalil.core.layout.LifeMode = app.kalil.core.layout.LifeMode.NORMAL,
    val suggest: Boolean = false,
)
