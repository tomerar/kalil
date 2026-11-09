package app.kalil.data.repo

import androidx.room.withTransaction
import app.kalil.core.food.CopyPlan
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
    /**
     * T407 (owner, G5): the count and unit as logged — "2 slices" = qty 2, unit "slice" (a code or a portion name)
     * with grams 60; grams stay the source for kcal. Null = logged by weight only. Every log path fills these
     * (My foods, recipes, barcode, re-log; T420b Claude imports reuse it).
     */
    val qty: Double? = null,
    val unit: String? = null,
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
        qty = qty?.takeIf { unit != null },
        unit = unit?.takeIf { qty != null },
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
    /** G23: the amount [usedFoodId] remembers for its next log (servings / grams), in the same transaction. */
    val usedQty: Double? = null,
    val usedGrams: Double? = null,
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

/**
 * T403 edit sheet → [FoodRepository.saveIfUnchanged]: the meal as the owner left it. [day]/[time] null = unchanged (the
 * stored moment and offset are kept); either set = re-stamped (G18). [items] are the live rows (ids kept; a row left
 * out becomes a tombstone).
 */
data class EntryEdit(
    val slot: MealSlot,
    val items: List<FoodItemEntity>,
    val day: java.time.LocalDate? = null,
    val time: java.time.LocalTime? = null,
    val note: String? = null,
)

/** What an edit-sheet save did (FR-L02, G21). */
sealed interface EditOutcome {
    /** Written; [undo] writes the old values back. */
    data class Saved(val undo: UndoEvent.Edited) : EditOutcome

    /** Someone else changed the meal after the sheet loaded it: nothing written; [latest] is the meal now. */
    data class Changed(val latest: EntryWithItems) : EditOutcome

    /** Deleted meanwhile: nothing written (Keep mine → [FoodRepository.restoreWithEdit]). */
    data object Gone : EditOutcome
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
        private val drinks = FoodDrinkStep(db, clock, writeClock)

        /** The day's live entries, each with its live items, from ONE query (B14, SM-F-19: no 0-kcal flash). */
        fun observeDay(day: String): Flow<List<EntryWithItems>> =
            entries.observeDayWithItems(day).map { rows -> rows.map { it.live() } }

