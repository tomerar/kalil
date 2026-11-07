package app.kalil.data.repo

import androidx.room.withTransaction
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class EntryWithItems(val entry: FoodEntryEntity, val items: List<FoodItemEntity>) {
    val kcal: Double get() = items.sumOf { it.kcal }
    val proteinG: Double get() = items.sumOf { it.proteinG }
    val carbsG: Double get() = items.sumOf { it.carbsG }
    val fatG: Double get() = items.sumOf { it.fatG }
}

/** Food entries + items. Every write stamps updatedAt; deletes are soft (FR-008, Constitution I). */
@Singleton
class FoodRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
    ) {
        private val entries = db.foodEntryDao()
        private val items = db.foodItemDao()

        fun observeDay(day: String): Flow<List<EntryWithItems>> =
            combine(entries.observeDay(day), items.observeDay(day)) { e, i ->
                val byEntry = i.groupBy { it.entryId }
                e.map { EntryWithItems(it, byEntry[it.id].orEmpty()) }
            }

        suspend fun get(entryId: String): EntryWithItems? {
            val entry = entries.get(entryId) ?: return null
            return EntryWithItems(entry, items.forEntry(entryId))
        }

        /** Inserts or replaces an entry and its live items atomically; removed items become tombstones. */
        suspend fun save(entry: FoodEntryEntity, newItems: List<FoodItemEntity>) {
            val now = clock.nowMillis()
            db.withTransaction {
                val keep = newItems.map { it.id }.toSet()
                items.forEntry(entry.id).filter { it.id !in keep }.forEach {
                    items.upsert(it.copy(deletedAt = now, updatedAt = now))
                }
                entries.upsert(entry.copy(updatedAt = now))
                items.upsertAll(newItems.map { it.copy(entryId = entry.id, updatedAt = now) })
            }
        }

        /** Soft delete (recoverable for 30 days). Returns false when the entry does not exist. */
        suspend fun softDelete(entryId: String): Boolean = setDeleted(entryId, deleted = true)

        /** Undo of [softDelete] (snackbar). */
        suspend fun restore(entryId: String): Boolean = setDeleted(entryId, deleted = false)

        private suspend fun setDeleted(entryId: String, deleted: Boolean): Boolean {
            val now = clock.nowMillis()
            return db.withTransaction {
                val entry = entries.get(entryId) ?: return@withTransaction false
                // Idempotent: deleting twice must not move deletedAt (undo would lose the items).
                if ((entry.deletedAt != null) == deleted) return@withTransaction true
                val stamp = if (deleted) now else null
                entries.upsert(entry.copy(deletedAt = stamp, updatedAt = now))
                val all = items.all().filter { it.entryId == entryId }
                // On restore, revive only items deleted together with the entry (not ones removed earlier by an edit).
                val target = if (deleted) {
                    all.filter { it.deletedAt == null }
                } else {
                    all.filter {
                        it.deletedAt ==
                            entry.deletedAt
                    }
                }
                items.upsertAll(target.map { it.copy(deletedAt = stamp, updatedAt = now) })
                true
            }
        }
    }
