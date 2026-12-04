package app.kalil.data.repo

import app.kalil.core.day.DayStateKind
import app.kalil.core.day.SkippedSlots
import app.kalil.core.model.MealSlot
import app.kalil.core.model.MeasureSource
import app.kalil.core.target.TargetCalculator
import app.kalil.data.dao.DayStatusDao
import app.kalil.data.dao.WaterEntryDao
import app.kalil.data.dao.WeightEntryDao
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeightEntryEntity
import app.kalil.data.journal.ChangeWriter
import app.kalil.data.journal.record
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WaterRepository
    @Inject
    constructor(
        private val dao: WaterEntryDao,
        private val clock: DayClock,
        /** B1: the one stamper (Hilt injects the app's singleton; tests may leave the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
        /** 011 T603: every write is one journaled change (Hilt injects it; a DAO-only test may leave none). */
        private val changes: ChangeWriter? = null,
    ) {
        fun observeTotal(day: String): Flow<Int> = dao.observeTotal(day)

        fun observeDay(day: String): Flow<List<WaterEntryEntity>> = dao.observeDay(day)

        /** T414a/e: live drinks since [since] (+ last, the usual cups). */
        fun observeSince(since: Long): Flow<List<WaterEntryEntity>> = dao.observeLiveSince(since)

        /** T414e: the same, read once (notification, widget). */
        suspend fun since(since: Long): List<WaterEntryEntity> = dao.liveSince(since)

        /** DR-31: each day's total from [from] to [to] (yyyy-MM-dd), for the 7-day sparkline. */
        fun observeDayTotals(from: String, to: String): Flow<List<app.kalil.data.dao.DayMl>> =
            dao.observeDayTotals(from, to)

        /** Logs [ml] now; returns the new entry id (for undo). */
        suspend fun add(ml: Int): String = changes.record {
            val id = DayClock.newId()
            dao.upsert(newEntry(id, ml))
            id
        }

        /**
         * NEW-13: +250 / +500 from a reminder — once per firing. [actionId] travels in the notification's intent; the
         * row id is derived from it, so a double tap or a broadcast delivered again adds nothing (and an Undone one
         * never comes back). Returns the new id, or null when this firing's water was already saved.
         */
        suspend fun addOnce(actionId: String, ml: Int): String? {
            val id = java.util.UUID.nameUUIDFromBytes("water-action:$actionId".toByteArray()).toString()
            return changes.record { id.takeIf { dao.insertIfAbsent(newEntry(id, ml)) != -1L } }
        }

        private suspend fun newEntry(id: String, ml: Int): WaterEntryEntity {
            require(ml in 1..MAX_ML_PER_ENTRY) { "ml out of range: $ml" }
            val s = clock.stamp()
            return WaterEntryEntity(
                id,
                s.epochMillis,
                stamps.stamp(),
                null,
                s.epochMillis,
                s.tzOffsetMin,
                s.logicalDay,
                ml,
            )
        }

        suspend fun softDelete(id: String) = changes.record {
            val row = dao.get(id) ?: return@record
            if (row.deletedAt != null) return@record
            val at = stamps.stamp(row.updatedAt)
            dao.upsert(row.copy(deletedAt = at, updatedAt = at))
        }

        /** Undo of [softDelete] (snackbar, Recently deleted): updatedAt is newer than the tombstone's (G20). */
        suspend fun restore(id: String) = changes.record {
            val row = dao.get(id) ?: return@record
            if (row.deletedAt == null) return@record
            dao.upsert(row.copy(deletedAt = null, updatedAt = stamps.stamp(row.updatedAt)))
        }

        /** DR-04: water deleted since [since], newest first. */
        suspend fun deletedSince(since: Long): List<WaterEntryEntity> = dao.deletedSince(since)

        companion object {
            const val MAX_ML_PER_ENTRY = 5000
        }
    }

