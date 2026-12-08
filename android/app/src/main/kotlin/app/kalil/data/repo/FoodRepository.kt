package app.kalil.data.repo

import androidx.room.withTransaction
import app.kalil.core.claude.ClaudeRound
import app.kalil.core.day.DayState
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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
    /** T420b (G12, G13): a Claude drink item's code and volume — it also gets a drinks-diary row, owned by the item. */
    val drink: String? = null,
    val ml: Double? = null,
    /** T420b (G13 "לקשר?"): his hand-logged drink this item is (linked instead of logged twice). */
    val linkWaterId: String? = null,
    /** 006 A-14: Claude's English name — [LibraryWrites.learn] keeps it as an alias (never stored on the item). */
    val nameEn: String? = null,
    /**
     * 007 A-6: picked from a suggestion — [libraryFoodId] is his row (or a promoted bank id): never learned, one
     * `markUsed` with its amount instead (FR-M03: the row is never rewritten by an entry).
     */
    val picked: Boolean = false,
    /** 007 A-5: false = never learned (an unnamed kcal-only item, „קלוריות מהירות“). Not stored. */
    val learn: Boolean = true,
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
        ml = ml?.takeIf { drink != null },
    )
}

/**
 * 012 T629 (A-9): a meal, or some of its items, as a row selection names it — [itemIds] null = the whole meal. Rows
 * and selection are keyed by ids (`food_entry.id`, `food_item.id`), never an index.
 */
data class EntryPart(val entryId: String, val itemIds: Set<String>? = null)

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
    /** T420b (G10): Claude's meal id (never an `ex-` example) — a correction with the same ref updates this meal. */
    val claudeRef: String? = null,
    /** "ייבא שוב": he really ate it twice — still writes the fingerprint. */
    val allowDuplicate: Boolean = false,
    /** Remember every item in the library (FR-005), inside the same transaction. */
    val learn: Boolean = false,
    /** The library food that was re-logged: `useCount + 1` inside the same transaction. */
    val usedFoodId: String? = null,
    /** G23: the amount [usedFoodId] remembers for its next log (servings / grams), in the same transaction. */
    val usedQty: Double? = null,
    val usedGrams: Double? = null,
    /** 007 review R2: [usedFoodId] is restored from the archive in this transaction (a scanned product he logs). */
    val unarchiveUsed: Boolean = false,
    /**
     * 006 A-2: the first log of a bank food makes it his row ([LibraryWrites.promote]) inside this transaction, with
     * [usedQty]/[usedGrams] as its last amount; its delta joins the Undo (an Undo tombstones the row). The items point
     * at
     * [app.kalil.food.BankFoods.promotedId] already.
     */
    val promote: List<Promotion> = emptyList(),
    /**
     * 007 T520 (A-8): "גם לשמור לאוכל שלי" — the one writer saves it in this same transaction (after the clash was
     * answered); its delta joins the log's Undo, and a repeated [entryId] ([LogOutcome.AlreadySaved]) never saves
     * twice. One saved food links the logged item to that row.
     */
    val save: app.kalil.food.OwnerSave? = null,
)

/**
 * 008 FR-E21: a photo kept now, details later. [entryId] is created once by the screen and kept in saved state (a
 * process death while the camera is open logs once); [day] null = now (today), else an earlier logical day.
 */
data class SnapRequest(
    val entryId: String,
    val photoPath: String,
    val slot: MealSlot,
    val day: String? = null,
)

/**
 * 008 FR-E32: „בערך“ — a rough size for a meal. [name] is „ארוחת צהריים · רגילה (בערך)“ in the app language at write
 * time; [day] null = today ([eatenAt]: the window's middle, A-2), else an earlier day (noon back-fill).
 */
data class EstimateRequest(
    val slot: MealSlot,
    val kcal: Double,
    val name: String,
    val day: String? = null,
    val eatenAt: Long? = null,
    val entryId: String = DayClock.newId(),
)

/**
 * 006 A-2, A-16: which bank food to promote, the app's language at that moment (the row's name), and (007 A-6) the
 * amount the row remembers — one promotion per picked bank item.
 */
data class Promotion(
    val bank: app.kalil.core.food.bank.BankFood,
    val hebrew: Boolean,
    val qty: Double? = null,
    val grams: Double? = null,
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

    /**
     * 007 review R7: the requested [LogRequest.save] could not happen (the row to update is gone, its shape changed,
     * or a value failed the check) — the whole transaction rolled back: no entry, no row.
     */
    data class SaveRefused(override val entryId: String) : LogOutcome
}

/** R7: thrown inside the log transaction so it rolls back when its save writes nothing. */
private class SaveRefusedException : RuntimeException()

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

/** T420b (G10): the entries a Claude `ref` matches within 24 h — the live one, or "it was deleted". */
data class ClaudeMatch(val live: EntryWithItems?, val deleted: Boolean)

/** 008 FR-E28: Claude's reviewed items for the pending photo [entryId] (its round [ref], or the one-pending box). */
data class PendingCompletion(
    val entryId: String,
    val slot: MealSlot,
    val items: List<NewItem>,
    val fingerprint: String,
    val ref: String? = null,
    val note: String? = null,
)

/**
 * T420b (G10) Replace: a Claude correction written over the imported meal [entryId], only while it is still
 * [expectedUpdatedAt] (what the review showed). [slot]/[minuteOfDay] null = keep the meal's own; explicit values win
 * (the time on the meal's own day).
 */
data class ClaudeReplace(
    val entryId: String,
    val expectedUpdatedAt: Long,
    val items: List<NewItem>,
    val fingerprint: String,
    val slot: MealSlot? = null,
    val minuteOfDay: Int? = null,
    val note: String? = null,
)

/** What [FoodRepository.replaceClaude] did. */
sealed interface ReplaceOutcome {
    data class Replaced(val undo: UndoEvent.Replaced) : ReplaceOutcome

    /** The meal changed after the review loaded it: nothing written; [latest] is the meal now. */
    data class Changed(val latest: EntryWithItems) : ReplaceOutcome

