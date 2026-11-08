package app.kalil.food

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Something just happened to an entry that Today offers to undo (snackbar, FR-008). */
sealed interface UndoEvent {
    val entryId: String

    data class Logged(override val entryId: String) : UndoEvent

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

        /** Today consumed the event (so it isn't shown again after navigation). */
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        fun consumed() = events.resetReplayCache()
    }