/** One live weight per logical day (P0-08): logging again the same day updates that row. */
@Singleton
class WeightRepository
    @Inject
    constructor(
        private val dao: WeightEntryDao,
        private val clock: DayClock,
        /** B1: the one stamper (Hilt injects the app's singleton; tests may leave the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
        /** 011 T603: every write is one journaled change (Hilt injects it; a DAO-only test may leave none). */
        private val changes: ChangeWriter? = null,
    ) {
        private val writeLock = Mutex()

        fun observeAll(): Flow<List<WeightEntryEntity>> = dao.observeAll()

        fun observeLatest(): Flow<WeightEntryEntity?> = dao.observeLatest()

        /** Serialized so concurrent writers (manual + Health Connect) never create two live rows. */
        suspend fun logForDay(
            day: String,
            kg: Double,
            source: MeasureSource = MeasureSource.MANUAL,
        ): WeightEntryEntity {
            require(kg in TargetCalculator.MIN_WEIGHT_KG..TargetCalculator.MAX_WEIGHT_KG) { "kg out of range: $kg" }
            return writeLock.withLock { changes.record { write(day, kg, source) } }
        }

        /**
         * 011 A-20: several days at once (a Health Connect sync) — one lock, one change group. Each kg is in range
         * (the caller checked).
         */
        suspend fun logDays(days: Map<String, Double>, source: MeasureSource) {
            if (days.isEmpty()) return
            writeLock.withLock { changes.record { days.forEach { (day, kg) -> write(day, kg, source) } } }
        }

        private suspend fun write(day: String, kg: Double, source: MeasureSource): WeightEntryEntity {
            val now = clock.nowMillis()
            val live = dao.forDay(day)
            val at = stamps.stamp(live?.updatedAt ?: Long.MIN_VALUE)
            val row = live?.copy(kg = kg, source = source, updatedAt = at)
                ?: WeightEntryEntity(DayClock.newId(), now, at, null, day, kg, source)
            dao.upsert(row)
            return row
        }

        suspend fun logToday(kg: Double): WeightEntryEntity = logForDay(clock.today(), kg)

        /** A-05: removes a past weigh-in (soft delete, recoverable; Undo = [restoreWeight]). */
        suspend fun deleteWeight(id: String) = writeLock.withLock {
            changes.record {
                val row = dao.get(id) ?: return@record
                if (row.deletedAt != null) return@record
                val at = stamps.stamp(row.updatedAt)
                dao.upsert(row.copy(deletedAt = at, updatedAt = at))
            }
        }

        /** Undo of [deleteWeight]; skipped if that day got a new live weigh-in meanwhile (one live row per day). */
        suspend fun restoreWeight(id: String) = writeLock.withLock {
            changes.record {
                val row = dao.get(id) ?: return@record
                if (row.deletedAt == null || dao.forDay(row.logicalDay) != null) return@record
                dao.upsert(row.copy(deletedAt = null, updatedAt = stamps.stamp(row.updatedAt)))
            }
        }

        /** DR-04: weights deleted since [since], newest first. */
        suspend fun deletedSince(since: Long): List<WeightEntryEntity> = dao.deletedSince(since)

        /**
         * DR-04: brings a deleted weight back to its day. One live weight per day (P0-08): a weight logged
         * there since is set aside as a tombstone — it shows in Recently deleted, so nothing is lost.
         */
        suspend fun restore(id: String): Boolean = writeLock.withLock {
            changes.record {
                val row = dao.get(id) ?: return@record false
                if (row.deletedAt == null) return@record true
                dao.forDay(row.logicalDay)?.let { live ->
                    val at = stamps.stamp(live.updatedAt)
                    dao.upsert(live.copy(deletedAt = at, updatedAt = at))
                }
                dao.upsert(row.copy(deletedAt = null, updatedAt = stamps.stamp(row.updatedAt)))
                true
            }
        }
    }

/**
 * 008 FR-E40 (D-72): the one writer of `day_status` rows, shared by [DayStatusRepository] and [FoodRepository] (the
 * skip/FASTED clear inside the food transaction, FR-E08, A-4). Every write keeps `markedComplete` in sync (true ⇔
 * state COMPLETE or FASTED) and is stamped by the [WriteClock]. A v3 row (`markedComplete`, no state) is read as
 * COMPLETE before it is changed. Each write returns the row as it was, for Undo ([restore]).
 */
class DayStatusWrites(private val dao: DayStatusDao, private val clock: DayClock, private val stamps: WriteClock) {
    suspend fun get(day: String): DayStatusEntity? = dao.byDay(day)?.takeIf { it.deletedAt == null }