        /** T416: each day's totals since [since] (yyyy-MM-dd), newest first, from one query. */
        fun observeDayTotals(since: String): Flow<List<app.kalil.core.history.DayTotals>> =
            entries.observeDayTotals(since).map { rows ->
                rows.mapNotNull { r ->
                    runCatching { java.time.LocalDate.parse(r.logicalDay) }.getOrNull()?.let {
                        app.kalil.core.history.DayTotals(it, r.kcal.toInt(), r.meals, r.entries, r.markedComplete)
                    }
                }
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
                request.usedFoodId?.let { library.markUsed(it, request.usedQty, request.usedGrams) }?.let(::add)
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

        /** T407: the unit the library food [foodId] was last logged in ("slice"); null = by weight / never. */
        suspend fun lastUnitOf(foodId: String): String? = items.lastUnit(foodId)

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
         * FR-L02 / G21 (T402): the edit sheet's save — in ONE transaction, only if the meal is live and its updatedAt
         * is still [expectedUpdatedAt] (every write stamps a strictly newer one, B1). A new day or time re-stamps the
         * moment (G18) and recomputes off-schedule (SM-F-13); an AI meal he edited counts as confirmed (Constitution
         * II). A repeated save of the same draft finds a newer updatedAt → [EditOutcome.Changed], never a 2nd write.
         */
        suspend fun saveIfUnchanged(entryId: String, expectedUpdatedAt: Long, edit: EntryEdit): EditOutcome = write {
            val current = liveGet(entryId)
            when {
                current == null -> EditOutcome.Gone
                current.entry.updatedAt != expectedUpdatedAt -> EditOutcome.Changed(current)
                else -> {
                    saveRows(withOffSchedule(current.entry, edited(current.entry, edit)), edit.items)
                    EditOutcome.Saved(UndoEvent.Edited(current))
                }
            }
        }

        /**
         * G21 / SM-F-11 "Keep mine" on a meal deleted while the sheet was open: it comes back with his edit, on its
         * own day (or the day he chose). Its Undo deletes it again. Null = no such meal.
         */
        suspend fun restoreWithEdit(entryId: String, edit: EntryEdit): UndoEvent.Logged? = write {
            val entry = entries.get(entryId) ?: return@write null
            val revived = entry.copy(deletedAt = null)
            saveRows(withOffSchedule(revived, edited(revived, edit)), edit.items)
            UndoEvent.Logged(entryId)
        }

        private suspend fun edited(entry: FoodEntryEntity, edit: EntryEdit): FoodEntryEntity {
            val status = if (entry.aiStatus == AiStatus.NONE) AiStatus.NONE else AiStatus.CONFIRMED
            val base = entry.copy(mealSlot = edit.slot, note = edit.note, aiStatus = status)
            if (edit.day == null && edit.time == null) return base
            val day = edit.day ?: java.time.LocalDate.parse(entry.logicalDay)
            val time = edit.time ?: LogicalDay.localTime(entry.loggedAt, entry.tzOffsetMin)
            return base.placed(LogicalDay.restamp(day, time, clock.zone(), clock.dayStartHour()))
        }

        private fun FoodEntryEntity.placed(s: LogicalDay.Stamp) =
            copy(loggedAt = s.epochMillis, tzOffsetMin = s.offsetMinutes, logicalDay = s.logicalDay.toString())

        private fun FoodEntryEntity.placed(p: CopyPlan.Placement) =
            placed(LogicalDay.Stamp(p.epochMillis, p.offsetMinutes, p.logicalDay)).copy(mealSlot = p.slot)

        /**
         * T402 move (G19): each live meal to [target] (CopyPlan: same day keeps its moment, another day takes its
         * clock time there); off-schedule recomputed. One [UndoEvent.Moved] puts the whole batch back. Null = nothing
         * moved (none live, or the day is more than a week ahead).
         */
        suspend fun move(entryIds: List<String>, target: CopyPlan.Target): UndoEvent.Moved? = write {
            val moved = entryIds.distinct().mapNotNull { liveGet(it) }.mapNotNull { e ->
                placement(e.entry, target)?.let { p ->
                    saveRows(withOffSchedule(e.entry, e.entry.placed(p)), e.items)
                    e
                }
            }
            moved.takeIf { it.isNotEmpty() }?.let { UndoEvent.Moved(it) }
        }

        /**
         * G11 "העבר את הפריט": the item leaves its meal for a new meal at [target]. The only item of a meal moves the
         * whole meal. One Undo puts it back. Null = no such live item, or the day is too far ahead.
         */
        suspend fun moveItem(entryId: String, itemId: String, target: CopyPlan.Target): UndoEvent.Moved? = write {
            val source = liveGet(entryId)
            val item = source?.items?.firstOrNull { it.id == itemId }
            val p = source?.let { placement(it.entry, target) }
            when {
                source == null || item == null || p == null -> null
                source.items.size == 1 -> {
                    saveRows(withOffSchedule(source.entry, source.entry.placed(p)), source.items)
                    UndoEvent.Moved(listOf(source))
                }
                else -> {
                    saveRows(source.entry, source.items.filter { it.id != itemId })
                    val now = clock.nowMillis()
                    val split = source.entry.placed(p).copy(
                        id = DayClock.newId(),
                        createdAt = now,
                        note = null,
                        claudeRef = null,
                        claudeFingerprint = null,
                        importedAt = null,
                        offSchedule = false,
                    )
                    saveRows(split, listOf(item.copy(id = DayClock.newId(), entryId = split.id, createdAt = now)))
                    UndoEvent.Moved(listOf(source), createdIds = listOf(split.id))
                }
            }
        }

        /**
         * T402 copy (G19): new ids, placed by CopyPlan, `copiedFromId` = the source, Claude ref and fingerprint null
         * (a re-import never matches a copy), no off-schedule check-in. Meals still waiting for review are skipped.
         * One [UndoEvent.Copied] deletes every copy. Null = nothing copied.
         */
        suspend fun copy(entryIds: List<String>, target: CopyPlan.Target): UndoEvent.Copied? =
            copy(entryIds, listOf(target))

        /** T406 (US-L3): copy to several chosen dates at once — one transaction, one Undo for every copy. */
        suspend fun copy(entryIds: List<String>, targets: List<CopyPlan.Target>): UndoEvent.Copied? = write {
            val sources = entryIds.distinct().mapNotNull { liveGet(it) }.filter { it.counts }
            val newIds = targets.distinct().flatMap { target ->
                sources.mapNotNull { e -> placement(e.entry, target)?.let { p -> copyRows(e, p) } }
            }
            newIds.takeIf { it.isNotEmpty() }?.let { UndoEvent.Copied(it) }
        }

        private suspend fun copyRows(e: EntryWithItems, p: CopyPlan.Placement): String {
            val now = clock.nowMillis()
            val copy = e.entry.placed(p).copy(
                id = DayClock.newId(),
                createdAt = now,
                copiedFromId = e.entry.id,
                claudeRef = null,
                claudeFingerprint = null,
                importedAt = null,
                offSchedule = false,
            )
            saveRows(copy, e.items.map { it.copy(id = DayClock.newId(), entryId = copy.id, createdAt = now) })
            return copy.id
        }

        /** T402 Duplicate (edit sheet): a copy on the same day and meal, at the same moment (G19). */
        suspend fun duplicate(entryId: String): UndoEvent.Copied? {
            val e = liveGet(entryId) ?: return null
            return copy(listOf(entryId), CopyPlan.Target(java.time.LocalDate.parse(e.entry.logicalDay)))
        }

        /** T402 batch delete: the live ones among [entryIds]; one [UndoEvent.DeletedMany] restores exactly those. */
        suspend fun softDeleteMany(entryIds: List<String>): UndoEvent.DeletedMany? = write {
            val live = entryIds.distinct().filter { id -> entries.get(id)?.let { it.deletedAt == null } == true }
            live.forEach { setDeleted(it, deleted = true) }
            live.takeIf { it.isNotEmpty() }?.let { UndoEvent.DeletedMany(it) }
        }

        /** Undo of [softDeleteMany], in one transaction. False = none of them could come back. */
        suspend fun restoreMany(entryIds: List<String>): Boolean = write {
            entryIds.map { id -> entries.get(id)?.deletedAt != null && setDeleted(id, deleted = false) }.any { it }
        }

        private suspend fun liveGet(entryId: String): EntryWithItems? =
            get(entryId)?.takeIf { it.entry.deletedAt == null }

        private suspend fun placement(entry: FoodEntryEntity, target: CopyPlan.Target): CopyPlan.Placement? =
            CopyPlan.place(
                CopyPlan.Source(entry.loggedAt, entry.tzOffsetMin, entry.mealSlot),
                target,
                clock.nowMillis(),
                clock.zone(),
                clock.dayStartHour(),
            )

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
            is UndoEvent.Edited -> write { putBack(event.before) }
            is UndoEvent.Moved -> write {
                val removed = event.createdIds.map { deleteLive(it) }
                (removed + event.before.map { putBack(it) }).any { it }
            }
            is UndoEvent.Copied -> write { event.newIds.map { deleteLive(it) }.any { it } }
            is UndoEvent.DeletedMany -> restoreMany(event.entryIds)
            is UndoEvent.WaterLogged -> deleteDrink(event.entryId) != null
            is UndoEvent.WaterDeleted -> restoreDrink(event.entryId)
            is UndoEvent.DrinkEdited -> write { drinks.undoEdit(event, ::setDeleted, ::putBack) }
        }