    /** Deleted meanwhile: nothing written. */
    data object Gone : ReplaceOutcome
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
@Suppress("TooManyFunctions", "LargeClass") // the one write path for food (B4): every food mutation lives here
@Singleton
class FoodRepository
    @Inject
    constructor(
        private val db: KalilDatabase,
        private val clock: DayClock,
        internal val writeClock: WriteClock = WriteClock(clock, WriteClock.databaseHighWater(db)),
        private val fastBreak: FastBreakThreshold = FastBreakThreshold(),
        /** 011 T603: every food write is one journaled change (FR-H40). */
        internal val changes: app.kalil.data.journal.ChangeWriter =
            app.kalil.data.journal.ChangeWriter(db, clock, writeClock),
    ) {
        private val entries = db.foodEntryDao()
        private val items = db.foodItemDao()
        private val library = LibraryWrites(db.libraryFoodDao(), writeClock, clock)
        private val fast = FoodFastStep(db, clock, writeClock)
        private val drinks = FoodDrinkStep(db, clock, writeClock)

        /** 008 FR-E08, A-4: an entry in a skipped slot (or on a FASTED day) clears it in the same transaction. */
        private val days = DayStatusWrites(db.dayStatusDao(), clock, writeClock)

        init {
            // 011 review R2 (A-2, D-54): every revert — the bar, the sheet, the tray, a notification — recomputes the
            // fast from the food in its own transaction, like the forward write.
            changes.onRevert(FAST_HOOK) { area ->
                if (area == app.kalil.core.journal.Area.MED) return@onRevert null
                val threshold = fastBreak.kcal()
                val legacyBefore = fastBreak.legacyBefore()
                val step: suspend () -> Unit = { fast.run(threshold, legacyBefore = legacyBefore) }
                step
            }
        }

        /** The logical day now (yyyy-MM-dd). */
        suspend fun today(): String = clock.today()

        /**
         * T406/T418/T505: yesterday's counted [slot] meal not yet copied today — the one rule behind Today's chip, the
         * reminder's "כמו אתמול" and Add food's repeat row ([app.kalil.notify.yesterdayMealIds]).
         */
        suspend fun yesterdayMeal(slot: MealSlot): List<EntryWithItems> =
            app.kalil.notify.yesterdayMealIds(db, clock, slot).mapNotNull { get(it) }

        /** The day's live entries, each with its live items, from ONE query (B14, SM-F-19: no 0-kcal flash). */
        fun observeDay(day: String): Flow<List<EntryWithItems>> =
            entries.observeDayWithItems(day).map { rows -> rows.map { it.live() } }
                // A read that fails while its collector is already going away (a closed screen, a closed database in
                // a test) ends as that cancellation instead of an uncaught error; a live collector still gets it.
                .catch { e ->
                    currentCoroutineContext().ensureActive()
                    throw e
                }

        /** T416: each day's totals since [since] (yyyy-MM-dd), newest first, from one query. */
        fun observeDayTotals(since: String): Flow<List<app.kalil.core.history.DayTotals>> =
            entries.observeDayTotals(since).map { rows ->
                rows.mapNotNull { r ->
                    runCatching { java.time.LocalDate.parse(r.logicalDay) }.getOrNull()?.let {
                        app.kalil.core.history.DayTotals(
                            it,
                            r.kcal.toInt(),
                            r.meals,
                            r.entries,
                            r.markedComplete,
                            state = r.state?.let { s ->
                                app.kalil.core.day.DayStateKind.entries.firstOrNull { k -> k.name == s }
                            },
                            skipped = app.kalil.core.day.SkippedSlots.decode(r.skippedSlots),
                            pendingPhotos = r.pending,
                            firstAt = r.firstAt,
                        )
                    }
                }
            }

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
        suspend fun log(request: LogRequest): LogOutcome = try {
            write { existingOutcome(request) ?: insert(request) }
        } catch (_: SaveRefusedException) {
            LogOutcome.SaveRefused(request.entryId)
        }

        /**
         * 008 FR-E21 (D-71): the one snap writer — a `PHOTO` entry, `PENDING`, no items, the photo; idempotent by
         * entry id. Undo = soft delete (the file stays, D-40). It counts 0 kcal (FR-E24) but is food for a fast (A-1).
         */
        suspend fun snap(request: SnapRequest): LogOutcome = log(
            LogRequest(
                source = FoodSource.PHOTO,
                items = emptyList(),
                slot = request.slot,
                photoPath = request.photoPath,
                aiStatus = AiStatus.PENDING,
                day = request.day,
                entryId = request.entryId,
            ),
        )

        /**
         * 008 FR-E32, FR-E34 (D-76): one item, P/C/F 0, `source = ESTIMATE`, never learned and never linked to a
         * library row. Counted in totals and in the target maths.
         */
        suspend fun logEstimate(request: EstimateRequest): LogOutcome = log(
            LogRequest(
                source = FoodSource.ESTIMATE,
                items = listOf(estimateItem(request.name, request.kcal)),
                slot = request.slot,
                day = request.day,
                eatenAt = request.eatenAt,
                entryId = request.entryId,
            ),
        )

        /**
         * 008 FR-E33: a size on a pending photo turns *that* entry into the estimate (CONFIRMED, ESTIMATE, the photo
         * and its own time kept). Undo = PENDING again with no items. Null = not a live photo waiting for details.
         */
        suspend fun estimatePending(entryId: String, kcal: Double, name: String): UndoEvent.Logged? = write {
            val current = get(entryId)?.takeIf {
                it.entry.deletedAt == null && DayState.waitingPhoto(it.entry.aiStatus, it.entry.photoPath != null)
            } ?: return@write null
            val before = current.entry
            saveRows(
                before.copy(aiStatus = AiStatus.CONFIRMED, source = FoodSource.ESTIMATE),
                listOf(estimateItem(name, kcal).toEntity(before.id, clock.nowMillis())),
            )
            UndoEvent.Logged(
                before.id,
                SideEffects(
                    aiStatusBefore = before.aiStatus,
                    slotBefore = before.mealSlot,
                    itemIdsBefore = current.items.map { it.id },
                    sourceBefore = before.source,
                ),
            )
        }

        /**
         * 008 FR-E27: the round's refs — each live pending photo in [entryIds] keeps the round ref it has, else gets
         * [newRef]. One write; returns entry id → ref for the photos that are still pending.
         */
        suspend fun roundRefs(entryIds: List<String>, newRef: () -> String): Map<String, String> = write {
            entryIds.distinct().mapNotNull { id -> entries.get(id)?.takeIf { it.isPendingPhoto() } }.associate { e ->
                val ref = e.claudeRef?.takeIf { ClaudeRound.isRound(it) } ?: newRef()
                if (ref !=
                    e.claudeRef
                ) {
                    entries.upsert(e.copy(claudeRef = ref, updatedAt = writeClock.stamp(e.updatedAt)))
                }
                e.id to ref
            }
        }

        /** 008 FR-E28 (A-3): live pending photos by their round ref — matched first, with no 24 h window. */
        suspend fun pendingByRef(): Map<String, EntryWithItems> = entries.pendingWithRef()
            .mapNotNull { e -> e.claudeRef?.let { ref -> get(e.id)?.let { ref to it } } }.toMap()

        /**
         * 008 FR-E28: Confirm on a round photo (or the one-pending checkbox) — Claude's items onto *that* entry:
         * CONFIRMED, CLAUDE, the photo kept, `importedAt` = the write and the block's fingerprint (a later correction
         * with the same ref then follows update-by-ref, A-3). Learns like a new Claude meal; Undo puts the photo back.
         */
        suspend fun completePending(c: PendingCompletion): ConfirmOutcome = write {
            val current = get(c.entryId)?.takeIf { it.entry.deletedAt == null && it.entry.isPendingPhoto() }
                ?: return@write ConfirmOutcome.Gone
            val before = current.entry
            val rows = c.items.map { it.toEntity(before.id, clock.nowMillis()) }
            saveRows(
                before.copy(
                    aiStatus = AiStatus.CONFIRMED,
                    source = FoodSource.CLAUDE,
                    mealSlot = c.slot,
                    claudeRef = c.ref ?: before.claudeRef,
                    claudeFingerprint = c.fingerprint,
                    note = c.note ?: before.note,
                ),
                rows,
            )
            val stamped = entries.get(before.id)!!
            entries.upsert(stamped.copy(importedAt = stamped.updatedAt))
            val deltas = learnAll(rows.zip(c.items).filter { (_, i) -> i.learn && !i.picked })
            ConfirmOutcome.Confirmed(
                UndoEvent.Logged(
                    before.id,
                    SideEffects(
                        fingerprint = c.fingerprint,
                        libraryDeltas = deltas,
                        aiStatusBefore = before.aiStatus,
                        slotBefore = before.mealSlot,
                        itemIdsBefore = current.items.map { it.id },
                        sourceBefore = before.source,
                    ),
                ),
            )
        }

        private fun FoodEntryEntity.isPendingPhoto() =
            deletedAt == null && DayState.waitingPhoto(aiStatus, photoPath != null)

        private fun estimateItem(name: String, kcal: Double) =
            NewItem(name, null, kcal, 0.0, 0.0, 0.0, ItemOrigin.MANUAL, learn = false)

        private suspend fun existingOutcome(request: LogRequest): LogOutcome? {
            if (entries.get(request.entryId) != null) return LogOutcome.AlreadySaved(request.entryId)
            val fp = request.fingerprint?.takeUnless { request.allowDuplicate } ?: return null
            return importedEntry(fp)?.let { LogOutcome.Duplicate(it) }
        }

        /** G9: the live entry imported from this Claude block within the last 24 h, if any. */
        suspend fun importedEntry(fingerprint: String): String? =
            entries.liveByFingerprint(fingerprint, clock.nowMillis() - DUPLICATE_WINDOW)?.id

        /**
         * BUG-180 (R9, A-20): a live meal from the same Claude answer as [entryId] — restoring it would count the meal
         * twice. Any age, as the journal's revert clash check (`ChangeWriter.liveClash`) has none.
         */
        suspend fun liveTwin(entryId: String): String? {
            val fp = entries.get(entryId)?.claudeFingerprint ?: return null
            return entries.liveByFingerprint(fp, Long.MIN_VALUE)?.id?.takeIf { it != entryId }
        }

        private suspend fun insert(request: LogRequest): LogOutcome {
            val s = clock.stamp(request.eatenAt ?: clock.nowMillis())
            val day = request.day
            val minute = LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin)
            val timing = MealTiming.classify(windows(), minute)
            val at = writeClock.stamp()
            // A back-filled meal sits at noon of its own day: never inside tonight's fast (review M1).
            val backfilled = day?.let { backfill(it) }
            val entry = FoodEntryEntity(
                id = request.entryId,
                // Review M4: created now, even when eaten earlier — "edited after logging" checks compare to this.
                createdAt = clock.nowMillis(),
                updatedAt = at,
                loggedAt = backfilled?.epochMillis ?: s.epochMillis,
                tzOffsetMin = backfilled?.offsetMinutes ?: s.tzOffsetMin,
                logicalDay = day ?: s.logicalDay,
                mealSlot = request.slot ?: if (day != null) MealSlot.OTHER else timing.slot,
                source = request.source,
                photoPath = request.photoPath,
                aiStatus = request.aiStatus,
                note = request.note,
                // A back-filled meal isn't "off-schedule now".
                offSchedule = day == null && offSchedule(minute),
                claudeRef = request.claudeRef,
                claudeFingerprint = request.fingerprint,
                importedAt = (request.fingerprint ?: request.claudeRef)?.let { at },
            )
            entries.upsert(entry)
            val dayBefore = days.clearFor(entry.logicalDay, entry.mealSlot)
            // CR-19: plain water in a mixed meal is a drinks-diary row only, never a 0 kcal food item.
            val (foods, water) = request.items.splitWater()
            // A-8: the save first, so one saved food is the row its logged item points at.
            // R7: a save that writes nothing aborts the log too (rolled back) — never "saved" with nothing saved.
            val saved = request.save?.let { library.saveOwner(it, used = true) ?: throw SaveRefusedException() }
            val rows = linkedToSave(foods, saved).map {
                it.toEntity(entry.id, s.epochMillis).copy(updatedAt = at) to it
            }
            items.upsertAll(rows.map { it.first })
            // T420b (G13): Claude drink items also go to the drinks diary, linked to their item.
            val linked = drinks.forItems(entry, rows, ::setDeleted)
            val plain = drinks.plainWater(entry, water)
            val deltas = listOfNotNull(saved) + libraryDeltas(request, rows)
            val fx = SideEffects(
                request.fingerprint,
                deltas,
                drinksBefore = linked.linkedBefore + plain.linkedBefore,
                unlinkedFoodIds = linked.unlinkedFoodIds,
                waterIds = plain.created,
                dayCleared = dayBefore != null,
                dayBefore = dayBefore,
            )
            return LogOutcome.Logged(UndoEvent.Logged(entry.id, fx))
        }

