package app.kalil.data.repo

import app.kalil.core.model.MeasureSource
import app.kalil.core.target.TargetCalculator
import app.kalil.data.dao.DayStatusDao
import app.kalil.data.dao.WaterEntryDao
import app.kalil.data.dao.WeightEntryDao
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeightEntryEntity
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
        suspend fun add(ml: Int): String {
            val id = DayClock.newId()
            dao.upsert(newEntry(id, ml))
            return id
        }

        /**
         * NEW-13: +250 / +500 from a reminder — once per firing. [actionId] travels in the notification's intent; the
         * row id is derived from it, so a double tap or a broadcast delivered again adds nothing (and an Undone one
         * never comes back). Returns the new id, or null when this firing's water was already saved.
         */
        suspend fun addOnce(actionId: String, ml: Int): String? {
            val id = java.util.UUID.nameUUIDFromBytes("water-action:$actionId".toByteArray()).toString()
            return id.takeIf { dao.insertIfAbsent(newEntry(id, ml)) != -1L }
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

        suspend fun softDelete(id: String) {
            val row = dao.get(id) ?: return
            if (row.deletedAt != null) return
            val at = stamps.stamp(row.updatedAt)
            dao.upsert(row.copy(deletedAt = at, updatedAt = at))
        }

        /** Undo of [softDelete] (snackbar, Recently deleted): updatedAt is newer than the tombstone's (G20). */
        suspend fun restore(id: String) {
            val row = dao.get(id) ?: return
            if (row.deletedAt == null) return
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
            return writeLock.withLock {
                val now = clock.nowMillis()
                val live = dao.forDay(day)
                val at = stamps.stamp(live?.updatedAt ?: Long.MIN_VALUE)
                val row = live?.copy(kg = kg, source = source, updatedAt = at)
                    ?: WeightEntryEntity(DayClock.newId(), now, at, null, day, kg, source)
                dao.upsert(row)
                row
            }
        }

        suspend fun logToday(kg: Double): WeightEntryEntity = logForDay(clock.today(), kg)

        /** A-05: removes a past weigh-in (soft delete, recoverable; Undo = [restoreWeight]). */
        suspend fun deleteWeight(id: String) = writeLock.withLock {
            val row = dao.get(id) ?: return@withLock
            if (row.deletedAt != null) return@withLock
            val at = stamps.stamp(row.updatedAt)
            dao.upsert(row.copy(deletedAt = at, updatedAt = at))
        }

        /** Undo of [deleteWeight]; skipped if that day got a new live weigh-in meanwhile (one live row per day). */
        suspend fun restoreWeight(id: String) = writeLock.withLock {
            val row = dao.get(id) ?: return@withLock
            if (row.deletedAt == null || dao.forDay(row.logicalDay) != null) return@withLock
            dao.upsert(row.copy(deletedAt = null, updatedAt = stamps.stamp(row.updatedAt)))
        }

        /** DR-04: weights deleted since [since], newest first. */
        suspend fun deletedSince(since: Long): List<WeightEntryEntity> = dao.deletedSince(since)

        /**
         * DR-04: brings a deleted weight back to its day. One live weight per day (P0-08): a weight logged
         * there since is set aside as a tombstone — it shows in Recently deleted, so nothing is lost.
         */
        suspend fun restore(id: String): Boolean = writeLock.withLock {
            val row = dao.get(id) ?: return@withLock false
            if (row.deletedAt == null) return@withLock true
            dao.forDay(row.logicalDay)?.let { live ->
                val at = stamps.stamp(live.updatedAt)
                dao.upsert(live.copy(deletedAt = at, updatedAt = at))
            }
            dao.upsert(row.copy(deletedAt = null, updatedAt = stamps.stamp(row.updatedAt)))
            true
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
    ) {
        fun observe(day: String): Flow<DayStatusEntity?> = dao.observeDay(day)

        suspend fun setComplete(day: String, complete: Boolean) {
            val now = clock.nowMillis()
            val existing = dao.all().firstOrNull { it.logicalDay == day }
            val at = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
            dao.upsert(
                existing?.copy(markedComplete = complete, updatedAt = at, deletedAt = null)
                    ?: DayStatusEntity(DayClock.newId(), now, at, null, day, complete),
            )
        }
    }
