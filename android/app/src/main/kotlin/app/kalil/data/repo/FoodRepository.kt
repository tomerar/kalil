package app.kalil.data.repo

import androidx.room.withTransaction
import app.kalil.core.habits.MealTiming
import app.kalil.core.habits.WindowSpec
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.KalilDatabase
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** An item to log (no ids yet). */
data class NewItem(
    val name: String,
    val grams: Double?,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val origin: ItemOrigin,
    val aiConfidence: Double? = null,
    val libraryFoodId: String? = null,
) {
    fun toEntity(entryId: String, now: Long) = FoodItemEntity(
        DayClock.newId(),
        now,
        now,
        null,
        entryId,
        name,
        grams,
        kcal,
        proteinG,
        carbsG,
        fatG,
        origin,
        aiConfidence,
        libraryFoodId,
    )
}

data class EntryWithItems(val entry: FoodEntryEntity, val items: List<FoodItemEntity>) {
    /** Content fingerprint: any change (even within the same millisecond) gives a new version (T253). */
    fun version(): Long {
        val head = listOf(entry.updatedAt, entry.deletedAt, entry.mealSlot, entry.aiStatus)
        val rows = items.sortedBy { it.id }.map {
            listOf(it.id, it.name, it.grams, it.kcal, it.proteinG, it.carbsG, it.fatG)
        }
        return (head + rows).hashCode().toLong()
    }

    /** Only confirmed (or non-AI) entries count toward the day (Constitution II). */
    val counts: Boolean get() = entry.aiStatus == AiStatus.NONE || entry.aiStatus == AiStatus.CONFIRMED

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

        /** DR-32: days with a counted entry since [since] (yyyy-MM-dd), for the logging streak. */
        fun observeLoggedDays(since: String): Flow<List<String>> = entries.observeLoggedDays(since)