        /** A log's library side: bank promotion (006 A-2), learning (FR-005) and the re-logged food's use (G23). */
        private suspend fun libraryDeltas(
            request: LogRequest,
            rows: List<Pair<FoodItemEntity, NewItem>>,
        ): List<app.kalil.food.LibraryDelta> = buildList {
            request.promote.forEach { add(library.promote(it.bank, it.hebrew, it.qty, it.grams)) }
            if (request.learn) addAll(learnAll(rows.filter { (_, item) -> item.learn && !item.picked }))
            addAll(usePicked(rows.map { it.second }, request.promote))
            request.usedFoodId
                ?.let { library.markUsed(it, request.usedQty, request.usedGrams, request.unarchiveUsed) }
                ?.let(::add)
        }

        /**
         * 007 A-6: each picked item of his own counts one use of its row, with its amount (a promoted one is counted by
         * its promotion).
         */
        private suspend fun usePicked(
            items: List<NewItem>,
            promoted: List<Promotion>,
        ): List<app.kalil.food.LibraryDelta> {
            val promotedIds = promoted.map { app.kalil.food.BankFoods.promotedId(it.bank.id) }.toSet()
            return items.filter { it.picked && it.libraryFoodId != null && it.libraryFoodId !in promotedIds }
                .mapNotNull { i ->
                    val (qty, grams) = if (i.unit ==
                        app.kalil.food.MyFoods.UNIT_SERVING
                    ) {
                        i.qty to null
                    } else {
                        i.qty to i.grams
                    }
                    library.markUsed(checkNotNull(i.libraryFoodId), qty, grams)
                }
        }

