package app.kalil.food

import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What a food write did besides the entry itself (G20: `sideEffects` is data), captured inside the write transaction
 * (B4) so its Undo can reverse every part. The fast is not snapshotted: it is derived from the food, and the Undo
 * transaction recomputes it (a broken fast reopens, SM-T-02).
 */
data class SideEffects(
    /** The Claude block's fingerprint written on the row (G9); null for other sources. */
    val fingerprint: String? = null,
    /** Library learn / use-count changes, reverted newest first. */
    val libraryDeltas: List<LibraryDelta> = emptyList(),
    /** Review Confirm of an existing proposal: its status before (PROPOSED/FAILED); null = a new entry. */
    val aiStatusBefore: app.kalil.core.model.AiStatus? = null,
    /** Review Confirm: the proposal's slot and its item rows (tombstoned by Confirm, revived by Undo). */
    val slotBefore: app.kalil.core.model.MealSlot? = null,
    val itemIdsBefore: List<String> = emptyList(),
    /** 008 FR-E33: a size on a pending photo — the entry's source before (PHOTO); Undo puts it back. */
    val sourceBefore: app.kalil.core.model.FoodSource? = null,
    /**
     * T420b (G13 "לקשר?"): his hand-logged drinks as they were before the import linked them to its items — Undo puts
     * them back, and brings back the drinks-diary food each one had ([unlinkedFoodIds]), before deleting the meal.
     */
    val drinksBefore: List<app.kalil.data.entity.WaterEntryEntity> = emptyList(),
    val unlinkedFoodIds: List<String> = emptyList(),
    /** CR-19: the drinks-diary rows a mixed meal's plain water became — Undo of the log removes them too. */
    val waterIds: List<String> = emptyList(),
    /** 008 FR-E08: this log cleared a skip or a FASTED state on its day; Undo puts [dayBefore] back. */
    val dayCleared: Boolean = false,
    val dayBefore: app.kalil.data.entity.DayStatusEntity? = null,
)

/** 008: what a [UndoEvent.DayChanged] did — the snackbar says it. */
enum class DayChange { CLOSED, PARTIAL, FASTED, REOPENED, SKIPPED, UNSKIPPED }

/** Something just happened to an entry that Today offers to undo (snackbar, FR-008). */
sealed interface UndoEvent {
    val entryId: String

    /**
     * 011 T603: the change-journal group this action wrote (set when the event is built inside the change, null for
     * an event built after it); its Undo reverts exactly that group. Not part of equality.
     */
    val groupId: String?

    /** A new entry was logged (or a proposal confirmed, [SideEffects.aiStatusBefore] set). */
    data class Logged(
        override val entryId: String,
        val sideEffects: SideEffects = SideEffects(),
        /**
         * 007 A-16: a quick-calories log (its kcal) — Today's snackbar also offers „שמור לאוכל שלי“. In memory only;
         * the saved food never changes the entry (A-34).
         */
        val quickKcal: Double? = null,
        /** 008 FR-E21: a snapped photo for this meal — „נשמרה תמונה לארוחת צהריים · בטל“. In memory only. */
        val snapSlot: app.kalil.core.model.MealSlot? = null,
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        /** A copy with the snackbar's extras that keeps [groupId] (a data-class copy would lose it). */
        fun with(
            quickKcal: Double? = this.quickKcal,
            snapSlot: app.kalil.core.model.MealSlot? = this.snapSlot,
        ): Logged = copy(quickKcal = quickKcal, snapSlot = snapSlot).also { it.groupId = groupId }
    }

    data class Deleted(override val entryId: String) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set
    }

    /**
     * T402 (G20 inverse model): the edit sheet saved [before]'s meal; Undo writes these values back (stamped now). A
     * Keep mine that brought a deleted meal back is a [Logged] instead (Undo deletes it again).
     */
    data class Edited(val before: app.kalil.data.repo.EntryWithItems) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = before.entry.id
    }

    /**
     * T402: meals moved to another meal/day ([before] = each as it was), or an item split into new meals ([createdIds]:
     * "העבר את הפריט"). One Undo puts the whole batch back.
     */
    data class Moved(
        val before: List<app.kalil.data.repo.EntryWithItems>,
        val createdIds: List<String> = emptyList(),
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = createdIds.firstOrNull() ?: before.first().entry.id
    }

    /**
     * T420b (G10): a Claude correction (same `ref`) replaced the imported meal in place. Undo writes [before] back (its
     * items, their drinks, its fingerprint and import time) and reverts the library changes ([sideEffects]).
     */
    data class Replaced(
        val before: app.kalil.data.repo.EntryWithItems,
        val sideEffects: SideEffects = SideEffects(),
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = before.entry.id
    }

    /**
     * 008 FR-E06, FR-E08, FR-E09: a day's state or skipped meals changed ([change]; [slots] for a skip); Undo writes
     * [before] back (null = the day had no row).
     */
    data class DayChanged(
        val day: String,
        val before: app.kalil.data.entity.DayStatusEntity?,
        val change: DayChange,
        val slots: Set<app.kalil.core.model.MealSlot> = emptySet(),
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = "day:$day"
    }

    /** T402: copies or a duplicate (new ids); one Undo deletes them all. */
    data class Copied(val newIds: List<String>) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = newIds.first()
    }

    /** T402: several meals deleted at once; one Undo restores them all. */
    data class DeletedMany(val entryIds: List<String>) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = entryIds.first()
    }

    /**
     * A drink logged (T062, T414b; [entryId] = its water row) — Undo removes it and its linked food (G13). [ml] and
     * [drink] say what for the snackbar.
     */
    data class WaterLogged(
        override val entryId: String,
        val ml: Int = 0,
        val drink: String = app.kalil.core.food.DrinkCatalog.WATER,
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set
    }

    /** A drink deleted (from the drinks timeline, or with its linked food) — Undo brings both back (G13). */
    data class WaterDeleted(override val entryId: String) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set
    }

    /**
     * T414c: a drink edited (type, amount, time). Undo writes [before] back, deletes the food the edit created
     * ([createdFoodId]) and puts the linked food as it was ([foodBefore]) back (G13, G20).
     */
    data class DrinkEdited(
        val before: app.kalil.data.entity.WaterEntryEntity,
        val foodBefore: app.kalil.data.repo.EntryWithItems? = null,
        val createdFoodId: String? = null,
    ) : UndoEvent {
        override var groupId: String? = app.kalil.data.journal.ChangeWriter.currentGroupId()
            internal set

        override val entryId: String get() = before.id
    }
}