        /**
         * Logs a new entry now. Slot = the given one, or the current meal window (MealTiming);
         * outside every window the entry is marked off-schedule (FR-030). Returns the entry id.
         */
        suspend fun log(
            source: FoodSource,
            items: List<NewItem>,
            slot: MealSlot? = null,
            photoPath: String? = null,
            aiStatus: AiStatus = AiStatus.NONE,
            /** 003 T318: a forgotten meal added to an earlier day (from Today's ‹ day › view); null = now. */
            day: String? = null,
            /** 003 T351: when he ate (a Claude meal with "time"); null = now. */
            eatenAt: Long? = null,
            note: String? = null,
        ): String {
            val s = clock.stamp(eatenAt ?: clock.nowMillis())
            val minute = LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin)
            val timing = MealTiming.classify(windows(), minute)
            // After an enabled cut-off, food is off-schedule too (US4 #4) → the check-in asks why.
            // The state machine handles cut-offs at/after midnight (review H3).
            val afterCutoff = db.fastingConfigDao().all().firstOrNull { it.deletedAt == null }
                ?.takeIf { it.mode == app.kalil.core.model.FastingMode.CUTOFF }
                ?.let {
                    app.kalil.core.habits.FastingStateMachine.insideFast(
                        app.kalil.core.habits.FastingPlan(it.mode, cutoffMin = it.cutoffMin),
                        minute,
                    )
                } == true
            val entry = FoodEntryEntity(
                id = DayClock.newId(),
                // Review M4: created now, even when eaten earlier — "edited after logging" checks compare to this.
                createdAt = clock.nowMillis(),
                updatedAt = clock.nowMillis(),
                // A back-filled meal sits at noon of its own day: never inside tonight's fast (review M1).
                loggedAt = day?.let { backfillAt(it, s.tzOffsetMin) } ?: s.epochMillis,
                tzOffsetMin = s.tzOffsetMin,
                logicalDay = day ?: s.logicalDay,
                mealSlot = slot ?: if (day != null) MealSlot.OTHER else timing.slot,
                source = source,
                photoPath = photoPath,
                aiStatus = aiStatus,
                note = note,
                // A back-filled meal isn't "off-schedule now" and never breaks today's fast.
                offSchedule = day == null && (timing.offSchedule || afterCutoff),
            )
            save(entry, items.map { it.toEntity(entry.id, s.epochMillis) })
            if (day == null) app.kalil.habits.HabitsRepository.breakFastAt(db, s.epochMillis)
            return entry.id
        }

        private suspend fun windows() = db.mealWindowDao().all().filter { it.deletedAt == null }
            .map { WindowSpec(it.mealSlot, it.startMin, it.endMin) }

        /** 003 T351: the meal a moment belongs to (its meal window), as [log] would pick it; OTHER outside them. */
        suspend fun slotAt(epochMillis: Long): MealSlot {
            val s = clock.stamp(epochMillis)
            return MealTiming.classify(windows(), LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin)).slot
        }

        private fun backfillAt(day: String, tzOffsetMin: Int): Long =
            java.time.LocalDate.parse(day).atTime(BACKFILL_HOUR, 0)
                .toInstant(java.time.ZoneOffset.ofTotalSeconds(tzOffsetMin * SECONDS_PER_MINUTE)).toEpochMilli()

        fun observe(entryId: String): Flow<EntryWithItems?> =
            combine(entries.observe(entryId), items.observeForEntry(entryId)) { e, i ->
                e?.let { EntryWithItems(it, i) }
            }

        /** Runs [block] in one database transaction (read-check-write without races). */
        suspend fun <R> transaction(block: suspend () -> R): R = db.withTransaction { block() }

        /** Entries still waiting for AI analysis (re-enqueued when a key is added). */
        suspend fun pending(): List<EntryWithItems> = entries.pending().mapNotNull { get(it.id) }

        suspend fun get(entryId: String): EntryWithItems? {
            val entry = entries.get(entryId) ?: return null
            return EntryWithItems(entry, items.forEntry(entryId))
        }

        /**
         * Optimistic concurrency (T253, A10): in ONE transaction, re-reads the meal and saves [change] only if it
         * is still [expectedVersion]. False = it changed meanwhile (or was deleted) — nothing written.
         */
        suspend fun saveIfUnchanged(
            entryId: String,
            expectedVersion: Long,
            change: (EntryWithItems) -> Pair<FoodEntryEntity, List<FoodItemEntity>>,
        ): Boolean = db.withTransaction {
            val current = get(entryId)?.takeIf { it.entry.deletedAt == null && it.version() == expectedVersion }
            if (current == null) {
                false
            } else {
                val (entry, newItems) = change(current)
                save(entry, newItems)
                true
            }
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

        /**
         * DR-04 "Recently deleted": entries deleted since [since], newest first, each with the items that
         * were deleted together with it (the ones [restore] brings back).
         */
        suspend fun deletedSince(since: Long): List<EntryWithItems> = entries.deletedSince(since).map { e ->
            EntryWithItems(e, items.allForEntry(e.id).filter { it.deletedAt == e.deletedAt })
        }

        /** Undo of [softDelete] (snackbar, Recently deleted): updatedAt is newer than the tombstone's (G20). */
        suspend fun restore(entryId: String): Boolean = setDeleted(entryId, deleted = false)

        private suspend fun setDeleted(entryId: String, deleted: Boolean): Boolean {
            val now = clock.nowMillis()
            return db.withTransaction {
                val entry = entries.get(entryId) ?: return@withTransaction false
                // Idempotent: deleting twice must not move deletedAt (undo would lose the items).
                if ((entry.deletedAt != null) == deleted) return@withTransaction true
                val stamp = if (deleted) now else null

                // G20 / DR-04: a restore is newer than the tombstone, even if the clock went back.
                fun at(updatedAt: Long) = if (deleted) now else restoredAt(now, updatedAt)
                entries.upsert(entry.copy(deletedAt = stamp, updatedAt = at(entry.updatedAt)))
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
                items.upsertAll(target.map { it.copy(deletedAt = stamp, updatedAt = at(it.updatedAt)) })
                true
            }
        }
    }

private const val BACKFILL_HOUR = 12
private const val SECONDS_PER_MINUTE = 60
