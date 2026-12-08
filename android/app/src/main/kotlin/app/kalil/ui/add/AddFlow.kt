package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import app.kalil.core.food.MealTray
import app.kalil.core.food.roundKcal
import app.kalil.core.model.MealSlot
import app.kalil.data.journal.ChangeJournalRepository
import app.kalil.data.journal.DayClosedException
import app.kalil.data.journal.RevertResult
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.food.UndoEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 011 T609 (ux §13.4): the tray's last change — line 2, with „בטל“ (and „שמור לאוכל שלי“ after quick calories). */
sealed interface TrayChange {
    val groupId: String?

    /** [name] is filled from the live items of [entryIds] (an undone add simply has none). */
    data class Added(
        override val groupId: String?,
        val entryIds: List<String>,
        val quickKcal: Double? = null,
        val name: String = "",
    ) : TrayChange

    /** [slot]: the meal it was removed from (F1-23: line 2 belongs to that meal's tray). */
    data class Removed(override val groupId: String?, val name: String, val slot: MealSlot? = null) : TrayChange
}

/** What the tray shows: the flow's live items, its line, the "+" ×N marks, line 2 and the meal's whole total. */
data class TrayUi(
    val items: List<MealTray.Item> = emptyList(),
    val summary: MealTray.Summary? = null,
    val times: Map<String, Int> = emptyMap(),
    val last: TrayChange? = null,
    val slot: MealSlot? = null,
    val mealKcal: Int? = null,
    /** 012 T630 (FR-W62): bumped by each scan the flow logged; > 0 = „סרוק עוד“ leads the tray for 10 s. */
    val scan: Int = 0,
)