        // ---- T414b drinks (G13, B4): the water row and its linked food, always together ----------------------------

        /**
         * T414b (G13): logs a drink — the water row, and for a caloric drink (catalog kcal > 0) a food entry with one
         * item named after it (values = catalog × ml / 100; slot = the meal at that time, else SNACK), linked by
         * `water_entry.foodEntryId`, in ONE transaction with the fast recompute. A repeated [DrinkRequest.id] writes
         * nothing ([DrinkOutcome.AlreadySaved], B7). Its Undo ([UndoEvent.WaterLogged]) removes both.
         */
        suspend fun logDrink(request: DrinkRequest): DrinkOutcome {
            require(request.ml in 1..WaterRepository.MAX_ML_PER_ENTRY) { "ml out of range: ${request.ml}" }
            val placedAt = request.day?.let { backfillAt(it, clock.stamp().tzOffsetMin) } ?: clock.nowMillis()
            return write { drinks.log(request, placedAt, ::slotAt) }
        }

        /** T414c: edits a drink (type, ml, time); the linked food follows (G13). Null = no such live drink. */
        suspend fun editDrink(waterId: String, edit: DrinkEdit): UndoEvent.DrinkEdited? {
            require(edit.ml in 1..WaterRepository.MAX_ML_PER_ENTRY) { "ml out of range: ${edit.ml}" }
            return write { drinks.edit(waterId, edit, ::slotAt, ::setDeleted, ::get) }
        }