        /** 007 A-8: one food saved with its log — its item points at the saved row. */
        private fun linkedToSave(foods: List<NewItem>, saved: app.kalil.food.LibraryDelta?): List<NewItem> {
            val id = saved?.foodId?.takeIf { foods.size == 1 && !saved.written.isMeal } ?: return foods
            return foods.map { it.copy(libraryFoodId = it.libraryFoodId ?: id) }
        }

        /**
         * FR-005 learn of every item, and (006 A-3) the library row each one resolved to written back onto its item, so
         * "usual now" counts it by that row.
         */
        private suspend fun learnAll(rows: List<Pair<FoodItemEntity, NewItem>>): List<app.kalil.food.LibraryDelta> =
            rows.map { (row, item) ->
                library.learn(item).also { d ->
                    if (row.libraryFoodId == null) {
                        items.allForEntry(row.entryId).firstOrNull { it.id == row.id }
                            ?.let { items.upsert(it.copy(libraryFoodId = d.foodId)) }
                    }
                }
            }

        // ---- T420b Claude meals first-class (G9, G10, G13) ----------------------------------------------------------

        /** G10: the meal imported with [ref] within the last 24 h (live), or whether one was deleted. */
        suspend fun claudeMatch(ref: String): ClaudeMatch {
            // 008 A-3: a pending photo is completed by the round path, never offered "Replace".
            val rows = entries.byClaudeRef(ref, clock.nowMillis() - DUPLICATE_WINDOW)
                .filterNot { it.aiStatus in DayState.PHOTO_WAITING }
            val live = rows.firstOrNull { it.deletedAt == null }?.let { get(it.id) }
            return ClaudeMatch(live, deleted = live == null && rows.isNotEmpty())
        }

        /**
         * G10 Replace, in one transaction: the entry keeps its id (and its day; slot/time only when the correction says
         * them), its items become the correction's (their drinks follow, G13), the earlier library learns are reversed
         * and the new items learned, the fingerprint is the new block's, and it counts as "not edited since import".
         * One [UndoEvent.Replaced] puts the meal back exactly.
         */
        suspend fun replaceClaude(r: ClaudeReplace): ReplaceOutcome = write {
            val current = liveGet(r.entryId)
            when {
                current == null -> ReplaceOutcome.Gone
                current.entry.updatedAt != r.expectedUpdatedAt -> ReplaceOutcome.Changed(current)
                else -> ReplaceOutcome.Replaced(replaceRows(current, r))
            }
        }

        private suspend fun replaceRows(current: EntryWithItems, r: ClaudeReplace): UndoEvent.Replaced {
            // CR-05: a correction keeps the drinks it has — it never links his hand-logged ones (no Undo for that).
            // CR-19: plain water stays in the drinks diary, never a 0 kcal food item. CR2-10: a correction of water
            // only changes the meal's water; its food stays as it is.
            val (glasses, foods) = r.items.partition(FoodDrinkStep::isPlainWater)
            if (foods.isEmpty()) return replaceWaterOnly(current, r, glasses)
            val newItems = foods.map { it.copy(linkWaterId = null) }
            // CR-06: learn first, then forget the old names — a name that stays keeps its library row (favorite,
            // archive, last amount); only one that disappears is forgotten.
            val learned = newItems.map { library.learn(it) }
            val forgot = current.items.mapNotNull { library.forget(it.name) }
            val linkIds = learned.map { it.foodId }
            val base = current.entry.copy(
                mealSlot = r.slot ?: current.entry.mealSlot,
                note = r.note ?: current.entry.note, // CR-14
                source = FoodSource.CLAUDE,
                aiStatus = AiStatus.CONFIRMED,
                claudeFingerprint = r.fingerprint,
            )
            val entry = r.minuteOfDay?.let { m ->
                val time = java.time.LocalTime.of(m / MINUTES_PER_HOUR, m % MINUTES_PER_HOUR)
                base.placed(
                    LogicalDay.restamp(
                        java.time.LocalDate.parse(base.logicalDay),
                        time,
                        clock.zone(),
                        clock.dayStartHour(),
                    ),
                )
            } ?: base
            // 006 A-3: each item points at the row it was learned into.
            val rows = newItems.mapIndexed { i, item ->
                val row = item.toEntity(entry.id, clock.nowMillis())
                row.copy(libraryFoodId = row.libraryFoodId ?: linkIds[i]) to item
            }
            saveRows(withOffSchedule(current.entry, entry), rows.map { it.first })
            val saved = checkNotNull(entries.get(entry.id))
            drinks.forItems(saved, rows, ::setDeleted)
            // CR2-01 / CR2-10: the meal's plain water becomes the correction's (tracked on the meal, never twice).
            val water = drinks.replacePlainWater(saved, glasses)
            entries.upsert(saved.copy(importedAt = saved.updatedAt)) // not "edited after import" (G10)
            val fx = SideEffects(
                r.fingerprint,
                learned + forgot,
                drinksBefore = water.linkedBefore,
                waterIds = water.created,
            )
            return UndoEvent.Replaced(current, fx)
        }

        /** CR2-10: a correction that is only water — the meal's water becomes it; its food and moment stay. */
        private suspend fun replaceWaterOnly(
            current: EntryWithItems,
            r: ClaudeReplace,
            glasses: List<NewItem>,
        ): UndoEvent.Replaced {
            val water = drinks.replacePlainWater(current.entry, glasses)
            saveRows(current.entry.copy(claudeFingerprint = r.fingerprint), current.items)
            checkNotNull(entries.get(current.entry.id)).let { entries.upsert(it.copy(importedAt = it.updatedAt)) }
            return UndoEvent.Replaced(
                current,
                SideEffects(r.fingerprint, drinksBefore = water.linkedBefore, waterIds = water.created),
            )
        }

