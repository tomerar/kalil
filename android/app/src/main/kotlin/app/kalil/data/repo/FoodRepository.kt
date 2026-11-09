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
import app.kalil.data.dao.EntryWithItemsRow
import app.kalil.data.entity.FoodEntryEntity
import app.kalil.data.entity.FoodItemEntity
import app.kalil.food.LibraryWrites
import app.kalil.food.SideEffects
import app.kalil.food.UndoEvent
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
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

/**
 * One new entry to log (T439). [entryId] is created once by the screen and kept in its SavedStateHandle: logging the
 * same id again is a no-op ([LogOutcome.AlreadySaved]), so a double tap, a retry or a process death never logs twice
 * (SM-F-05).
 */
data class LogRequest(
    val source: FoodSource,
    val items: List<NewItem>,
    val slot: MealSlot? = null,
    val photoPath: String? = null,
    val aiStatus: AiStatus = AiStatus.NONE,
    /** 003 T318: a forgotten meal added to an earlier day (from Today's ‹ day › view); null = now. */
    val day: String? = null,
    /** 003 T351: when he ate (a Claude meal with "time"); null = now. */
    val eatenAt: Long? = null,
    val note: String? = null,
    val entryId: String = DayClock.newId(),
    /** G9: the Claude block's fingerprint, written on the row; a live one within 24 h is a duplicate. */
    val fingerprint: String? = null,
    /** "ייבא שוב": he really ate it twice — still writes the fingerprint. */
    val allowDuplicate: Boolean = false,
    /** Remember every item in the library (FR-005), inside the same transaction. */
    val learn: Boolean = false,
    /** The library food that was re-logged: `useCount + 1` inside the same transaction. */
    val usedFoodId: String? = null,
)

/** What [FoodRepository.log] did. */
sealed interface LogOutcome {
    val entryId: String

    /** Written now; [undo] reverses every part of it (G20). */
    data class Logged(val undo: UndoEvent.Logged) : LogOutcome {
        override val entryId: String get() = undo.entryId
    }

    /** This id was already logged (a repeated save): nothing written, no second Undo. */
    data class AlreadySaved(override val entryId: String) : LogOutcome

    /** G9: the same Claude block is already a live entry from the last 24 h — nothing written. */
    data class Duplicate(override val entryId: String) : LogOutcome
}

/** What a Review Confirm did (SM-F-14). */
sealed interface ConfirmOutcome {
    data class Confirmed(val undo: UndoEvent.Logged) : ConfirmOutcome

    /** The meal changed after the screen loaded it: nothing written; [latest] is what to show. */
    data class Changed(val latest: EntryWithItems) : ConfirmOutcome

    /** Deleted meanwhile: nothing written. */
    data object Gone : ConfirmOutcome
}

/**
 * Food entries + items: the ONE write path for `food_entry`/`food_item` (B4, architecture test). Every write runs its
 * side-effect steps in one NonCancellable transaction — fast recompute, fingerprint, library deltas, Undo snapshot —
 * and stamps `updatedAt` with the [WriteClock] (B1). Alarms and widgets follow after commit through Room's
 * invalidation observers (fast log → ongoing notification, food → widgets/backup). Deletes are soft (FR-008).
 * No Mutex is ever taken inside the transaction (B5).
 */