        /**
         * T414b/c (G13): deletes a drink and its linked food together (one tombstone stamp). Idempotent; null = no
         * such live drink. Its Undo is [restoreDrink].
         */
        suspend fun deleteDrink(waterId: String): UndoEvent.WaterDeleted? = write {
            val row = drinks.get(waterId)?.takeIf { it.deletedAt == null }
            val food = row?.foodEntryId?.takeIf { entries.get(it)?.deletedAt == null }
            val done = when {
                row == null -> false
                food != null -> setDeleted(food, deleted = true)
                else -> drinks.setAlone(waterId, deleted = true)
            }
            UndoEvent.WaterDeleted(waterId).takeIf { done }
        }

        /** Undo of [deleteDrink]: the drink and its linked food come back together. False = nothing to restore. */
        suspend fun restoreDrink(waterId: String): Boolean = write {
            val row = drinks.get(waterId)?.takeIf { it.deletedAt != null } ?: return@write false
            val food = row.foodEntryId?.let { entries.get(it) }
            if (food != null && food.deletedAt == row.deletedAt) {
                setDeleted(food.id, deleted = false)
            } else {
                drinks.setAlone(waterId, deleted = false)
            }
        }

        /** T414b: the same drink type was logged within a few minutes of now — "log again?" before doubling it. */
        suspend fun possibleDuplicateDrink(drink: String): Boolean {
            val now = clock.nowMillis()
            val recent = db.waterEntryDao().liveSince(now - app.kalil.core.food.DrinkCups.DUPLICATE_WINDOW_MS)
                .map { app.kalil.core.food.DrinkLogRef(it.drink, it.ml, it.loggedAt) }
            return app.kalil.core.food.DrinkCups.isPossibleDuplicate(recent, drink, now)
        }

        private suspend fun deleteLive(entryId: String): Boolean =
            entries.get(entryId)?.deletedAt == null && setDeleted(entryId, deleted = true)

        /**
         * G20 inverse of an edit or a move: [before]'s values written back with a new stamp (never its old updatedAt).
         * A meal deleted since stays deleted; one already back as it was is left alone (a second Undo writes nothing).
         */
        private suspend fun putBack(before: EntryWithItems): Boolean {
            val now = liveGet(before.entry.id) ?: return false
            val same = now.entry.copy(updatedAt = 0) == before.entry.copy(updatedAt = 0) &&
                now.items.map { it.copy(updatedAt = 0) }.toSet() == before.items.map { it.copy(updatedAt = 0) }.toSet()
            if (!same) saveRows(before.entry, before.items)
            return !same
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
            if (old != null && old.loggedAt != entry.loggedAt) drinks.follow(entry, at) // G13: a moved drink's food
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
            // G13: a caloric drink's water row goes and comes back with its food (deleted from either side).
            val linked = drinks.linkedFor(entryId, deleted, entry.deletedAt)
            // G20 / B1: newer than the tombstone and every item, even if the clock went back.
            val at = writeClock.stampAll(target.map { it.updatedAt } + linked.map { it.updatedAt } + entry.updatedAt)
            val stamp = if (deleted) at else null
            entries.upsert(entry.copy(deletedAt = stamp, updatedAt = at))
            items.upsertAll(target.map { it.copy(deletedAt = stamp, updatedAt = at) })
            drinks.setLinked(linked, stamp, at)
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
