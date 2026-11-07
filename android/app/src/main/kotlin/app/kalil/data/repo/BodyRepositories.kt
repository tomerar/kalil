package app.kalil.data.repo

import app.kalil.core.model.MeasureSource
import app.kalil.data.dao.DayStatusDao
import app.kalil.data.dao.WaterEntryDao
import app.kalil.data.dao.WeightEntryDao
import app.kalil.data.entity.DayStatusEntity
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.entity.WeightEntryEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WaterRepository
    @Inject
    constructor(
        private val dao: WaterEntryDao,
        private val clock: DayClock,
    ) {
        fun observeTotal(day: String): Flow<Int> = dao.observeTotal(day)

        /** Logs [ml] now; returns the new entry id (for undo). */
        suspend fun add(ml: Int): String {
            require(ml in 1..MAX_ML_PER_ENTRY) { "ml out of range: $ml" }
            val s = clock.stamp()
            val id = DayClock.newId()
            dao.upsert(
                WaterEntryEntity(
                    id,
                    s.epochMillis,
                    s.epochMillis,
                    null,
                    s.epochMillis,
                    s.tzOffsetMin,
                    s.logicalDay,
                    ml,
                ),
            )
            return id
        }

        suspend fun softDelete(id: String) {
            val row = dao.all().firstOrNull { it.id == id } ?: return
            val now = clock.nowMillis()
            dao.upsert(row.copy(deletedAt = now, updatedAt = now))
        }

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
    ) {
        fun observeAll(): Flow<List<WeightEntryEntity>> = dao.observeAll()

        fun observeLatest(): Flow<WeightEntryEntity?> = dao.observeLatest()

        suspend fun logForDay(
            day: String,
            kg: Double,
            source: MeasureSource = MeasureSource.MANUAL,
        ): WeightEntryEntity {
            require(kg in MIN_KG..MAX_KG) { "kg out of range: $kg" }
            val now = clock.nowMillis()
            val existing = dao.forDay(day)
            val row = existing?.copy(kg = kg, source = source, updatedAt = now)
                ?: WeightEntryEntity(DayClock.newId(), now, now, null, day, kg, source)
            dao.upsert(row)
            return row
        }

        suspend fun logToday(kg: Double): WeightEntryEntity = logForDay(clock.today(), kg)

        companion object {
            const val MIN_KG = 25.0
            const val MAX_KG = 350.0
        }
    }

@Singleton
class DayStatusRepository
    @Inject
    constructor(
        private val dao: DayStatusDao,
        private val clock: DayClock,
    ) {
        fun observe(day: String): Flow<DayStatusEntity?> = dao.observeDay(day)

        suspend fun setComplete(day: String, complete: Boolean) {
            val now = clock.nowMillis()
            val existing = dao.all().firstOrNull { it.logicalDay == day }
            dao.upsert(
                existing?.copy(markedComplete = complete, updatedAt = now, deletedAt = null)
                    ?: DayStatusEntity(DayClock.newId(), now, now, null, day, complete),
            )
        }
    }