    /** [change] applied to the day's row (created when missing); returns the row before (null = there was none). */
    suspend fun change(day: String, change: (DayStatusEntity) -> DayStatusEntity): DayStatusEntity? {
        val existing = dao.byDay(day)
        val before = existing?.takeIf { it.deletedAt == null }
        val now = clock.nowMillis()
        val base = (
            before ?: existing?.let { reset(it) }
                ?: DayStatusEntity(DayClock.newId(), now, now, null, day, false)
        )
            .let { it.copy(state = effective(it)) }
        val after = change(base).let { it.copy(markedComplete = it.state in COMPLETE_STATES) }
        dao.upsert(after.copy(updatedAt = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE), deletedAt = null))
        return before
    }

    suspend fun setState(day: String, state: DayStateKind?) = change(day) { it.copy(state = state) }

    suspend fun skip(day: String, slots: Set<MealSlot>) =
        change(day) { it.copy(skippedSlots = SkippedSlots.encode(SkippedSlots.decode(it.skippedSlots) + slots)) }

    suspend fun unskip(day: String, slots: Set<MealSlot>) =
        change(day) { it.copy(skippedSlots = SkippedSlots.encode(SkippedSlots.decode(it.skippedSlots) - slots)) }

    /** FR-E09 „פתח מחדש“: no state; the skipped slots stay. */
    suspend fun reopen(day: String) = setState(day, null)

    /** FR-E09, A-5 „לא אכלתי היום בכלל“: every window slot skipped and FASTED, one write. */
    suspend fun fasted(day: String, slots: Set<MealSlot>) = change(day) {
        it.copy(
            state = DayStateKind.FASTED,
            skippedSlots = SkippedSlots.encode(SkippedSlots.decode(it.skippedSlots) + slots),
        )
    }

    /**
     * FR-E08, A-4: an entry landed in [slot] on [day] — its skip goes, and a FASTED day has food now (no state).
     * Returns the row before, or null when nothing had to change.
     */
    suspend fun clearFor(day: String, slot: MealSlot): DayStatusEntity? {
        val row = get(day) ?: return null
        val skipped = SkippedSlots.decode(row.skippedSlots)
        if (slot !in skipped && effective(row) != DayStateKind.FASTED) return null
        return change(day) {
            it.copy(
                skippedSlots = SkippedSlots.encode(skipped - slot),
                state = it.state.takeUnless { s -> s == DayStateKind.FASTED },
            )
        }
    }

    /**
     * Undo: the day's state and skips as [before] had them; null = the day had no row — it is reset, not
     * tombstoned, so every later write and merge sees one live row (G8-29).
     */
    suspend fun restore(day: String, before: DayStatusEntity?) {
        change(day) {
            it.copy(
                state = before?.let(::effective),
                skippedSlots = before?.skippedSlots.orEmpty(),
            )
        }
    }

    private fun reset(row: DayStatusEntity) = row.copy(state = null, skippedSlots = "", markedComplete = false)

    companion object {
        private val COMPLETE_STATES = setOf(DayStateKind.COMPLETE, DayStateKind.FASTED)

        /** A v3 row marked complete with no state is COMPLETE (FR-E40). */
        fun effective(row: DayStatusEntity): DayStateKind? =
            row.state ?: DayStateKind.COMPLETE.takeIf { row.markedComplete }
    }
}

@Singleton
class DayStatusRepository
    @Inject
    constructor(
        private val dao: DayStatusDao,
        private val clock: DayClock,
        /** B1: the one stamper (Hilt injects the app's singleton; tests may leave the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
        /** 011 T603: every write is one journaled change (Hilt injects it; a DAO-only test may leave none). */
        private val changes: ChangeWriter? = null,
    ) {
        private val writes = DayStatusWrites(dao, clock, stamps)

        fun observe(day: String): Flow<DayStatusEntity?> = dao.observeDay(day)

        suspend fun get(day: String): DayStatusEntity? = writes.get(day)

        /** 1.6 callers: complete ⇔ COMPLETE; off ⇔ no state (the skips stay). */
        suspend fun setComplete(day: String, complete: Boolean) {
            changes.record { writes.setState(day, DayStateKind.COMPLETE.takeIf { complete }) }
        }

        /** Each write returns the row before, for its Undo ([restore]). */
        suspend fun setState(
            day: String,
            state: DayStateKind?,
        ): DayStatusEntity? = changes.record { writes.setState(day, state) }

        suspend fun skip(day: String, slots: Set<MealSlot>): DayStatusEntity? = changes.record {
            writes.skip(day, slots)
        }

        suspend fun unskip(day: String, slots: Set<MealSlot>): DayStatusEntity? = changes.record {
            writes.unskip(day, slots)
        }

        suspend fun reopen(day: String): DayStatusEntity? = changes.record { writes.reopen(day) }

        suspend fun fasted(day: String, slots: Set<MealSlot>): DayStatusEntity? = changes.record {
            writes.fasted(day, slots)
        }

        suspend fun restore(day: String, before: DayStatusEntity?) = changes.record { writes.restore(day, before) }

        /**
         * 011 review R3: [block]'s day writes as one change — an Undo event built inside it carries the group, so the
         * bar offers it (never a snackbar beside it) and its Undo is the journal revert.
         */
        suspend fun <T> oneChange(block: suspend () -> T): T = changes.record(block = block)
    }