/** App-wide bus from logging/editing screens to Today's snackbar. */
@Singleton
class UndoEvents
    @Inject
    constructor() {
        private val events = MutableSharedFlow<UndoEvent>(replay = 1, extraBufferCapacity = 4)
        val flow: SharedFlow<UndoEvent> = events.asSharedFlow()

        fun emit(event: UndoEvent) {
            synchronized(this) {
                offers.addLast(Offer(event, ++lastToken))
                while (offers.size > RECENT_OFFERS) offers.removeFirst()
            }
            events.tryEmit(event)
        }

        /** A log that wrote something offers its Undo; a repeated save or a duplicate offers none. */
        fun emit(outcome: app.kalil.data.repo.LogOutcome) {
            (outcome as? app.kalil.data.repo.LogOutcome.Logged)?.let { emit(it.undo) }
        }

        /** R3-06: one [emit] = one offer with its own token (the event subtypes stay plain data). */
        private class Offer(val event: UndoEvent, val token: Long)

        private val offers = ArrayDeque<Offer>()
        private var lastToken = 0L
        private var lastShown = 0L

        /**
         * R2-08: true the first time Today shows [event] — its one-time steps (scroll, highlight, check-in) run then
         * only. Kept here, not in the composition: an Undo offered again after a rotation or a return to Today is
         * the same showing. R3-06: a showing is one emit (its token), never data-class equality — a re-confirm after
         * Undo emits an equal event, and it is a new showing.
         */
        fun firstShow(event: UndoEvent): Boolean = synchronized(this) {
            // The replayed instance is the emitted one; an event never emitted here is always a first showing.
            val token = offers.lastOrNull { it.event === event }?.token ?: return@synchronized true
            (token != lastShown).also { lastShown = token }
        }

        /**
         * Today consumed [event] (so it isn't shown again after navigation) — only while it is still the one offered:
         * a newer action's Undo is never dropped (G20).
         */
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        fun consumed(event: UndoEvent) {
            synchronized(this) { if (events.replayCache.lastOrNull() == event) events.resetReplayCache() }
        }

        /** F1-08: a restore replaced the data these Undos were for — none is offered after it. */
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        fun clear() {
            synchronized(this) {
                offers.clear()
                events.resetReplayCache()
            }
        }

        private companion object {
            /** The replay (1) plus the buffer (4): every event a collector can still receive. */
            const val RECENT_OFFERS = 5
        }
    }

/**
 * NEW-10: shows [event]'s snackbar ([show]: true = the owner tapped Undo). The event is consumed only after the
 * snackbar ended — dismissed, timed out or acted on. If Today leaves RESUMED while it shows, [show] is cancelled, the
 * event stays in the replay and is offered again when Today is back.
 */
suspend fun UndoEvents.offer(event: UndoEvent, show: suspend () -> Boolean): Boolean {
    val undo = show() // a cancellation propagates from here: not consumed
    consumed(event)
    return undo
}

/**
 * SM-F-08: a screen takes Undo events only while it is RESUMED, so a hidden or second instance never consumes one
 * (the replay keeps it for the screen the owner sees).
 */
suspend fun kotlinx.coroutines.flow.Flow<UndoEvent>.collectWhileResumed(
    lifecycle: androidx.lifecycle.Lifecycle,
    block: suspend (UndoEvent) -> Unit,
) = lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
    collect { block(it) }
}

/**
 * G20 + SM-F-08: like [collectWhileResumed], but a newer event cancels the block still running for the older one — a
 * new action replaces the shown Undo snackbar (the older action stays done; its Undo is no longer offered).
 */
suspend fun kotlinx.coroutines.flow.Flow<UndoEvent>.collectLatestWhileResumed(
    lifecycle: androidx.lifecycle.Lifecycle,
    block: suspend (UndoEvent) -> Unit,
) = lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
    collectLatest { block(it) }
}