        /** Undo of [replaceClaude]: the meal as it was (items, drinks, fingerprint, import time), library reverted. */
        private suspend fun undoReplaced(event: UndoEvent.Replaced): Boolean {
            val before = event.before
            // A second Undo finds the meal already back (only its stamps differ): nothing to do.
            val now = liveGet(before.entry.id) ?: return false
            val fx = event.sideEffects
            // CR2-10: a correction that changed the meal's water — the new glasses still live = not undone yet.
            val water = fx.waterIds.any { db.waterEntryDao().get(it)?.deletedAt == null } ||
                fx.drinksBefore.any { db.waterEntryDao().get(it.id)?.deletedAt != null }
            if (water) {
                if (!sameMeal(now, before)) putBack(before)
                drinks.undoPlainWater(fx.waterIds, fx.drinksBefore)
            } else if (sameMeal(now, before) || !putBack(before)) {
                return false
            }
            fx.libraryDeltas.asReversed().forEach { library.revert(it) }
            val e = checkNotNull(entries.get(before.entry.id))
            val untouched = !app.kalil.core.claude.ClaudeUpdate.editedAfterImport(
                before.entry.updatedAt,
                before.entry.importedAt,
            )
            if (untouched) entries.upsert(e.copy(importedAt = e.updatedAt))
            return true
        }

        /** The same meal apart from its stamps (updatedAt, importedAt). */
        private fun sameMeal(a: EntryWithItems, b: EntryWithItems): Boolean {
            val entry = { e: EntryWithItems -> e.entry.copy(updatedAt = 0, importedAt = 0) }
            val rows = { e: EntryWithItems -> e.items.map { it.copy(updatedAt = 0) }.toSet() }
            return entry(a) == entry(b) && rows(a) == rows(b)
        }

        /**
         * G13 "כבר רשום בשתייה — לקשר?": his hand-logged drink of the same type closest to [at] within ±30 min that no
         * food item owns yet; null = none.
         */
        suspend fun linkableDrink(drink: String, at: Long): String? {
            val window = app.kalil.core.claude.ClaudeUpdate.DRINK_LINK_WINDOW_MS
            // CR2-01: another meal's plain water is that meal's, never his hand-logged drink.
            val recent = db.waterEntryDao().liveSince(at - window)
                .filter { it.loggedAt <= at + window && it.foodItemId == null && !FoodDrinkStep.isMealWater(it) }
                .map { it.id to app.kalil.core.food.DrinkLogRef(it.drink, it.ml, it.loggedAt) }
            return app.kalil.core.claude.ClaudeUpdate.linkableDrink(recent, drink, at)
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

        /**
         * 007 T521 (A-11): the meal the one meal picker opens with — [given] (the "+" he tapped), else on today the
         * meal window of now, else (outside the windows, or an earlier [day]) OTHER.
         */
        suspend fun preselect(given: MealSlot?, day: String?): MealSlot {
            if (given != null) return given
            val today = day == null || day == clock.today()
            val s = clock.stamp(clock.nowMillis())
            val timing = MealTiming.classify(windows(), LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin))
            // A-11 / F39 E1: between windows the picker says „אחר“ (visible), never a silent off-schedule snack.
            val now = if (timing.offSchedule) MealSlot.OTHER else timing.slot
            return app.kalil.core.food.MealPreselect.of(null, today, now)
        }

        /** CR-11 (G18): noon of [day] in his zone, with that day's own UTC offset (not today's). */
        private fun backfill(day: String): LogicalDay.Stamp {
            val noon = java.time.ZonedDateTime.of(
                java.time.LocalDate.parse(day),
                java.time.LocalTime.of(BACKFILL_HOUR, 0),
                clock.zone(),
            )
            val offset = noon.offset.totalSeconds / SECONDS_PER_MINUTE
            return LogicalDay.Stamp(noon.toInstant().toEpochMilli(), offset, noon.toLocalDate())
        }

        private fun backfillAt(day: String): Long = backfill(day).epochMillis

        /** CR2-09: exactly 12:00 local (by the row's own offset) on its logical day — how [log] places a back-fill. */
        private fun backfilledNoon(e: FoodEntryEntity): Boolean {
            val local = java.time.Instant.ofEpochMilli(e.loggedAt)
                .atOffset(java.time.ZoneOffset.ofTotalSeconds(e.tzOffsetMin * SECONDS_PER_MINUTE))
            return local.toLocalTime() == java.time.LocalTime.of(BACKFILL_HOUR, 0) &&
                local.toLocalDate().toString() == e.logicalDay
        }

        /** CR-19: plain water (0 kcal) in a mixed meal; a block of water alone stays as it is. */
        private fun List<NewItem>.splitWater(): Pair<List<NewItem>, List<NewItem>> {
            val (water, foods) = partition(FoodDrinkStep::isPlainWater)
            return if (foods.isEmpty()) this to emptyList() else foods to water
        }

        /** T407: the unit the library food [foodId] was last logged in ("slice"); null = by weight / never. */
        suspend fun lastUnitOf(foodId: String): String? = items.lastUnit(foodId)

        /** 006 A-27: [lastUnitOf] for many foods in one query. */
        suspend fun lastUnits(foodIds: Collection<String>): Map<String, String> =
            items.lastUnits(foodIds.toList()).associate { it.libraryFoodId to it.unit }

        /** 006 A-3: every live counted item with its entry's times since [since] (usual now; no new table). */
        suspend fun usualRows(since: Long): List<app.kalil.data.dao.UsualRow> = items.usualSince(since)

        /** T464: the named-portion names of the live library food [foodId]; null = no such food (or no id). */
        suspend fun portionNamesOf(foodId: String?): Set<String>? = foodId
            ?.let { db.libraryFoodDao().get(it)?.takeIf { f -> f.deletedAt == null } }
            ?.let { f -> app.kalil.food.MyFoods.portions(f.servingsJson).map { it.name }.toSet() }

        fun observe(entryId: String): Flow<EntryWithItems?> = entries.observeWithItems(entryId).map { it?.live() }

        /** B14: deleted items are hidden (the relation loads every item of the entry). */
        private fun EntryWithItemsRow.live() = EntryWithItems(entry, items.filter { it.deletedAt == null })

