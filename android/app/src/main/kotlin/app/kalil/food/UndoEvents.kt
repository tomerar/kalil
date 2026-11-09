package app.kalil.food

import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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
)

/** Something just happened to an entry that Today offers to undo (snackbar, FR-008). */
sealed interface UndoEvent {
    val entryId: String

    /** A new entry was logged (or a proposal confirmed, [SideEffects.aiStatusBefore] set). */
    data class Logged(override val entryId: String, val sideEffects: SideEffects = SideEffects()) : UndoEvent

    data class Deleted(override val entryId: String) : UndoEvent

    /** Water added from Today (T062) — undo removes it. */
    data class WaterLogged(override val entryId: String) : UndoEvent

    data class WaterDeleted(override val entryId: String) : UndoEvent
}

/** App-wide bus from logging/editing screens to Today's snackbar. */
@Singleton
class UndoEvents
    @Inject
    constructor() {
        private val events = MutableSharedFlow<UndoEvent>(replay = 1, extraBufferCapacity = 4)
        val flow: SharedFlow<UndoEvent> = events.asSharedFlow()

        fun emit(event: UndoEvent) {
            events.tryEmit(event)
        }

        /** A log that wrote something offers its Undo; a repeated save or a duplicate offers none. */
        fun emit(outcome: app.kalil.data.repo.LogOutcome) {
            (outcome as? app.kalil.data.repo.LogOutcome.Logged)?.let { emit(it.undo) }
        }

        /** Today consumed the event (so it isn't shown again after navigation). */
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        fun consumed() = events.resetReplayCache()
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
