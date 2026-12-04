package app.kalil.ui.closeday

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.Size
import app.kalil.core.day.SizeChip
import app.kalil.core.food.CopyPlan
import app.kalil.core.model.MealSlot
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.EstimateRequest
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.day.CloseDayData
import app.kalil.day.CloseDaySource
import app.kalil.day.KnownOption
import app.kalil.day.PendingItem
import app.kalil.food.DayChange
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** What the close-day sheet shows (FR-E03): the day's reading, and the fasted confirm row (A-5) while open. */
data class CloseDayUiState(
    val loading: Boolean = true,
    val data: CloseDayData? = null,
    val confirmFasted: Boolean = false,
) {
    val state: DayStateKind? get() = data?.reading?.state
}

/** An action the sheet wrote; its snackbar says [what] (slot, size) and offers Undo of [event] (FR-E06, P9). */
data class SheetUndo(
    val event: UndoEvent,
    val what: SheetAction,
    val slot: MealSlot? = null,
    val size: Size? = null,
)

enum class SheetAction { LOGGED, SKIPPED, DELETED, MOVED, REOPENED }

/**
 * 008 FR-E03…E09, FR-E12, FR-E26, FR-E33 (D-70): one sheet, one view model, parameter = the logical day. Every row
 * action writes at once through the one writer of its kind and offers Undo; closing the day dismisses the sheet and
 * hands its Undo to Today (the app-wide bus).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CloseDayViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val source: CloseDaySource,
        private val food: FoodRepository,
        private val days: DayStatusRepository,
        private val library: LibraryRepository,
        private val undoEvents: UndoEvents,
    ) : ViewModel() {
        private val day = MutableStateFlow(handle.get<String>(KEY_DAY))
        private val confirm = MutableStateFlow(handle.get<Boolean>(KEY_CONFIRM) == true)

        val state: StateFlow<CloseDayUiState> = combine(
            day.filterNotNull().flatMapLatest { d -> source.observe(d).map { d to it } },
            confirm,
        ) { (d, data), c -> CloseDayUiState(false, data.takeIf { it.day == d }, c) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, CloseDayUiState())

        private val undos = MutableSharedFlow<SheetUndo>(extraBufferCapacity = 4)

        /** The sheet's own snackbar (row actions). */
        val undo: SharedFlow<SheetUndo> = undos.asSharedFlow()

        private val closes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** The day was closed (complete, partial, fasted): the sheet goes; Today shows the Undo. */
        val closed: SharedFlow<Unit> = closes.asSharedFlow()

        /** One write at a time: a second tap while the row is still there writes nothing (no double log). */
        private var writing = false

        /** Which day the sheet is for (kept across a process death). */
        fun show(logicalDay: String) {
            if (day.value == logicalDay) return
            handle[KEY_DAY] = logicalDay
            day.value = logicalDay
            setConfirm(false)
        }

        private fun current(): CloseDayData? = state.value.data

        private fun earlier(d: CloseDayData): String? = d.day.takeUnless { d.today }

        private fun write(block: suspend (CloseDayData) -> SheetUndo?) {
            val d = current() ?: return
            if (writing) return
            writing = true
            viewModelScope.launch {
                try {
                    block(d)?.let { undos.emit(it) }
                } finally {
                    writing = false
                }
            }
        }

        /** FR-E07: „כמו אתמול“ copies yesterday's meal; „כמו בדרך כלל“ logs his usual amount. */
        fun known(slot: MealSlot) = write { d ->
            val option = d.open.firstOrNull { it.slot == slot }?.known ?: return@write null
            val event = when (option) {
                is KnownOption.Yesterday ->
                    food.copy(
                        option.entryIds,
                        CopyPlan.Target(LocalDate.parse(d.day), slot, at = source.eatenAt(d.day, slot)),
                    )
                is KnownOption.Usual ->
                    library.quickLog(option.foodId, slot, day = earlier(d), eatenAt = source.eatenAt(d.day, slot))
                        ?.let { (it as? LogOutcome.Logged)?.undo }
            } ?: return@write null
            SheetUndo(event, SheetAction.LOGGED, slot)
        }

        /** FR-E05, FR-E32: a size chip logs an estimate for [slot]; [name] is its item name in the app language. */
        fun size(slot: MealSlot, chip: SizeChip, name: String) = write { d ->
            val out = food.logEstimate(
                EstimateRequest(
                    slot,
                    chip.kcal.toDouble(),
                    name,
                    day = earlier(d),
                    eatenAt = source.eatenAt(d.day, slot),
                ),
            )
            (out as? LogOutcome.Logged)?.let { SheetUndo(it.undo, SheetAction.LOGGED, slot, chip.size) }
        }

        /** FR-E08: „לא אכלתי“. */
        fun skip(slot: MealSlot) = write { d ->
            val event = days.oneChange {
                UndoEvent.DayChanged(d.day, days.skip(d.day, setOf(slot)), DayChange.SKIPPED, setOf(slot))
            }
            SheetUndo(event, SheetAction.SKIPPED, slot)
        }

        /** FR-E33: a size on a pending photo turns that entry into the estimate (its own time and photo kept). */
        fun pendingSize(item: PendingItem, chip: SizeChip, name: String) = write {
            food.estimatePending(item.entryId, chip.kcal.toDouble(), name)
                ?.let { SheetUndo(it, SheetAction.LOGGED, item.slot, chip.size) }
        }

        /** FR-E26 ⋮: move the photo to another meal (same day). */
        fun move(item: PendingItem, slot: MealSlot) = write { d ->
            food.move(listOf(item.entryId), CopyPlan.Target(LocalDate.parse(d.day), slot))
                ?.let { SheetUndo(it, SheetAction.MOVED, slot) }
        }

        /** FR-E26 ⋮: delete the photo's entry (the file stays for Undo, D-40). */
        fun delete(item: PendingItem) = write {
            food.softDeleteMany(listOf(item.entryId))?.let { SheetUndo(it, SheetAction.DELETED, item.slot) }
        }

        /**
         * FR-E09: „סגור את היום“ (nothing open) or „סגור כחלקי“ (something open or pending). T555 R3 (P12, A-5): a day
         * with no entries is never closed COMPLETE (a 0-kcal "complete" day would feed the target) — the tap asks the
         * A-5 „לא אכלתי“ question instead, the only way to save a 0.
         */
        fun close() {
            val d = current() ?: return
            when {
                d.open.isNotEmpty() || d.pending.isNotEmpty() -> closeAs(DayStateKind.PARTIAL)
                d.hasEntries -> closeAs(DayStateKind.COMPLETE)
                else -> askFasted()
            }
        }

        /** A-5: „לא אכלתי היום בכלל“ asks once, inline. */
        fun askFasted() = setConfirm(true)

        fun cancelFasted() = setConfirm(false)

        /** A-5 „כן, לא אכלתי“: every window slot skipped and FASTED (one write); Undo restores the row as it was. */
        fun confirmFasted() = closeAs(DayStateKind.FASTED)

        /** FR-E09 „פתח מחדש“ inside the sheet (a closed day opened from Today's footer or History). */
        fun reopen() = write { d ->
            val event = days.oneChange { UndoEvent.DayChanged(d.day, days.reopen(d.day), DayChange.REOPENED) }
            SheetUndo(event, SheetAction.REOPENED)
        }

        fun undo(event: UndoEvent) {
            viewModelScope.launch { food.undo(event) }
        }

        private fun closeAs(kind: DayStateKind?) {
            kind ?: return
            write { d ->
                // 011 review R3: built inside the change — the bar shows it once the sheet closed, never a snackbar
                // too.
                val event = days.oneChange {
                    val (before, change) = when (kind) {
                        DayStateKind.FASTED -> days.fasted(d.day, d.windowSlots) to DayChange.FASTED
                        DayStateKind.PARTIAL -> days.setState(d.day, kind) to DayChange.PARTIAL
                        DayStateKind.COMPLETE -> days.setState(d.day, kind) to DayChange.CLOSED
                    }
                    UndoEvent.DayChanged(d.day, before, change)
                }
                setConfirm(false)
                undoEvents.emit(event)
                closes.emit(Unit)
                null
            }
        }

        private fun setConfirm(on: Boolean) {
            handle[KEY_CONFIRM] = on
            confirm.value = on
        }

        private companion object {
            const val KEY_DAY = "closeDay.day"
            const val KEY_CONFIRM = "closeDay.confirmFasted"
        }
    }