@Suppress("TooManyFunctions") // the one write path for food (B4): every food mutation lives here
@Singleton
class FoodRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        internal val writeClock: WriteClock = WriteClock(clock, WriteClock.databaseHighWater(db)),
        private val fastBreak: FastBreakThreshold = FastBreakThreshold(),
    ) {
        private val entries = db.foodEntryDao()
        private val items = db.foodItemDao()
        private val library = LibraryWrites(db.libraryFoodDao(), writeClock, clock)
        private val fast = FoodFastStep(db, clock, writeClock)

        /** The day's live entries, each with its live items, from ONE query (B14, SM-F-19: no 0-kcal flash). */
        fun observeDay(day: String): Flow<List<EntryWithItems>> =
            entries.observeDayWithItems(day).map { rows -> rows.map { it.live() } }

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
            day: String? = null,
            eatenAt: Long? = null,
            note: String? = null,
        ): String = log(LogRequest(source, items, slot, photoPath, aiStatus, day, eatenAt, note)).entryId

        /** [LogRequest] → one transaction: the entry, its items, fingerprint, library deltas, fast recompute. */
        suspend fun log(request: LogRequest): LogOutcome = write {
            existingOutcome(request) ?: insert(request)
        }

        private suspend fun existingOutcome(request: LogRequest): LogOutcome? {
            if (entries.get(request.entryId) != null) return LogOutcome.AlreadySaved(request.entryId)
            val fp = request.fingerprint?.takeUnless { request.allowDuplicate } ?: return null
            return importedEntry(fp)?.let { LogOutcome.Duplicate(it) }
        }

        /** G9: the live entry imported from this Claude block within the last 24 h, if any. */
        suspend fun importedEntry(fingerprint: String): String? =
            entries.liveByFingerprint(fingerprint, clock.nowMillis() - DUPLICATE_WINDOW)?.id

        private suspend fun insert(request: LogRequest): LogOutcome {
            val s = clock.stamp(request.eatenAt ?: clock.nowMillis())
            val day = request.day
            val minute = LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin)
            val timing = MealTiming.classify(windows(), minute)
            val at = writeClock.stamp()
            val entry = FoodEntryEntity(
                id = request.entryId,
                // Review M4: created now, even when eaten earlier — "edited after logging" checks compare to this.
                createdAt = clock.nowMillis(),
                updatedAt = at,
                // A back-filled meal sits at noon of its own day: never inside tonight's fast (review M1).
                loggedAt = day?.let { backfillAt(it, s.tzOffsetMin) } ?: s.epochMillis,
                tzOffsetMin = s.tzOffsetMin,
                logicalDay = day ?: s.logicalDay,
                mealSlot = request.slot ?: if (day != null) MealSlot.OTHER else timing.slot,
                source = request.source,
                photoPath = request.photoPath,
                aiStatus = request.aiStatus,
                note = request.note,
                // A back-filled meal isn't "off-schedule now".
                offSchedule = day == null && offSchedule(minute),
                claudeFingerprint = request.fingerprint,
                importedAt = request.fingerprint?.let { at },
            )
            entries.upsert(entry)
            items.upsertAll(request.items.map { it.toEntity(entry.id, s.epochMillis).copy(updatedAt = at) })
            val deltas = buildList {
                if (request.learn) request.items.forEach { add(library.learn(it)) }
                request.usedFoodId?.let { library.markUsed(it) }?.let(::add)
            }
            return LogOutcome.Logged(UndoEvent.Logged(entry.id, SideEffects(request.fingerprint, deltas)))
        }

        /** Outside every meal window, or after an enabled cut-off (US4 #4) → the check-in asks why (FR-030). */
        private suspend fun offSchedule(minute: Int): Boolean {
            // The state machine handles cut-offs at/after midnight (review H3).
            val afterCutoff = db.fastingConfigDao().all().firstOrNull { it.deletedAt == null }
                ?.takeIf { it.mode == app.kalil.core.model.FastingMode.CUTOFF }
                ?.let {
                    app.kalil.core.habits.FastingStateMachine.insideFast(
                        app.kalil.core.habits.FastingPlan(it.mode, cutoffMin = it.cutoffMin),
                        minute,
                    )
                } == true
            return MealTiming.classify(windows(), minute).offSchedule || afterCutoff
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

        fun observe(entryId: String): Flow<EntryWithItems?> = entries.observeWithItems(entryId).map { it?.live() }

        /** B14: deleted items are hidden (the relation loads every item of the entry). */
        private fun EntryWithItemsRow.live() = EntryWithItems(entry, items.filter { it.deletedAt == null })

        /** Runs [block] in one database transaction (read-check-write without races). */
        suspend fun <R> transaction(block: suspend () -> R): R = db.withTransaction { block() }

        /** Entries saved by Kalil ≤ 1.2 still marked PENDING (D-52 sweep). */
        suspend fun pending(): List<EntryWithItems> = entries.pending().mapNotNull { get(it.id) }

        suspend fun get(entryId: String): EntryWithItems? {
            val entry = entries.get(entryId) ?: return null
            return EntryWithItems(entry, items.forEntry(entryId))
        }

        /**
         * Optimistic concurrency (T253, A10): in ONE transaction, re-reads the meal and saves [change] only if it
         * is still [expectedVersion]. False = it changed meanwhile (or was deleted) — nothing written.
         * A new slot or time recomputes off-schedule (SM-F-13).
         */
        suspend fun saveIfUnchanged(
            entryId: String,
            expectedVersion: Long,
            change: (EntryWithItems) -> Pair<FoodEntryEntity, List<FoodItemEntity>>,
        ): Boolean = write {
            val current = get(entryId)?.takeIf { it.entry.deletedAt == null && it.version() == expectedVersion }
            if (current == null) {
                false
            } else {
                val (entry, newItems) = change(current)
                saveRows(withOffSchedule(current.entry, entry), newItems)
                true
            }
        }

        /**
         * Review Confirm (T044): the owner's final [newItems] replace the proposal and are all learned (FR-005), in one
         * transaction — only if the meal is still [expectedVersion] (SM-F-14, like [saveIfUnchanged]); the Undo
         * snapshot puts the proposal back (G20).
         */
        suspend fun confirmProposal(
            entryId: String,
            expectedVersion: Long,
            slot: MealSlot,
            newItems: List<NewItem>,
        ): ConfirmOutcome = write {
            val current = get(entryId)?.takeIf { it.entry.deletedAt == null }
            when {
                current == null -> ConfirmOutcome.Gone
                current.version() != expectedVersion -> ConfirmOutcome.Changed(current)
                else -> ConfirmOutcome.Confirmed(confirmRows(current, slot, newItems))
            }
        }

        private suspend fun confirmRows(
            current: EntryWithItems,
            slot: MealSlot,
            newItems: List<NewItem>,
        ): UndoEvent.Logged {
            val before = current.entry
            val rows = newItems.map { it.toEntity(before.id, clock.nowMillis()) }
            saveRows(before.copy(aiStatus = AiStatus.CONFIRMED, mealSlot = slot), rows)
            val deltas = newItems.map { library.learn(it) }
            val fx = SideEffects(
                libraryDeltas = deltas,
                aiStatusBefore = before.aiStatus,
                slotBefore = before.mealSlot,
                itemIdsBefore = current.items.map { it.id },
            )
            return UndoEvent.Logged(before.id, fx)
        }

        /**
         * G20 Undo = the inverse, in one transaction, every row stamped by the WriteClock (never the old updatedAt):
         * a new log is deleted (its fingerprint stops counting, so a re-import is new), a Review Confirm goes back to
         * the proposal, library deltas are reverted, and the fast is recomputed (a fast that meal broke reopens,
         * SM-T-02). Idempotent: a second Undo of the same event changes nothing. False = not a food event / gone.
         */
        suspend fun undo(event: UndoEvent): Boolean = when (event) {
            is UndoEvent.Logged -> write { undoLogged(event) }
            is UndoEvent.Deleted -> restore(event.entryId)
            is UndoEvent.WaterLogged, is UndoEvent.WaterDeleted -> false
        }

        private suspend fun undoLogged(event: UndoEvent.Logged): Boolean {
            val fx = event.sideEffects
            val entry = entries.get(event.entryId)?.takeIf { it.deletedAt == null } ?: return false
            val before = fx.aiStatusBefore
            if (before == null) {
                setDeleted(entry.id, deleted = true)
            } else {
                if (entry.aiStatus != AiStatus.CONFIRMED) return false
                unconfirm(entry, before, fx)
            }
            fx.libraryDeltas.asReversed().forEach { library.revert(it) }
            return true
        }

        /** Review Confirm undone: the proposal's own items and status come back; the confirmed items are tombstoned. */
        private suspend fun unconfirm(entry: FoodEntryEntity, before: AiStatus, fx: SideEffects) {
            val all = items.allForEntry(entry.id)
            val proposal = all.filter { it.id in fx.itemIdsBefore }
            val revived = proposal.map { it.copy(deletedAt = null) }
            saveRows(entry.copy(aiStatus = before, mealSlot = fx.slotBefore ?: entry.mealSlot), revived)
        }

        /**
         * SM-F-11 "Keep mine" on a meal deleted while the edit form was open: the tombstone comes back with his draft,
         * on its own day and time (never re-logged today, now). Returns its Undo (delete again); null = no such meal.
         */
        suspend fun restoreWithDraft(entryId: String, slot: MealSlot?, draft: List<FoodItemEntity>): UndoEvent.Logged? =
            write {
                val entry = entries.get(entryId) ?: return@write null
                saveRows(entry.copy(deletedAt = null, mealSlot = slot ?: entry.mealSlot), draft)
                UndoEvent.Logged(entryId)
            }

        private suspend fun withOffSchedule(before: FoodEntryEntity, after: FoodEntryEntity): FoodEntryEntity {
            if (before.mealSlot == after.mealSlot && before.loggedAt == after.loggedAt) return after
            val minute = LogicalDay.minuteOfDay(after.loggedAt, after.tzOffsetMin)
            // A back-filled meal (exactly noon of its own day, as [log] places it) is never off-schedule.
            val backfilled = after.loggedAt == backfillAt(after.logicalDay, after.tzOffsetMin)
            return after.copy(offSchedule = !backfilled && offSchedule(minute))
        }

        /** Inserts or replaces an entry and its live items atomically; removed items become tombstones. */
        suspend fun save(entry: FoodEntryEntity, newItems: List<FoodItemEntity>) {
            write { saveRows(entry, newItems) }
        }

        private suspend fun saveRows(entry: FoodEntryEntity, newItems: List<FoodItemEntity>) {
            val before = items.allForEntry(entry.id)
            val old = entries.get(entry.id)
            val at = writeClock.stampAll(before.map { it.updatedAt } + listOfNotNull(old?.updatedAt, entry.updatedAt))
            val keep = newItems.map { it.id }.toSet()
            before.filter { it.deletedAt == null && it.id !in keep }.forEach {
                items.upsert(it.copy(deletedAt = at, updatedAt = at))
            }
            entries.upsert(entry.copy(updatedAt = at))
            items.upsertAll(newItems.map { it.copy(entryId = entry.id, updatedAt = at) })
        }

        /** Soft delete (recoverable for 30 days). Returns false when the entry does not exist. */
        suspend fun softDelete(entryId: String): Boolean = write { setDeleted(entryId, deleted = true) }

        /**
         * DR-04 "Recently deleted": entries deleted since [since], newest first, each with the items that
         * were deleted together with it (the ones [restore] brings back).
         */
        suspend fun deletedSince(since: Long): List<EntryWithItems> = entries.deletedSince(since).map { e ->
            EntryWithItems(e, items.allForEntry(e.id).filter { it.deletedAt == e.deletedAt })
        }

        /** Undo of [softDelete] (snackbar, Recently deleted): updatedAt is newer than the tombstone's (G20). */
        suspend fun restore(entryId: String): Boolean = write { setDeleted(entryId, deleted = false) }

        private suspend fun setDeleted(entryId: String, deleted: Boolean): Boolean {
            val entry = entries.get(entryId) ?: return false
            // Idempotent: deleting twice must not move deletedAt (undo would lose the items).
            if ((entry.deletedAt != null) == deleted) return true
            val all = items.allForEntry(entryId)
            // On restore, revive only items deleted together with the entry (not ones removed earlier by an edit).
            val target = all.filter { it.deletedAt == if (deleted) null else entry.deletedAt }
            // G20 / B1: newer than the tombstone and every item, even if the clock went back.
            val at = writeClock.stampAll(target.map { it.updatedAt } + entry.updatedAt)
            val stamp = if (deleted) at else null
            entries.upsert(entry.copy(deletedAt = stamp, updatedAt = at))
            items.upsertAll(target.map { it.copy(deletedAt = stamp, updatedAt = at) })
            return true
        }

        /**
         * B4/B5: every food write — NonCancellable (Back or a process kill can't stop it halfway) and one transaction
         * with its side effects; the fast is recomputed from the food inside it (SM-T-02). The threshold is read first,
         * outside the transaction.
         */
        private suspend fun <R> write(block: suspend () -> R): R {
            val threshold = fastBreak.kcal()
            val legacyBefore = fastBreak.legacyBefore()
            return withContext(NonCancellable) {
                db.withTransaction { block().also { fast.run(threshold, legacyBefore = legacyBefore) } }
            }
        }

        companion object {
            /** G9: the same Claude block within this window is a duplicate. */
            const val DUPLICATE_WINDOW = 24L * 60 * 60_000
            private const val BACKFILL_HOUR = 12
            private const val SECONDS_PER_MINUTE = 60
        }
    }