/**
 * 011 T609 (FR-H30…H33, A-28): the add flow's memory. Every add is saved when it happens (its own journaled group);
 * the flow keeps which entries it added (and from which row) in the [handle], so the tray rebuilds from the database
 * after a process death. A tray ✕ is a journaled delete; line 2's „בטל“ reverts that change's group.
 * F1-23 (ux §13.1): the tray speaks for the meal picked now ([slot]) — a meal changed mid-flow re-scopes it; what the
 * flow added to another meal stays saved and shows again when that meal is picked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddFlow(
    private val handle: SavedStateHandle,
    private val food: FoodRepository,
    private val journal: ChangeJournalRepository,
    private val scope: CoroutineScope,
    slot: Flow<MealSlot?> = flowOf(null),
    /** The flow's day (yyyy-MM-dd); null = today. */
    private val day: String? = null,
) {
    private val adds = MutableStateFlow(MealTray.decode(handle.get<ArrayList<String>>(ADDS)))
    private val last = MutableStateFlow<TrayChange?>(null)

    /** 012 T630 (FR-W62): how many scans this flow logged (the tray's „סרוק עוד“ follows each). */
    private val scans = MutableStateFlow(0)

    private val all: Flow<List<EntryWithItems>> = adds.flatMapLatest { list ->
        val ids = list.map { it.entryId }.distinct()
        if (ids.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(ids.map { food.observe(it) }) { rows ->
                rows.filterNotNull().filter { it.entry.deletedAt == null && it.items.isNotEmpty() }
            }
        }
    }.catch { emit(emptyList()) } // the tray only shows what was saved: a failed read hides it, never breaks logging

    /** The flow's live entries split by the meal picked now: (that meal's, the other meals' ids). */
    private val scoped = combine(all, slot) { live, s ->
        val (here, there) = live.partition { s == null || it.entry.mealSlot == s }
        Triple(s, here, there.map { it.entry.id }.toSet())
    }
    private val entries: Flow<List<EntryWithItems>> = scoped.map { it.second }

    /** The meal's whole total on its day („בצהריים עכשיו 650“), from the flow's latest live entry. */
    private val meal: Flow<Pair<MealSlot?, Int?>> = entries.flatMapLatest { live ->
        val head = live.lastOrNull()?.entry ?: return@flatMapLatest flowOf(null to null)
        food.observeDay(head.logicalDay).map { day ->
            head.mealSlot to day.filter { it.entry.mealSlot == head.mealSlot && it.counts }
                .sumOf { it.kcal }.roundKcal()
        }
    }.catch { emit(null to null) }

    val tray: StateFlow<TrayUi> = combine(scoped, adds, last, meal, scans) { (s, live, elsewhere), a, l, m, scan ->
        val items = live.map { e ->
            MealTray.Item(e.entry.id, e.items.joinToString(", ") { it.name }, e.kcal, e.items.singleOrNull()?.id)
        }
        TrayUi(
            items,
            MealTray.summary(items),
            MealTray.times(a, items.map { it.entryId }.toSet()),
            when (l) {
                // F1-23: a change of another meal waits for that meal's tray
                is TrayChange.Added -> l.takeIf { l.entryIds.none { it in elsewhere } }?.copy(
                    name = items.filter { it.entryId in l.entryIds }.joinToString(", ") { it.name },
                )
                is TrayChange.Removed -> l.takeIf { s == null || l.slot == null || l.slot == s }
                null -> null
            },
            m.first,
            m.second,
            scan,
        )
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_MS), TrayUi())

    /** A log of the row [key] wrote [outcome]: the tray takes it (an already-saved id is not counted twice). */
    fun added(key: String, outcome: Any?, quickKcal: Double? = null) {
        val ids = when (outcome) {
            is LogOutcome.Logged -> listOf(outcome.entryId)
            is UndoEvent.Copied -> outcome.newIds
            else -> emptyList()
        }
        if (ids.isEmpty()) return
        val group = (outcome as? LogOutcome.Logged)?.undo?.groupId ?: (outcome as? UndoEvent)?.groupId
        remember(adds.value + ids.map { MealTray.Add(key, it) })
        last.value = TrayChange.Added(group, ids, quickKcal)
    }

    /**
     * F1-57 (BUG-091, review R1): a step this flow opened (a method, My foods, manual entry) — only its logs are the
     * flow's. Kept while the flow is on the back stack (the Claude app's round trip resumes Add food before the review
     * logs); once the flow leaves it (a pop, „סיום“, a tab switch that saves it away) it ends — review 3 RX1: told by
     * KalilApp's one back-stack watch ([AddFlowSteps]), which a recreated activity sets up again on its new controller.
     */
    @Volatile private var stepAt: Int? = null

    private val stepOpen get() = stepAt == AddFlowSteps.now

    fun stepOpened() {
        stepAt = AddFlowSteps.now
    }

    fun stepsClosed() {
        stepAt = null
    }

    /**
     * F1-13: a log saved on a step of the flow (manual, barcode, My foods, the label, review); never one twice.
     * F1-57: only while a step of this flow is open, and only on the flow's day — a meal logged on another tab (home's
     * chip, a snap) is not the flow's. The meal is not compared: a step's own picker may move it, and the tray shows
     * each meal's adds when that meal is picked (F1-23).
     */
    fun fromStep(event: UndoEvent.Logged) {
        if (!stepOpen || adds.value.any { it.entryId == event.entryId }) return
        scope.launch {
            val entry = runCatching { food.get(event.entryId)?.entry }.getOrNull() ?: return@launch
            if (entry.logicalDay != (day ?: food.today())) return@launch
            if (adds.value.none { it.entryId == event.entryId }) {
                added(STEP_KEY, LogOutcome.Logged(event))
                if (entry.source == app.kalil.core.model.FoodSource.BARCODE) scans.update { it + 1 } // FR-W62
            }
        }
    }

    /** 012 T630 (FR-W63, A-11): every entry the flow added — Food tints them for 2 s after „סיום“. */
    fun addedIds(): Set<String> = adds.value.mapTo(LinkedHashSet()) { it.entryId }

    /** Tray ✕: a journaled delete; line 2 becomes „הוסר: <name> · בטל“. */
    fun remove(entryId: String) = scope.launch {
        val name = tray.value.items.firstOrNull { it.entryId == entryId }?.name ?: return@launch
        val slot = food.get(entryId)?.entry?.mealSlot
        val deleted = food.softDeleteMany(listOf(entryId)) ?: return@launch
        last.value = TrayChange.Removed(deleted.groupId, name, slot)
    }

    private val undoing = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Line 2's „בטל“: that change's group is reverted (an add goes, a removed item comes back). F1-37 (H2-8): line 2
     * stays until the revert is done (a double tap reverts once) — on a day closed since, the revert asks „לפתוח
     * ולהוסיף?“ and line 2 goes only once „פתח והוסף“ ran it; a „ביטול“ keeps it.
     * BUG-179: an add edited since (the tray's editor) can't revert its group — its entries are deleted instead (a
     * journaled delete, itself revertible), so „בטל“ never silently does nothing.
     */
    fun undoLast() = scope.launch {
        val change = last.value ?: return@launch
        val group = change.groupId ?: return@launch last.update { if (it == change) null else it }
        if (!undoing.compareAndSet(false, true)) return@launch
        val undo: suspend () -> Unit = {
            val result = journal.revert(group)
            if (result !is RevertResult.Reverted && change is TrayChange.Added) food.softDeleteMany(change.entryIds)
            last.update { if (it == change) null else it }
        }
        try {
            undo()
        } catch (e: DayClosedException) {
            food.changes.dayLockAsks.instead(e, undo)
            throw e
        } finally {
            undoing.set(false)
        }
    }

    fun clearLast() {
        last.value = null
    }

    private fun remember(list: List<MealTray.Add>) {
        adds.value = list
        handle[ADDS] = MealTray.encode(list)
    }

    private companion object {
        const val ADDS = "add_flow_adds"

        /** The ×N key of a step's log: no list row carries it, so no row gets a mark for it. */
        const val STEP_KEY = "step"
        const val STOP_MS = 5_000L
    }
}

/**
 * Review 3 RX1 (BUG-104): when the Add food flow left the back stack. KalilApp's one OnDestinationChangedListener
 * (on whichever controller the activity has now) calls [left] once the Add food entry it saw is gone; a step opened
 * before that is no longer the flow's ([AddFlow.stepOpened]). Process-wide, so an activity recreate keeps it.
 */
object AddFlowSteps {
    private val leaves = java.util.concurrent.atomic.AtomicInteger()

    val now: Int get() = leaves.get()

    fun left() {
        leaves.incrementAndGet()
    }
}