        /** Runs [block] in one database transaction (read-check-write without races), as one journaled change (011). */
        suspend fun <R> transaction(block: suspend () -> R): R = changes.change { db.withTransaction { block() } }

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
                    val entry = edited(current.entry, edit).let { e ->
                        e.copy(
                            source = estimateAfterEdit(
                                e.source,
                                current.items.map {
                                    it.id
                                },
                                edit.items.map { it.id },
                            ),
                        )
                    }
                    saveRows(withOffSchedule(current.entry, entry), edit.items)
                    EditOutcome.Saved(UndoEvent.Edited(current))
                }
            }
        }

        /**
         * G21 / SM-F-11 "Keep mine" on a meal deleted while the sheet was open: it comes back with his edit, on its
         * own day (or the day he chose). Its Undo deletes it again. Null = no such meal.
         */
        suspend fun restoreWithEdit(entryId: String, edit: EntryEdit): UndoEvent.Logged? = write {
            if (entries.get(entryId) == null) return@write null
            // CR-04: revived the usual way first, so its drinks-diary drink (G13) comes back with it.
            setDeleted(entryId, deleted = false)
            val revived = checkNotNull(entries.get(entryId))
            saveRows(withOffSchedule(revived, edited(revived, edit)), edit.items)
            UndoEvent.Logged(entryId)
        }

        /**
         * 008 FR-E35: an estimate whose number he changed stays an estimate; one whose item he replaced or added to
         * (another item id set) is a normal manual meal.
         */
        private fun estimateAfterEdit(source: FoodSource, before: List<String>, after: List<String>): FoodSource =
            if (source == FoodSource.ESTIMATE && before.toSet() != after.toSet()) FoodSource.MANUAL else source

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
        suspend fun move(entryIds: List<String>, target: CopyPlan.Target): UndoEvent.Moved? =
            moveParts(entryIds.distinct().map { EntryPart(it) }, target) // T634 PT-4: one writer path for a move

        /**
         * G11 "העבר את הפריט": the item leaves its meal for a new meal at [target]. The only item of a meal moves the
         * whole meal. One Undo puts it back. Null = no such live item, or the day is too far ahead.
         */
        suspend fun moveItem(entryId: String, itemId: String, target: CopyPlan.Target): UndoEvent.Moved? =
            moveParts(listOf(EntryPart(entryId, setOf(itemId))), target)

        /**
         * 012 T629 (FR-W52, A-9): [moveItem] for several items and meals at once — each part's chosen items leave
         * their meal together as ONE new meal at [target] (same moment rules as a move); a part holding every item of
         * its meal moves the meal itself, and so does a part naming no items — even a meal with none yet, a photo
         * waiting for review (T634 PT-4, as [deleteParts]). One transaction, one journal group (its revert re-joins
         * them), one Undo. Null = nothing moved.
         */
        suspend fun moveParts(parts: List<EntryPart>, target: CopyPlan.Target): UndoEvent.Moved? = write {
            val before = mutableListOf<EntryWithItems>()
            val created = mutableListOf<String>()
            parts.distinctBy { it.entryId }.forEach { part ->
                val source = liveGet(part.entryId) ?: return@forEach
                val chosen = part.chosen(source)
                val p = placement(source.entry, target)
                val whole = part.itemIds == null || (chosen.isNotEmpty() && chosen.size == source.items.size)
                if ((chosen.isEmpty() && !whole) || p == null) return@forEach
                before += source
                if (whole) {
                    saveRows(withOffSchedule(source.entry, source.entry.placed(p)), source.items)
                } else {
                    saveRows(source.entry, source.items - chosen.toSet())
                    val split = source.entry.placed(p).copy(
                        id = DayClock.newId(),
                        createdAt = clock.nowMillis(),
                        note = null,
                        claudeRef = null,
                        claudeFingerprint = null,
                        importedAt = null,
                        offSchedule = false,
                    )
                    // T420b: each item keeps its id, so a drink it owns (G13) moves with it and comes back on Undo.
                    saveRows(split, chosen.map { it.copy(entryId = split.id) })
                    created += split.id
                }
            }
            before.takeIf { it.isNotEmpty() }?.let { UndoEvent.Moved(it, createdIds = created) }
        }

        /**
         * 012 T629 (FR-W52, A-9): copies the chosen items of each part ([copy]'s rules: new ids, `copiedFromId`, no
         * Claude ref) to every one of [targets]; a whole part is copied as its meal. [actionId] (Duplicate, CR-02)
         * makes the copies' ids stable, so a second tap writes nothing. One group, one Undo; null = nothing copied.
         */
        suspend fun copyParts(
            parts: List<EntryPart>,
            targets: List<CopyPlan.Target>,
            actionId: String? = null,
        ): UndoEvent.Copied? = write {
            val sources = parts.distinctBy { it.entryId }.mapNotNull { part ->
                liveGet(part.entryId)?.takeIf { it.counts }?.let { e -> e.copy(items = part.chosen(e)) to e }
            }.filter { (chosen, _) -> chosen.items.isNotEmpty() }
            val newIds = targets.distinct().flatMap { target ->
                sources.mapNotNull { (chosen, whole) ->
                    val partial = chosen.items.size != whole.items.size
                    val once = actionId?.let { a -> onceId(a, "${target.day}:${chosen.items.joinToString { it.id }}") }
                    if (once != null && entries.get(once) != null) return@mapNotNull null
                    placement(chosen.entry, target)?.let { p ->
                        copyRows(chosen, p, once ?: DayClock.newId(), partial = partial) { item ->
                            once?.let { onceId(it, item) } ?: DayClock.newId()
                        }
                    }
                }
            }
            newIds.takeIf { it.isNotEmpty() }?.let { UndoEvent.Copied(it) }
        }

        /**
         * 012 T629 (FR-W52, A-9): deletes the chosen items of each part — the item-remove path of the edit sheet
         * ([saveRows] without them; a linked drink goes with its item, G13) — and a part holding every item of its
         * meal deletes the meal ([softDeleteMany]'s way, so the last item of a meal deletes the meal). One group, one
         * Undo; null = nothing deleted.
         */
        suspend fun deleteParts(parts: List<EntryPart>): UndoEvent? = write {
            val wholes = mutableListOf<String>()
            val trimmed = mutableListOf<EntryWithItems>()
            parts.distinctBy { it.entryId }.forEach { part ->
                val e = liveGet(part.entryId) ?: return@forEach
                val chosen = part.chosen(e)
                when {
                    part.itemIds == null || chosen.size == e.items.size -> {
                        setDeleted(e.entry.id, deleted = true)
                        wholes += e.entry.id
                    }
                    chosen.isNotEmpty() -> {
                        saveRows(e.entry, e.items - chosen.toSet())
                        trimmed += e
                    }
                }
            }
            when {
                trimmed.isEmpty() -> wholes.takeIf { it.isNotEmpty() }?.let { UndoEvent.DeletedMany(it) }
                wholes.isEmpty() && trimmed.size == 1 -> UndoEvent.Edited(trimmed.single())
                // Only the journal revert undoes a mix; this legacy shape puts the trimmed meals back.
                else -> UndoEvent.Moved(trimmed)
            }
        }

        /** The items of [e] this part names (every live item when it names none). */
        private fun EntryPart.chosen(e: EntryWithItems): List<FoodItemEntity> =
            itemIds?.let { ids -> e.items.filter { it.id in ids } } ?: e.items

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

        /**
         * T418 "כמו אתמול" from a notification (B7, NEW-13): [copy], but once per [actionId] — each copy's id comes
         * from the action id and its source, so a second tap or a redelivered broadcast writes nothing (even after an
         * Undo). Null = nothing copied now.
         */
        suspend fun copyOnce(actionId: String, entryIds: List<String>, target: CopyPlan.Target): UndoEvent.Copied? =
            write {
                val sources = entryIds.distinct().mapNotNull { liveGet(it) }.filter { it.counts }
                val newIds = sources.mapNotNull { e ->
                    val id = onceId(actionId, e.entry.id)
                    if (entries.get(id) != null) return@mapNotNull null // already copied by this firing
                    placement(e.entry, target)?.let { p -> copyRows(e, p, id) { onceId(actionId, it) } }
                }
                newIds.takeIf { it.isNotEmpty() }?.let { UndoEvent.Copied(it) }
            }

        private suspend fun copyRows(
            e: EntryWithItems,
            p: CopyPlan.Placement,
            id: String = DayClock.newId(),
            /** 012 T629: only some of the meal's items — only their own drinks are copied. */
            partial: Boolean = false,
            itemId: (String) -> String = { DayClock.newId() },
        ): String {
            val now = clock.nowMillis()
            val copy = e.entry.placed(p).copy(
                id = id,
                createdAt = now,
                copiedFromId = e.entry.id,
                claudeRef = null,
                claudeFingerprint = null,
                importedAt = null,
                offSchedule = false,
            )
            val ids = e.items.associate { it.id to itemId(it.id) }
            saveRows(copy, e.items.map { it.copy(id = ids.getValue(it.id), entryId = copy.id, createdAt = now) })
            // T420b (T414 follow-up): a copied latte is a copied drink too
            drinks.copyFor(e.entry.id, copy, ids, partial)
            return copy.id
        }

        /** T418: a stable id per (notification firing, source row). */
        private fun onceId(actionId: String, sourceId: String): String =
            java.util.UUID.nameUUIDFromBytes("copy-action:$actionId:$sourceId".toByteArray()).toString()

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
            // 007 A-6/A-18: a swapped item is his food — one use, never a learn
            val pairs = rows.zip(newItems)
            val deltas = learnAll(pairs.filter { (_, i) -> i.learn && !i.picked }) + usePicked(newItems, emptyList())
            val fx = SideEffects(
                libraryDeltas = deltas,
                aiStatusBefore = before.aiStatus,
                slotBefore = before.mealSlot,
                itemIdsBefore = current.items.map { it.id },
            )
            return UndoEvent.Logged(before.id, fx)
        }

        /** 011 A-10: a notification's Undo of [rowIds] in [table]; returns the ids left for the old inverse. */
        suspend fun revertWrites(table: String, rowIds: List<String>, soleRow: Boolean = false): List<String> =
            changes.revertWrites(table, rowIds, soleRow)

        /**
         * G20 Undo = the inverse, in one transaction, every row stamped by the WriteClock (never the old updatedAt):
         * a new log is deleted (its fingerprint stops counting, so a re-import is new), a Review Confirm goes back to
         * the proposal, library deltas are reverted, and the fast is recomputed (a fast that meal broke reopens,
         * SM-T-02). Idempotent: a second Undo of the same event changes nothing. False = not a food event / gone.
         */
        suspend fun undo(event: UndoEvent): Boolean {
            // 011 T603: an event that knows its change group reverts exactly that group; the per-event inverse below
            // stays for an event built outside a change, or a group pruned/changed since (removed at T605).
            // F1-03 (H1-3): a group the journal refuses (edited since, a clash) is never forced through the old path.
            val group = event.groupId ?: return legacyUndo(event)
            return when (revertGroup(group)) {
                is app.kalil.data.journal.RevertResult.Reverted -> true
                is app.kalil.data.journal.RevertResult.Changed -> false
                app.kalil.data.journal.RevertResult.Missing -> legacyUndo(event)
            }
        }

        private suspend fun legacyUndo(event: UndoEvent): Boolean = when (event) {
            is UndoEvent.Logged -> write { undoLogged(event) }
            is UndoEvent.Deleted -> restore(event.entryId)
            is UndoEvent.Edited -> write { putBack(event.before) }
            is UndoEvent.Moved -> write {
                val removed = event.createdIds.map { deleteLive(it) }
                (removed + event.before.map { putBack(it) }).any { it }
            }
            is UndoEvent.Copied -> write { event.newIds.map { deleteLive(it) }.any { it } }
            is UndoEvent.Replaced -> write { undoReplaced(event) }
            is UndoEvent.DeletedMany -> restoreMany(event.entryIds)
            is UndoEvent.WaterLogged -> deleteDrink(event.entryId) != null
            is UndoEvent.WaterDeleted -> restoreDrink(event.entryId)
            is UndoEvent.DrinkEdited -> write { drinks.undoEdit(event, ::setDeleted, ::putBack) }
            is UndoEvent.DayChanged -> write {
                days.restore(event.day, event.before)
                true
            }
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
            val placedAt = request.day?.let { backfillAt(it) } ?: clock.nowMillis()
            return write { drinks.log(request, placedAt, ::slotAt) }
        }

        /** T414c: edits a drink (type, ml, time); the linked food follows (G13). Null = no such live drink. */
        suspend fun editDrink(waterId: String, edit: DrinkEdit): UndoEvent.DrinkEdited? {
            require(edit.ml in 1..WaterRepository.MAX_ML_PER_ENTRY) { "ml out of range: ${edit.ml}" }
            return write {
                val row = drinks.get(waterId)?.takeIf { it.deletedAt == null }
                if (row?.foodItemId != null) {
                    editItemDrink(row, edit)
                } else {
                    drinks.edit(waterId, edit, ::slotAt, ::setDeleted, ::get)
                }
            }
        }

        /**
         * T420b (G13): a drink a Claude item owns, edited in the drinks diary — its item follows the new volume (same
         * ratio, Claude's values, never catalog kcal); type and time are the drink's own. Undo puts both back.
         */
        private suspend fun editItemDrink(
            row: app.kalil.data.entity.WaterEntryEntity,
            edit: DrinkEdit,
        ): UndoEvent.DrinkEdited? {
            val food = row.foodEntryId?.let { liveGet(it) } ?: return null
            val item = food.items.firstOrNull { it.id == row.foodItemId } ?: return null
            val scaled = with(FoodDrinkStep) { item.rescaled(row.ml, edit.ml, item.updatedAt) }
            saveRows(food.entry, food.items.map { if (it.id == item.id) scaled else it })
            drinks.retag(row.id, edit)
            return UndoEvent.DrinkEdited(row, food)
        }

        /**
         * T414b/c (G13): deletes a drink and its linked food together (one tombstone stamp). Idempotent; null = no
         * such live drink. Its Undo is [restoreDrink].
         */
        suspend fun deleteDrink(waterId: String): UndoEvent.WaterDeleted? = write {
            val row = drinks.get(waterId)?.takeIf { it.deletedAt == null }
            val food = row?.foodEntryId?.takeIf { entries.get(it)?.deletedAt == null }
            val owner = food?.let { liveGet(it) }
            val done = when {
                row == null -> false
                // T420b (G13): a Claude item's drink takes only its item; the rest of the meal stays.
                row.foodItemId != null && owner != null && owner.items.any { it.id != row.foodItemId } -> {
                    saveRows(owner.entry, owner.items.filter { it.id != row.foodItemId })
                    true
                }
                // CR2-01 / CR2-05: a meal's plain water, or a drink whose own item is gone, goes on its own.
                row.foodItemId == null && drinks.deleteAlone(row, owner) -> true
                // CR-01: a drinks-diary drink whose food has other items too takes only its own item.
                row.foodItemId == null && owner != null && drinks.deleteOwn(row, owner) -> true
                food != null -> setDeleted(food, deleted = true)
                else -> drinks.setAlone(waterId, deleted = true)
            }
            UndoEvent.WaterDeleted(waterId).takeIf { done }
        }

        /** Undo of [deleteDrink]: the drink and its linked food come back together. False = nothing to restore. */
        suspend fun restoreDrink(waterId: String): Boolean = write {
            val row = drinks.get(waterId)?.takeIf { it.deletedAt != null } ?: return@write false
            val food = drinks.foodFirst(row, ::setDeleted) // CR2-06
            // T420b: the item that owns it; CR-01: a drinks-diary drink's own item (tombstoned with it).
            val item = food?.takeIf { it.deletedAt == null }?.let { f ->
                items.allForEntry(f.id).firstOrNull {
                    it.deletedAt == row.deletedAt && (row.foodItemId?.let { id -> it.id == id } ?: (it.ml != null))
                }
            }
            when {
                food != null && food.deletedAt == row.deletedAt -> setDeleted(food.id, deleted = false)
                // The item it took along comes back with it (the meal's other items never left).
                food != null && item != null -> {
                    saveRows(food, items.forEntry(food.id) + item.copy(deletedAt = null))
                    if (row.foodItemId == null) drinks.setAlone(waterId, deleted = false)
                    true
                }
                else -> drinks.setAlone(waterId, deleted = false)
            }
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
                // T420b (G13): his linked drinks go back to how they were first, so the delete doesn't take them.
                drinks.unlink(fx.drinksBefore, fx.unlinkedFoodIds, ::setDeleted)
                // CR-19: its water goes too. CR3-07: water tracked on the meal (CR2-01) goes with the meal's own
                // stamp in [setDeleted], so restoring the meal later brings it back; only untracked rows go alone.
                fx.waterIds.filter { drinks.get(it)?.foodEntryId != entry.id }
                    .forEach { drinks.setAlone(it, deleted = true) }
                setDeleted(entry.id, deleted = true)
                // FR-E08 (F41_E5): the skip (or FASTED) this log cleared comes back with its Undo.
                if (fx.dayCleared) days.restore(entry.logicalDay, fx.dayBefore)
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
            saveRows(
                entry.copy(
                    aiStatus = before,
                    mealSlot = fx.slotBefore ?: entry.mealSlot,
                    source = fx.sourceBefore ?: entry.source,
                    // 008 FR-E28: a completed round photo is pending again — not an import any more.
                    claudeFingerprint = if (fx.fingerprint != null) null else entry.claudeFingerprint,
                    importedAt = if (fx.fingerprint != null) null else entry.importedAt,
                ),
                revived,
            )
        }

        private suspend fun withOffSchedule(before: FoodEntryEntity, after: FoodEntryEntity): FoodEntryEntity {
            if (before.mealSlot == after.mealSlot && before.loggedAt == after.loggedAt) return after
            val minute = LogicalDay.minuteOfDay(after.loggedAt, after.tzOffsetMin)
            // A back-filled meal (exactly noon of its own day, as [log] places it) is never off-schedule.
            // CR2-09: read as local 12:00 on its day with its own stored offset, so a back-fill written before CR-11
            // (today's offset across a clock change) is still recognised.
            val backfilled = backfilledNoon(after)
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
            val live = sized(newItems, before).map { it.copy(entryId = entry.id, updatedAt = at) }
            items.upsertAll(live)
            drinks.sync(entry, live, at) // T420b (G13): each drink follows its item (lives, dies, ml)
            if (old != null && old.loggedAt != entry.loggedAt) drinks.follow(entry, at) // G13: a moved drink's food
        }

        /** T420b (T414 follow-up): an item whose amount changed takes its drink's ml along (unless set explicitly). */
        private fun sized(newItems: List<FoodItemEntity>, before: List<FoodItemEntity>): List<FoodItemEntity> {
            val prev = before.associateBy { it.id }
            return newItems.map { n ->
                val p = prev[n.id]
                if (p == null || n.ml == null || n.ml != p.ml) {
                    n
                } else {
                    n.copy(
                        ml = app.kalil.core.claude.ClaudeUpdate.scaledMl(p.ml, p.qty, p.grams, n.unit, n.qty, n.grams),
                    )
                }
            }
        }

        /** Soft delete (recoverable for 30 days). Returns false when the entry does not exist. */
        suspend fun softDelete(entryId: String): Boolean = write { setDeleted(entryId, deleted = true) }

        /**
         * 011 review R3: [softDelete] with its Undo event built inside the change, so it carries the group — the bar
         * offers it (no snackbar beside it) and its Undo is the journal revert. Null = nothing was deleted.
         */
        suspend fun deleteWithUndo(entryId: String): UndoEvent.Deleted? = write {
            UndoEvent.Deleted(entryId).takeIf { setDeleted(entryId, deleted = true) }
        }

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
            return changes.change {
                withContext(NonCancellable) {
                    db.withTransaction { block().also { fast.run(threshold, legacyBefore = legacyBefore) } }
                }
            }
        }

        /**
         * 011 T603 (FR-H41): reverses a change group — Undo on the bar, the sheet's „בטל“, a redo (a revert of a
         * revert) — and recomputes the fast from the food in the same transaction (D-54, the hook above).
         */
        suspend fun revertGroup(groupId: String): app.kalil.data.journal.RevertResult = changes.revert(groupId)

        companion object {
            /** G9: the same Claude block within this window is a duplicate. */
            const val DUPLICATE_WINDOW = 24L * 60 * 60_000
            private const val FAST_HOOK = "fast"
            private const val BACKFILL_HOUR = 12
            private const val MINUTES_PER_HOUR = 60
            private const val SECONDS_PER_MINUTE = 60
        }
    }
