package app.kalil.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.roundKcal
import app.kalil.core.habits.FastHistory
import app.kalil.core.habits.WindowSpec
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.today.Energy
import app.kalil.core.today.Greeting
import app.kalil.core.today.NextAction
import app.kalil.core.today.NextSources
import app.kalil.core.today.NoteRef
import app.kalil.core.today.SlotState
import app.kalil.core.today.TodayRules
import app.kalil.data.dao.MealWindowDao
import app.kalil.data.entity.ProfileEntity
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.EntryWithItems
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.ProfileRepository
import app.kalil.data.repo.WaterRepository
import app.kalil.data.repo.WeightRepository
import app.kalil.data.settings.SettingsStore
import app.kalil.day.dayEntry
import app.kalil.day.rowState
import app.kalil.domain.CurrentTarget
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.food.offer
import app.kalil.food.snapPhoto
import app.kalil.ui.components.EntryBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EntryUi(
    val id: String,
    val name: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val photoPath: String?,
    val badge: EntryBadge,
    /** Pending/proposed/failed AI entry → opens the review screen, not the editor. */
    val needsReview: Boolean = false,
    /** "HH:mm" logged (the ring's day timeline — 002 T237). */
    val time: String = "",
    /** T407: a one-item meal's amount as logged ("2 slices · 60 g"); all null = not known / several items. */
    val qty: Double? = null,
    val unit: String? = null,
    val grams: Double? = null,
    /** D4-06 (G11): how many food items the meal holds — delete copy counts items. */
    val itemCount: Int = 1,
    /** 012 T629 (FR-W50): the meal's items when it holds more than one (Food shows one row per item); else empty. */
    val items: List<ItemUi> = emptyList(),
    /** 012 T629 (A-20): what the light label over a multi-item meal's rows names. */
    val group: GroupKind = GroupKind.TIME,
    /** A-20: the My-foods meal's name when [group] is [GroupKind.MEAL]. */
    val groupName: String? = null,
) {
    /** FR-W50: Food shows this meal as item rows (a meal waiting for review stays one row that opens the review). */
    val itemRows: Boolean get() = items.size > 1 && !needsReview

    /** A-9: the ids of the rows Food shows for this meal — its items' ids, or the meal's own id. */
    val rowIds: List<String> get() = if (itemRows) items.map { it.id } else listOf(id)

    /** Every id a row of this meal can be selected by: the meal's and its items' (T634 PT-6, A-9). */
    val knownIds: List<String> get() = listOf(id) + items.map { it.id }
}

/** 012 T629 (FR-W50, A-9): one item row in Food, keyed by `food_item.id`. */
data class ItemUi(
    val id: String,
    val name: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val qty: Double? = null,
    val unit: String? = null,
    val grams: Double? = null,
)

/** 012 T629 (A-20): a multi-item meal's group label — Claude, a copy, a My-foods meal, else the time only. */
enum class GroupKind { CLAUDE, COPIED, MEAL, TIME }

data class MealSectionUi(
    val slot: MealSlot,
    val startMin: Int?,
    val endMin: Int?,
    val state: SlotState,
    val kcal: Int,
    val entries: List<EntryUi>,
    /** T406: yesterday's entries of this meal not yet copied here ("כמו אתמול" shows while not empty). */
    val yesterdayIds: List<String> = emptyList(),
    /** 008 FR-E08: „לא אכלתי“ for this meal (effectively: no live entry in it) — the card's quiet line. */
    val skipped: Boolean = false,
)

/**
 * One drinks-timeline row: "HH:mm", ml and the drink (G12 code); [kcal] = its linked food's calories (G13), 0 = none;
 * [minute] = the minute of the day (the editor's time).
 */
data class WaterItem(
    val id: String,
    val time: String,
    val ml: Int,
    val drink: String = app.kalil.core.food.DrinkCatalog.WATER,
    val kcal: Int = 0,
    val minute: Int = 0,
)

data class TodayUiState(
    val loading: Boolean = true,
    val day: String = "",
    val energy: Energy = TodayRules.energy(0, 0),
    /** 008 FR-E24: photos waiting for details on the shown day — „+ 2 תמונות ממתינות“ under the total. */
    val pendingPhotos: Int = 0,
    val proteinG: Int = 0,
    val proteinTargetG: Int = 0,
    val logRing: Float = 0f,
    val waterRing: Float = 0f,
    val moveRing: Float = 0f,
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    /** The shown day's drinks, oldest first (the drinks timeline: edit, swipe, undo — T414c). */
    val waterEntries: List<WaterItem> = emptyList(),
    /** T414a (G14): his cups (hidden ones included; the card shows the others in his order). */
    val cups: List<app.kalil.core.food.Cup> = app.kalil.core.food.DrinkCups.DEFAULTS,
    /** T414a: "+ אחרון" — the newest drink he logged (else his first cup). */
    val lastDrink: app.kalil.core.food.DrinkLogRef? = null,
    /** DR-31: the 7 days ending on the shown day, oldest first (ml). */
    val fluidWeek: List<Int> = emptyList(),
    /** 008 FR-E40: the shown day's state (null = open); the footer row says it. */
    val dayState: app.kalil.core.day.DayStateKind? = null,
    /** Fasting / cut-off state for the live card (T079); Off when no plan. */
    val fasting: app.kalil.core.habits.FastState = app.kalil.core.habits.FastState.Off,
    /** BUG-166: the minute of day [fasting] was read at (its „in N min“ count from here); null = the screen's clock. */
    val fastAtMinute: Int? = null,
    /** DR-33: the running fast's times for the split hero (today only); null = none. */
    val fastTimes: FastTimesUi? = null,
    /** DR-05: completed fasts in a row (broken early fasts never count against it, D-57). */
    val fastStreak: Int = 0,
    /** DR-05: the fast history, newest first. */
    val fastHistory: List<FastHistoryRow> = emptyList(),
    /** FR-035: still under the floor after eating time → the fast is off for today. */
    val fastLiftedToday: Boolean = false,
    /** 003 T319: "Craving something?" in the Snack section (afternoon/evening). */
    val cravingChip: Boolean = false,
    /** After a restore that brought the Claude repo back: the keys banner names both keys (re-audit R-05). */
    val claudeRepoRestored: Boolean = false,
    /** Photo recognition refused the key / the request (re-audit E-02): "BAD_KEY", "BAD_REQUEST" or null. */
    val floorKcal: Int = 0,
    val weightKg: Double? = null,
    /** T461 (DR-31): the day's last weigh-in for the 7 days ending on the shown day, oldest first; null = none. */
    val weightWeek: List<Double?> = emptyList(),
    /** 011 T611 (ux §2.2): the weight trend now and its change over 7 days (the Weight card; null = not enough). */
    val weightTrendKg: Double? = null,
    val weightTrendWeek: Double? = null,
    val nextAction: NextAction = NextAction.None,
    /** 008 FR-E70: the morning's kind line (today only, until 12:00); in the yesterday card or a one-line card. */
    val lapse: app.kalil.core.day.Lapse? = null,
    /** 0 = today, 1 = yesterday … (T318 day switcher); −1 = tomorrow … up to a week ahead (CR-07). */
    val dayOffset: Int = 0,
    /** 002 FR-D09: Sick/Break → calm hero, Travel → gentler spotlight. */
    val lifeMode: app.kalil.core.layout.LifeMode = app.kalil.core.layout.LifeMode.NORMAL,
    val meals: List<MealSectionUi> = emptyList(),
    val backupBroken: Boolean = false,
    /** F02 R1: restored — add the keys again (they never travel in backups). */
    val keysPrompt: Boolean = false,
    /** A8: the first-Today tip to show (0 ring, 1 next action, 2 capture button), null = none. */
    val coachMark: Int? = null,
    /** F07 B3 / R02: GitHub rejected the sync token — Claude sees no new data until it's replaced. */
    val syncTokenRejected: Boolean = false,
    /** DR-32: the time-of-day greeting (today only; an earlier day shows just its date). */
    val greeting: app.kalil.core.today.DayPart? = null,
    /** 008 FR-E61/E62: the header's consistency chip and its sheet's 8 weekly bars (replaces the logging streak). */
    val consistency: app.kalil.day.ConsistencyUi = app.kalil.day.ConsistencyUi(),
    /** DR-28: the latest unread Claude message (the Claude-note spotlight, ux-flows §2.6). */
    val claudeNote: ClaudeNoteUi? = null,
    /** 005 T478 (A-6): show the one-time "tap the rings" hint (after the first-Today tour, until seen). */
    val ringsHint: Boolean = false,
) {
    /** The day is closed (T074; 008 FR-E09: any state — complete, partial or fasted). */
    val dayComplete: Boolean get() = dayState != null
}

/** DR-28: a collapsed Claude message on Today. */
data class ClaudeNoteUi(val id: String, val title: String, val body: String)

/** Today (ux-flows §2, T036). All numbers come from :core rules; this class only combines flows. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
// Today shows everything and is the hub for its quick actions: one source per data kind, one fun per action.
@Suppress("LongParameterList", "TooManyFunctions", "LargeClass")
class TodayViewModel
    @Inject
    constructor(
        private val clock: DayClock,
        profiles: ProfileRepository,
        private val food: FoodRepository,
        private val water: WaterRepository,
        private val weights: WeightRepository,
        private val mealWindows: MealWindowDao,
        private val settings: SettingsStore,
        private val undoEvents: UndoEvents,
        private val dayStatus: app.kalil.data.repo.DayStatusRepository,
        targetHistory: app.kalil.data.dao.TargetHistoryDao,
        private val habits: app.kalil.habits.HabitsRepository,
        private val library: app.kalil.food.LibraryRepository,
        private val fastingAlarms: app.kalil.habits.FastingAlarms,
        private val cravingTimer: app.kalil.habits.CravingTimer,
        private val claudeMessages: app.kalil.data.dao.ClaudeMessageDao,
        private val selectedDay: SelectedDay,
        /** T418 "להזיז?": none in a view model built by hand (tests) = no card. */
        private val mealMoves: app.kalil.habits.MealMoves? = null,
        /** 006 T506: none in a view model built by hand (tests) = no usual-now chips. */
        private val usualNow: app.kalil.food.UsualNowSource? = null,
        private val deviceLocal: app.kalil.data.local.DeviceLocalStore? = null,
        /** 008 FR-E21: none in a view model built by hand (tests) = a snap is not kept. */
        private val photos: app.kalil.food.PhotoStore? = null,
        /** 008 T551: none in a view model built by hand (tests) = no yesterday card, no lapse line. */
        private val morningSource: app.kalil.day.MorningSource? = null,
        /** 008 T552: none in a view model built by hand (tests) = no consistency chip. */
        private val consistencySource: app.kalil.day.ConsistencySource? = null,
        /** 011 T605: none in a view model built by hand (tests) = no restored-row highlight. */
        private val journal: app.kalil.data.journal.ChangeJournalRepository? = null,
    ) : ViewModel() {
        /** 011 T605: meals an Undo or redo in the change bar just wrote — Today scrolls to them and tints them. */
        val restoredEntries: kotlinx.coroutines.flow.Flow<String> = (
            journal?.restored
                ?: kotlinx.coroutines.flow.emptyFlow()
        )
            .mapNotNull { rows ->
                rows.firstOrNull { it.table == app.kalil.core.journal.JournalTables.FOOD_ENTRY }?.rowId
            }

        /** DR-10: minute of the day from the injected clock (its zone), for the frozen layout. */
        fun minuteOfDayNow(): Int {
            val now = clock.nowMillis()
            return app.kalil.core.logicalday.LogicalDay.minuteOfDay(
                now,
                app.kalil.core.logicalday.LogicalDay.offsetMinutes(now, clock.zone()),
            )
        }

        /**
         * The layout frozen at the last resume (US-D3 #3). Kept here, not in the composable: coming back to
         * Today from another screen shows the same layout instead of recomputing it while visible.
         */
        var frozenLayout by androidx.compose.runtime.mutableStateOf<app.kalil.core.layout.TodayLayout?>(null)

        fun keysPromptSeen() = viewModelScope.launch { settings.setKeysPrompt(false) }

        /** SM-F-18: one atomic step (past the last tip → done); two quick taps never lose one. */
        fun coachNext() = viewModelScope.launch { settings.advanceCoachMark() }

        fun coachSkip() = viewModelScope.launch { settings.setCoachMark(null) }

        /** SM-F-13: every off-schedule meal is asked (one at a time); an undone one is skipped. */
        private val checkIns = CheckInQueue(habits::needsCheckIn)

        /** An off-schedule entry waiting for its one-tap check-in (FR-030). */
        val checkIn: StateFlow<String?> = checkIns.head

        /** After any log: ask "what brought this on?" when it was off-schedule (skippable). */
        fun onLogged(entryId: String) = viewModelScope.launch {
            checkIns.offer(entryId)
        }

        fun answerCheckIn(reason: app.kalil.core.model.CheckInReason?) = viewModelScope.launch {
            val id = checkIns.answer() ?: return@launch // gone meanwhile (Undo): nothing is written
            if (reason != null) habits.checkIn(id, reason)
        }

        /** "Break the fast now?" before a food capture inside the fast — never under the floor (FR-035). */
        suspend fun shouldConfirmBreakFast(): Boolean {
            val s = state.value
            return habits.shouldAskToBreakFast(s.energy.eatenKcal, s.floorKcal)
        }

        /**
         * "I want to snack" (FR-031) — 007 T527 (FR-M19, A-12): his usual-now snacks whose usual amount fits what's
         * left today (a recipe by its share, never its pot), else his ★ foods that fit; [plannedKcal] = their kcal.
         */
        suspend fun plannedSnacks(): List<app.kalil.data.entity.LibraryFoodEntity> {
            val left = state.value.energy.remainingKcal
            val usual = usualNow?.let { runCatching { it.mine(MealSlot.SNACK) }.getOrNull() }.orEmpty()
            val favorites = library.observeFavorites().first().filter { it.deletedAt == null }
            val kcal = (usual + favorites).distinctBy { it.id }.associate { f ->
                f.id to app.kalil.ui.add.AddFoodViewModel.rowKcal(f, library.usual(f))
            }

            fun candidates(list: List<app.kalil.data.entity.LibraryFoodEntity>) =
                list.mapNotNull { f -> kcal[f.id]?.let { app.kalil.core.food.search.SuggestRules.Candidate(f.id, it) } }
            val ids = app.kalil.core.food.search.SuggestRules.craving(candidates(usual), candidates(favorites), left)
            val byId = (usual + favorites).associateBy { it.id }
            plannedKcal = ids.associateWith { (kcal[it] ?: 0.0).roundKcal() }
            return ids.mapNotNull { byId[it] }
        }

        /** The kcal [plannedSnacks] showed for each food (its usual amount). */
        var plannedKcal: Map<String, Int> = emptyMap()
            private set

        fun logSnack(foodId: String) = viewModelScope.launch {
            cravingTimer.clear()
            library.quickLog(foodId, MealSlot.SNACK)?.let(undoEvents::emit) // T407: at its usual amount (G23)
        }

        private val profileAndTargets = combine(profiles.observe(), targetHistory.observeAll()) { p, h -> p to h }

        /** Logged/deleted entries to show as "Undo" snackbars. */
        val undo = undoEvents.flow

        /** NEW-10: the snackbar for [event]; consumed only once it ended (see [app.kalil.food.offer]). */
        suspend fun offerUndo(event: UndoEvent, show: suspend () -> Boolean): Boolean = undoEvents.offer(event, show)

        /** R2-08: the first showing of [event] (survives a rotation: kept by the app-wide Undo bus). */
        fun firstShow(event: UndoEvent): Boolean = undoEvents.firstShow(event)

        fun undo(event: UndoEvent) = viewModelScope.launch {
            when (event) {
                // G20: the inverse of everything the write did (fast, fingerprint, library, Review Confirm).
                is UndoEvent.Logged, is UndoEvent.Deleted, is UndoEvent.Edited, is UndoEvent.Moved,
                is UndoEvent.Copied, is UndoEvent.DeletedMany, is UndoEvent.Replaced,
                -> food.undo(event).also { checkIns.refresh() }
                // G13: a drink's Undo reverses its linked food too (one FoodRepository function, B4).
                is UndoEvent.WaterLogged, is UndoEvent.WaterDeleted, is UndoEvent.DrinkEdited,
                is UndoEvent.DayChanged,
                -> food.undo(event)
            }
        }

        fun logWeight(kg: Double) = viewModelScope.launch { runCatching { weights.logToday(kg) } }

        /**
         * (logical day, minute of day), re-evaluated every minute so windows and day roll over. 011 T611 (K-22): one
         * ticker shared by every flow below (it used to be one per collector, each reading the clock on its own).
         */
        private val now: Flow<Pair<String, Int>> = flow {
            while (true) {
                val s = clock.stamp()
                emit(s.logicalDay to LogicalDay.minuteOfDay(s.epochMillis, s.tzOffsetMin))
                delay(TICK_MILLIS)
            }
        }.distinctUntilChanged()
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT, replayExpirationMillis = 0), 1)

        /** ‹ day › switcher (T318; T416: as far back as History): an absolute date, null = today (SM-F-12, G18). */
        fun previousDay() = viewModelScope.launch {
            leaveSelection()
            selectedDay.previous(today())
        }

        fun nextDay() = viewModelScope.launch {
            leaveSelection()
            selectedDay.next(today())
        }

        fun toToday() {
            leaveSelection()
            selectedDay.toToday()
        }

        private suspend fun today() = java.time.LocalDate.parse(clock.today())

        /** 003 T319 (U-D-09): the snack sheet's 10-minute wait runs as an alarm + notification. */
        fun cravingEndsAt(): Long? = cravingTimer.endsAt()

        fun startCravingWait(): Long = cravingTimer.start()

        fun cravingAnswerDue(): Boolean = cravingTimer.awaitingAnswer()

        fun snackClosed() = cravingTimer.closed()

        /** 003 T319 (U-D-18): start tonight's fast now, from the card. */
        fun startFast() = viewModelScope.launch {
            if (habits.startFastNow()) runCatching { fastingAlarms.onOngoing(null) }
        }

        /** 003 T319: end the fast early — recorded neutrally, like "End fast" on the lock screen. */
        fun endFast() = viewModelScope.launch {
            habits.endFastNow()
            runCatching { fastingAlarms.onOngoing(null) }
        }

        private val fastEditRefusedFlow = kotlinx.coroutines.flow.MutableStateFlow(false)

        /** DR-33: the last start/end edit was impossible (in the future, or end before start). */
        val fastEditRefused: StateFlow<Boolean> = fastEditRefusedFlow

        /** DR-33: the running fast started at [minuteOfDay] (the latest such time, at or before now). */
        fun editFastStart(minuteOfDay: Int) = editFast(minuteOfDay, start = true)

        /** DR-33: the running fast ended at [minuteOfDay] — a hand end there. */
        fun editFastEnd(minuteOfDay: Int) = editFast(minuteOfDay, start = false)

        private fun editFast(minuteOfDay: Int, start: Boolean) = viewModelScope.launch {
            val id = state.value.fastTimes?.id ?: return@launch
            val now = java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(clock.nowMillis()), clock.zone())
            val at = app.kalil.core.habits.FastControls.latestAt(minuteOfDay, now)
            val ok = if (start) habits.editFastTimes(id, at, null) else habits.editFastTimes(id, null, at)
            fastEditRefusedFlow.value = !ok
            if (ok) runCatching { fastingAlarms.onOngoing(null) }
        }

        /** Swipe-to-delete on Today (U-D-07): soft delete + the usual Undo. */
        fun deleteEntry(id: String) = viewModelScope.launch {
            // 012 T629 (FR-W52): an item row deletes its item (the last one deletes the meal).
            val parts = partsOf(listOf(id))
            val event = if (parts.all { it.itemIds == null }) food.deleteWithUndo(id) else food.deleteParts(parts)
            event?.let { undoEvents.emit(it) }
        }

        /**
         * 012 T629 (FR-W52, A-9): what [ids] name on the shown day — a meal by its id, items by theirs (every item of a
         * meal = the meal). An id the day doesn't show stays a meal id (the repository skips one that isn't live).
         */
        private fun partsOf(ids: Collection<String>): List<app.kalil.data.repo.EntryPart> {
            val wanted = ids.toSet()
            val entries = state.value.meals.flatMap { it.entries }
            val known = entries.flatMap { it.knownIds }.toSet()
            val parts = entries.mapNotNull { e ->
                val chosen = e.items.map { it.id }.filter { it in wanted }.toSet()
                when {
                    e.id in wanted || (chosen.isNotEmpty() && chosen.size == e.items.size) ->
                        app.kalil.data.repo.EntryPart(e.id)
                    chosen.isNotEmpty() -> app.kalil.data.repo.EntryPart(e.id, chosen)
                    else -> null
                }
            }
            return parts + (wanted - known).map { app.kalil.data.repo.EntryPart(it) }
        }

        /**
         * T404/T406 (G19): move [ids] to the first of [days], or copy them to every one of [days], into [slot] (null =
         * keep each meal's own). One transaction and one Undo for the whole batch.
         */
        fun moveCopy(ids: List<String>, copy: Boolean, days: List<java.time.LocalDate>, slot: MealSlot?) =
            viewModelScope.launch {
                clearSelection()
                val targets = days.distinct().map { app.kalil.core.food.CopyPlan.Target(it, slot) }
                // 012 T629 (FR-W52): item rows move or copy their items, a whole part its meal (T634 PT-4: one path).
                val parts = partsOf(ids)
                val write: suspend () -> Unit = {
                    val event = when {
                        targets.isEmpty() -> null
                        copy -> food.copyParts(parts, targets)
                        else -> food.moveParts(parts, targets.first())
                    }
                    event?.let(undoEvents::emit)
                }
                try {
                    write()
                } catch (e: app.kalil.data.journal.DayClosedException) {
                    // F1-20 (D-94): once reopened, this same move/copy runs here and offers its Undo.
                    food.changes.dayLockAsks.instead(e, write)
                    throw e
                }
            }

        /**
         * T404 ⋮ Duplicate: the same meal again, same day and moment (G19); Undo removes the copy. CR-02: once per
         * showing — a double tap gives one copy.
         */
        fun duplicate(id: String) {
            val action = "duplicate:${showingId()}"
            guarded("duplicate:$id") {
                val day = java.time.LocalDate.parse(state.value.day)
                val part = partsOf(listOf(id)).singleOrNull() ?: return@guarded
                // 012 T629: an item row duplicates its item into the same meal (once per showing, CR-02).
                if (part.itemIds != null) {
                    food.copyParts(listOf(part), listOf(app.kalil.core.food.CopyPlan.Target(day)), action)
                        ?.let(undoEvents::emit)
                    return@guarded
                }
                val e = state.value.meals.flatMap { it.entries }.firstOrNull { it.id == id } ?: return@guarded
                food.copyOnce(action, listOf(e.id), app.kalil.core.food.CopyPlan.Target(day))?.let(undoEvents::emit)
            }
        }

        // CR-02: the actions in flight (a second tap while the first is writing does nothing) …
        private val inFlight = mutableSetOf<String>()

        // … and the showing they belong to: a new id whenever Today shows a new list of meals (a write, an Undo).
        private var shownMeals: List<MealSectionUi>? = null
        private var shownId = ""

        private fun showingId(): String {
            val meals = state.value.meals
            if (meals !== shownMeals) {
                shownMeals = meals
                shownId = app.kalil.data.repo.DayClock.newId()
            }
            return shownId
        }

        private fun guarded(key: String, block: suspend () -> Unit) {
            if (!inFlight.add(key)) return
            viewModelScope.launch {
                try {
                    block()
                } finally {
                    inFlight.remove(key)
                }
            }
        }

        /** T478 (A-6): the rings hint was read (a tap on the rings or on the hint). */
        fun ringsHintSeen() = viewModelScope.launch { settings.markRingsHintSeen() }

        // ---- T405 selection mode (FR-L04, G22) -------------------------------------------------------------------

        private val picked = kotlinx.coroutines.flow.MutableStateFlow(Selection())

        /** The selected meals of the shown day (empty = not selecting); kept across rotation with the view model. */
        val selection: StateFlow<Set<String>> by lazy {
            // Lazy: [state] is declared further down. A meal gone meanwhile (Undo, sync) simply drops out.
            combine(picked, state) { p, s ->
                p.ids intersect
                    s.meals.flatMap { m -> m.entries.flatMap { it.knownIds } }.toSet()
            }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptySet())
        }

        /** G22: true while the selection came from "Select all" — only then Delete asks first (P9). */
        val allPicked: StateFlow<Boolean> = picked.map { it.all }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

        private data class Selection(val ids: Set<String> = emptySet(), val all: Boolean = false)

        /** D-94 (T612a): today's date when today is closed (food waits for „פתח מחדש“), else null. */
        suspend fun closedToday(): String? {
            val today = clock.today()
            val row = dayStatus.get(today) ?: return null
            return today.takeIf { app.kalil.data.repo.DayStatusWrites.effective(row) != null }
        }

        /** 008 FR-E20 (MealPreselect, 007 A-11): the launcher shortcut's meal — the window now, else „אחר“. */
        suspend fun clockSlot(): MealSlot = food.preselect(null, null)

        /**
         * 008 FR-E21: „צלם לאחר כך“ — the photo kept (≤ 300 KB, `files/photos/`), then the one snap writer; logged once
         * per entry id (a process death while the camera was open). Undo = soft delete (the file stays, D-40).
         */
        fun snapNow(shot: app.kalil.ui.closeday.SnapShot) {
            when (shot) {
                app.kalil.ui.closeday.SnapShot.Cancelled -> return
                app.kalil.ui.closeday.SnapShot.Failed -> {
                    _notices.tryEmit(TodayNotice.SNAP_FAILED)
                    return
                }
                is app.kalil.ui.closeday.SnapShot.Taken -> Unit
            }
            viewModelScope.launch {
                if (food.get(shot.entryId) != null) return@launch
                // F1-02: the shot leaves cache/capture only once its entry is written (a closed day asks first).
                val out = photos?.let { store ->
                    food.snapPhoto(store, shot.raw, { app.kalil.data.repo.SnapRequest(shot.entryId, it, shot.slot) }) {
                        undoEvents.emit(it.undo.with(snapSlot = shot.slot))
                    }
                }
                if (out == null) {
                    shot.raw.delete()
                    _notices.tryEmit(TodayNotice.SNAP_FAILED)
                }
            }
        }

        private val _notices = kotlinx.coroutines.flow.MutableSharedFlow<TodayNotice>(extraBufferCapacity = 2)

        /** Plain messages for Today's snackbar (no Undo): a cleared selection, a saved meal. */
        val notices: kotlinx.coroutines.flow.SharedFlow<TodayNotice> = _notices

        /** Long-press (or TalkBack "Select"): starts selection mode with [id], or adds it. */
        fun select(id: String) = picked.update { Selection(it.ids + id) }

        /** In selection mode a tap toggles the row. */
        fun toggle(id: String) = picked.update { Selection(if (id in it.ids) it.ids - id else it.ids + id) }

        /** The meal header's checkbox: the whole meal in, or (when it is all in already) out. */
        fun toggleMeal(slot: MealSlot) {
            // 012 T629: the meal's rows — items of a multi-item meal, else each meal.
            val ids = state.value.meals.firstOrNull {
                it.slot == slot
            }?.entries?.flatMap { it.rowIds }.orEmpty().toSet()
            picked.update { Selection(if (it.ids.containsAll(ids)) it.ids - ids else it.ids + ids) }
        }

        fun selectAll() = picked.update {
            Selection(state.value.meals.flatMap { m -> m.entries.flatMap { e -> e.rowIds } }.toSet(), all = true)
        }

        fun clearSelection() = picked.update { Selection() }

        /** Every id a row of the shown day can select by: meals and their items (012 T629). */
        private fun dayIds() = state.value.meals.flatMap { m -> m.entries.flatMap { it.knownIds } }.toSet()

        private fun takeSelection(): List<String> =
            (picked.value.ids intersect dayIds()).toList().also { clearSelection() }

        /** Bottom bar Delete: every selected meal, one Undo for the batch ("נמחקו N פריטים · בטל"). */
        fun deleteSelected() = viewModelScope.launch {
            // 012 T629 (FR-W52): selected items go from their meal, a whole part deletes its meal (T634 PT-4, PT-5).
            val parts = partsOf(takeSelection().ifEmpty { return@launch })
            food.deleteParts(parts)?.let(undoEvents::emit)
        }

        /** 007 T520/T525: the saves to My foods Today starts (selection, the quick snackbar) — one writer. */
        val saves = TodaySaves(library, viewModelScope) { _notices.tryEmit(TodayNotice.SAVED_AS_MEAL) }

        /** Bottom bar "Save to My foods": the selected meals' items become one food named [name] ([TodaySaves]). */
        fun saveSelectedAsMeal(name: String) = viewModelScope.launch {
            val parts = partsOf(takeSelection())
            // 012 T629: the selected items only (a whole meal = all of its items).
            val entries = parts.mapNotNull { p ->
                food.get(p.entryId)?.let { e ->
                    p.itemIds?.let { ids -> e.copy(items = e.items.filter { it.id in ids }) }
                        ?: e
                }
            }.filter { it.counts }
            if (entries.isEmpty() || name.isBlank()) return@launch
            saves.selection(name, entries.flatMap { e -> e.items.map(app.kalil.food.LibraryComponent::of) })
        }

        val saveClash: StateFlow<SelectionClash?> get() = saves.clash

        fun onSaveClash(answer: app.kalil.ui.library.ClashAnswer) = saves.answer(answer)

        fun saveQuick(name: String, kcal: Double) = saves.quick(name, kcal)

        /** G22: switching the day ends selection mode — said in the snackbar. */
        private fun leaveSelection() {
            if (picked.value.ids.isEmpty()) return
            clearSelection()
            _notices.tryEmit(TodayNotice.SELECTION_CLEARED)
        }

        init {
            // T416: History (the calendar or the Diary tab) switches the day from outside Today; G22 holds there too.
            selectedDay.picks.drop(1).onEach { leaveSelection() }.launchIn(viewModelScope)
        }

        /**
         * BUG-175: the frame's „+“ (Progress, More, Fasting, Add's snap-later) reads today, never the day Today/Food
         * shows — [SelectedDay] is one for the app.
         */
        fun pinToToday() {
            pinned.value = true
        }

        private val pinned = kotlinx.coroutines.flow.MutableStateFlow(false)

        private val viewed = combine(now, selectedDay.picks, pinned) { (day, minute), _, pin ->
            val today = java.time.LocalDate.parse(day)
            when (val shown = selectedDay.shown(today)?.takeUnless { pin }) {
                null -> Triple(day, minute, 0)
                // A day ahead (CR-07, negative offset) has not started: nothing in it is late yet.
                else -> Triple(
                    "$shown",
                    if (shown < today) END_OF_DAY else 0,
                    java.time.temporal.ChronoUnit.DAYS.between(shown, today).toInt(),
                )
            }
        }

        private val dayData = viewed.flatMapLatest { (day, minute, off) ->
            val date = java.time.LocalDate.parse(day)
            // T406 "כמו אתמול": the day before the shown one. FT3-02: on a day ahead, today ("כמו היום").
            val yesterday = (if (off < 0) date.plusDays(off.toLong()) else date.minusDays(1)).toString()
            combine(
                food.observeDay(day),
                water.observeDay(day),
                dayStatus.observe(day),
                food.observeDay(yesterday),
                water.observeDayTotals(date.minusDays(WEEK_DAYS - 1).toString(), day), // DR-31 sparkline
            ) { entries, w, status, before, totals ->
                val row = status?.takeIf { it.deletedAt == null }?.rowState()
                val byDay = totals.associate { java.time.LocalDate.parse(it.day) to it.ml }
                DayData(day, minute, entries, w, row, off, before, app.kalil.core.food.DrinkCups.week(byDay, date))
            }
        }.combine(library.observePortionNames()) { d, portions -> d.copy(portions = portions) }
            .combine(library.observeMealNames()) { d, names -> d.copy(mealNames = names) }

        /** T414a: his cups and "+ last" (the drinks of the last 14 days). */
        private val drinks: Flow<Pair<List<app.kalil.core.food.Cup>, app.kalil.core.food.DrinkLogRef?>> = combine(
            settings.cups,
            water.observeSince(clock.nowMillis() - USUAL_MS),
        ) { cups, recent ->
            val refs = recent.map { app.kalil.core.food.DrinkLogRef(it.drink, it.ml, it.loggedAt) }
            cups to app.kalil.core.food.DrinkCups.last(refs, cups)
        }.distinctUntilChanged()

        /** DR-28: the newest unread Claude message, re-checked every minute (a message is due at its deliverAt). */
        private val latestNote: Flow<Pair<NoteRef, ClaudeNoteUi>?> =
            combine(claudeMessages.observeAll(), now) { all, _ ->
                val refs = all.map { NoteRef(it.id, it.type, it.state, it.deliverAt, it.expiresAt, it.title) }
                TodayRules.latestUnread(refs, clock.nowMillis())?.let { ref ->
                    val body = all.first { it.id == ref.id }.bodyMd
                    val firstLine = app.kalil.ui.components.markdownLite(body).text.lineSequence()
                        .firstOrNull { it.isNotBlank() }.orEmpty()
                    ref to ClaudeNoteUi(ref.id, ref.title, firstLine)
                }
            }.distinctUntilChanged()

        /** 008 FR-E61: consistency, recomputed when the day rolls over or any day's logging changes. */
        private val consistency: Flow<app.kalil.day.ConsistencyUi> = consistencySource
            ?.observe(now.map { it.first })
            ?: kotlinx.coroutines.flow.flowOf(app.kalil.day.ConsistencyUi())

        private data class Quad(
            val note: Pair<NoteRef, ClaudeNoteUi>?,
            val consistency: app.kalil.day.ConsistencyUi,
            val drinks: Pair<List<app.kalil.core.food.Cup>, app.kalil.core.food.DrinkLogRef?>,
            val morning: app.kalil.day.Morning,
        )

        private data class Extras(
            val settings: app.kalil.data.settings.AppSettings,
            val planAndLog: Pair<app.kalil.core.habits.FastingPlan, List<app.kalil.data.entity.FastLogEntity>>,
            val life: app.kalil.habits.LifeToday,
            val note: Pair<NoteRef, ClaudeNoteUi>?,
            val consistency: app.kalil.day.ConsistencyUi,
            val drinks: Pair<List<app.kalil.core.food.Cup>, app.kalil.core.food.DrinkLogRef?>,
            val morning: app.kalil.day.Morning,
        )

        /** 008 T551: the yesterday card and the lapse line (re-read every minute until 12:00). */
        private val morning: Flow<app.kalil.day.Morning> =
            morningSource?.observe(now)?.distinctUntilChanged()
                ?: kotlinx.coroutines.flow.flowOf(app.kalil.day.Morning())

        /** FR-E50 „לא עכשיו“ on the yesterday card ([card]) or on the one-line lapse card. */
        fun hideMorning(card: Boolean) {
            val day = state.value.day.ifEmpty { return }
            viewModelScope.launch { morningSource?.hide(day, card) }
        }

        val state: StateFlow<TodayUiState> = combine(
            dayData,
            profileAndTargets,
            combine(weights.observeLatest(), weights.observeAll(), ::Pair),
            mealWindows.observeAll(),
            combine(
                settings.settings,
                combine(habits.observePlan(), habits.observeFastLog()) { p, logs -> p to logs },
                habits.observeLife(now.map { it.first }.distinctUntilChanged()),
                combine(latestNote, consistency, drinks, morning) { note, c, d, m -> Quad(note, c, d, m) },
            ) { s, plan, life, q -> Extras(s, plan, life, q.note, q.consistency, q.drinks, q.morning) },
        ) { d, (profile, history), (weight, allWeights), windows, x ->
            val (s, planAndLog, life) = x
            val (plan, fastLog) = planAndLog
            val specs = windows.map { WindowSpec(it.mealSlot, it.startMin, it.endMin) }
            val nudges = app.kalil.core.lifemode.LifeModeRules.effects(life.mode).mealNudges
            // "Start fast" / "End fast" on the card (003 T319) change the current fast; a past day shows the plan.
            val manual = if (d.offset == 0) {
                app.kalil.habits.HabitsRepository.manualOf(fastLog, plan, clock.nowMillis(), clock.zone())
            } else {
                null
            }
            val fast = app.kalil.core.habits.FastControls.state(plan, d.minute, manual)
            val sources = NextSources(d.waterMl, profile?.waterGoalMl ?: 0, fast, x.note?.first)
            val base = build(d, profile, history, weight?.kg, specs, life.suggest, nudges, sources, x.morning.card)
            val over = app.kalil.core.habits.FloorSafety.eatingTimeOver(plan, d.minute)
            val trend = trendOf(allWeights)
            base.copy(
                cups = x.drinks.first,
                lastDrink = x.drinks.second,
                fluidWeek = d.week,
                // V1-11: like the steps / workouts / quick-exercise weeks and the latest weigh-in it sits under, the
                // last 7 days end today — not on the day shown.
                weightWeek = weightWeek(allWeights, clock.today()),
                weightTrendKg = trend.lastOrNull()?.trendKg,
                weightTrendWeek = app.kalil.core.trend.WeightTrend.change(trend, WEEK_DAYS.toInt()),
                greeting = if (d.offset == 0) Greeting.forHour(d.minute / MINUTES_PER_HOUR) else null,
                consistency = x.consistency,
                claudeNote = x.note?.second,
                // R06 + 014 A-25: one rule with More's backup row (no folder, a failure, or silently stopped).
                backupBroken = app.kalil.core.backup.BackupAge.broken(
                    folderChosen = s.backupFolderUri != null,
                    failed = s.lastBackupError != null,
                    lastBackupAt = s.lastBackupAt[app.kalil.data.settings.BackupLayer.FOLDER],
                    nowMillis = clock.nowMillis(),
                ),
                // A past day shows no live fast (its "now" would be a made-up 23:59, review L3).
                fasting = if (d.offset != 0) app.kalil.core.habits.FastState.Off else fast,
                fastAtMinute = d.minute,
                lifeMode = life.mode,
                dayOffset = d.offset,
                cravingChip = app.kalil.core.today.TodayRules.cravingChip(d.minute),
                // A past day asks nothing; Today shows "add a forgotten meal" instead.
                nextAction = if (d.offset != 0) NextAction.None else base.nextAction,
                lapse = x.morning.lapse.takeIf { d.offset == 0 },
                keysPrompt = s.keysPrompt,
                claudeRepoRestored = s.keysPrompt && s.dataRepo != null,
                coachMark = s.coachMark,
                ringsHint = !s.ringsHintSeen && s.coachMark == null,
                fastTimes = if (d.offset == 0) fastTimes(fastLog) else null,
                fastStreak = FastHistory.streak(app.kalil.habits.HabitsRepository.rows(fastLog)),
                fastHistory = fastHistory(plan, fastLog),
                syncTokenRejected = s.dataRepo != null && s.syncError == app.kalil.sync.SyncService.ERROR_UNAUTHORIZED,
                fastLiftedToday = d.offset == 0 &&
                    app.kalil.core.habits.FloorSafety.liftToday(
                        base.energy.eatenKcal,
                        base.floorKcal,
                        over,
                    ),
            )
        }.catch { e ->
            // A read that fails while the screen is already going away (its scope cancelling) has nobody to show it
            // to: end as a cancellation. While the screen is alive the error is thrown as before.
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            throw e
        }.flowOn(kotlinx.coroutines.Dispatchers.Default) // K-22: the day is built off the main thread
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), TodayUiState())

        /**
         * T418 (US-L9, G14): "you usually eat lunch at 14:00 — move it?" — one meal at a time, re-checked when the day
         * rolls over, a window changes or he answers.
         */
        val mealMove: StateFlow<app.kalil.core.reminders.MoveSuggestion?> = combine(
            now.map { it.first }.distinctUntilChanged(),
            mealWindows.observeAll(),
            settings.mealMoveDeclines,
        ) { _, _, _ -> }
            .mapLatest { runCatching { mealMoves?.suggestion() }.getOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

        /**
         * Yes moves the window (its reminder follows) — FT-09: one journaled change, undone by the change bar (R3); No
         * isn't asked again for 14 days.
         */
        fun answerMealMove(move: Boolean) = viewModelScope.launch {
            val s = mealMove.value ?: return@launch
            val moves = mealMoves ?: return@launch
            if (!move) {
                moves.decline(s.slot)
                return@launch
            }
            moves.accept(s)
        }

        /** DR-33: the running fast, as minutes of the day in the phone's zone. */
        private fun fastTimes(logs: List<app.kalil.data.entity.FastLogEntity>): FastTimesUi? {
            val now = clock.nowMillis()
            val running = app.kalil.habits.HabitsRepository.rows(logs)
                .firstOrNull { it.status == app.kalil.core.model.FastStatus.ACTIVE && it.startAt <= now } ?: return null
            return FastTimesUi(running.id, minuteOf(running.startAt), minuteOf(running.plannedEndAt))
        }

        /** The Progress trend (same points, same confirmed outliers), so the card and the chart never disagree. */
        private fun trendOf(
            rows: List<app.kalil.data.entity.WeightEntryEntity>,
        ) = app.kalil.core.trend.WeightTrend.compute(
            rows.mapNotNull { r ->
                runCatching { java.time.LocalDate.parse(r.logicalDay) }.getOrNull()
                    ?.let { app.kalil.core.trend.WeightPoint(it, r.kg) }
            },
            app.kalil.domain.ConfirmedWeights.days(rows),
        )

        /** T461: the last weigh-in of each of the 7 days ending on [day] — today (V1-11) — oldest first. */
        private fun weightWeek(rows: List<app.kalil.data.entity.WeightEntryEntity>, day: String) =
            app.kalil.core.today.WeekSeries.lastPerDay(
                rows.mapNotNull { r ->
                    runCatching { java.time.LocalDate.parse(r.logicalDay) }.getOrNull()
                        ?.let { app.kalil.core.today.DayValue(it, r.updatedAt, r.kg) }
                },
                java.time.LocalDate.parse(day),
            )

        /** DR-05: planned vs actual, newest first, each with the local day it started on. */
        private fun fastHistory(
            plan: app.kalil.core.habits.FastingPlan,
            logs: List<app.kalil.data.entity.FastLogEntity>,
        ): List<FastHistoryRow> = fastHistoryRows(plan, logs, clock.zone(), clock.nowMillis())

        private fun minuteOf(ms: Long): Int = app.kalil.core.logicalday.LogicalDay.minuteOfDay(
            ms,
            app.kalil.core.logicalday.LogicalDay.offsetMinutes(ms, clock.zone()),
        )

        private data class DayData(
            val day: String,
            val minute: Int,
            val entries: List<EntryWithItems>,
            val water: List<app.kalil.data.entity.WaterEntryEntity>,
            /** 008: the day's stored row (state, skipped meals); null = none. */
            val status: app.kalil.core.day.DayRowState?,
            /** Days back from today (0 = today). */
            val offset: Int = 0,
            /** T406: the day before's live entries (the "כמו אתמול" chip). */
            val yesterday: List<EntryWithItems> = emptyList(),
            /** DR-31: the 7 days ending on [day] (ml). */
            val week: List<Int> = emptyList(),
            /** T464: each live library food's portion names (a logged count shows its name only while listed). */
            val portions: Map<String, Set<String>> = emptyMap(),
            /** 012 T629 (A-20): My-foods meals' names (a logged meal's group label). */
            val mealNames: Map<String, String> = emptyMap(),
        ) {
            val waterMl: Int get() = water.sumOf { it.ml }
        }

        private fun build(
            d: DayData,
            profile: ProfileEntity?,
            history: List<app.kalil.data.entity.TargetHistoryEntity>,
            weightKg: Double?,
            windows: List<WindowSpec>,
            suggestLifeMode: Boolean = false,
            mealNudges: Boolean = true,
            sources: NextSources = NextSources(),
            yesterday: NextAction.Yesterday? = null,
        ): TodayUiState {
            val target = profile?.let { CurrentTarget.kcal(it, weightKg, d.day, history) } ?: 0
            val counted = d.entries.filter { it.counts }
            // BUG-075: rounded like the meal tray, the edit sheet and History — never cut (307.5 → 308, not 307).
            val eaten = counted.sumOf { it.kcal }.roundKcal()
            val bySlot = d.entries.groupBy { it.entry.mealSlot }
            // CR-09: a caloric drink's own food (from the drinks diary) counts its calories, but it isn't a meal — it
            // never marks a meal logged (meal states, the log ring, the next action). CR2-02: only while it is just the
            // drink (one item); a sandwich he added makes it a meal. CR2-01: a meal's plain water never makes its meal
            // a drink.
            val drinkFoods = d.water.mapNotNull { app.kalil.data.repo.FoodDrinkStep.ownFoodId(it) }.toSet()

            fun List<EntryWithItems>.meals() = filter {
                it.entry.id !in drinkFoods || !app.kalil.data.repo.FoodDrinkStep.drinkOnly(it.items)
            }
            val again = sameAsYesterday(d)
            val skipped = reading(d, windows).skipped
            val sections = windows.sortedBy { it.startMin }.map { w ->
                val entries = bySlot[w.slot].orEmpty()
                MealSectionUi(
                    w.slot,
                    w.startMin,
                    w.endMin,
                    TodayRules.slotState(w, d.minute, entries.meals().isNotEmpty() || w.slot in skipped),
                    entries.kcal(),
                    entries.ui(d),
                    yesterdayIds = again[w.slot].orEmpty(),
                    skipped = w.slot in skipped,
                )
            }
            val windowSlots = windows.map { it.slot }.toSet()
            val other = d.entries.filter { it.entry.mealSlot !in windowSlots }
            val otherSection = listOfNotNull(
                MealSectionUi(MealSlot.OTHER, null, null, SlotState.LOGGED, other.kcal(), other.ui(d))
                    .takeIf { other.isNotEmpty() },
            )
            // 008 A-4: a meal he said he didn't eat is answered too (no hero, no reminder, no snap chip).
            // T555 R2 (FR-E01, FR-E25): a photo he snapped for later is an entry — that meal is logged, as the card,
            // the meal reminder and the close-day list read it. Its kcal still waits (FR-E24).
            val loggedSlots = counted.meals().map { it.entry.mealSlot }.toSet() + skipped +
                d.entries.filter { it.waitingPhoto() }.map { it.entry.mealSlot }
            val passed = windows.filter { it.startMin <= d.minute }
            return TodayUiState(
                loading = false,
                day = d.day,
                energy = TodayRules.energy(target, eaten),
                pendingPhotos = d.entries.count { it.waitingPhoto() },
                proteinG = counted.sumOf { it.proteinG }.toInt(),
                proteinTargetG = profile?.proteinTargetG ?: 0,
                logRing = if (passed.isEmpty()) 0f else passed.count { it.slot in loggedSlots }.toFloat() / passed.size,
                waterRing = TodayRules.fraction(d.waterMl.toDouble(), profile?.waterGoalMl ?: 0),
                waterMl = d.waterMl,
                waterGoalMl = profile?.waterGoalMl ?: 0,
                waterEntries = drinkRows(d),
                weightKg = weightKg,
                nextAction = TodayRules.nextAction(
                    windows,
                    loggedSlots,
                    d.minute,
                    d.entries.meals().isNotEmpty(),
                    suggestLifeMode,
                    mealNudges,
                    sources,
                    yesterday,
                    dayClosed = reading(d, windows).state != null,
                ),
                meals = sections + otherSection,
                dayState = reading(d, windows).state,
                floorKcal = profile?.calorieFloorKcal ?: 0,
            )
        }

        private fun EntryWithItems.waitingPhoto() =
            app.kalil.core.day.DayState.waitingPhoto(entry.aiStatus, entry.photoPath != null)

        /** 008 A-4: the day read through the one rule — a meal with a live entry is never "skipped". */
        private fun reading(d: DayData, windows: List<WindowSpec>) =
            app.kalil.core.day.DayState.of(d.status, d.entries.map { it.dayEntry() }, windows, null, 0)

        /**
         * T406 (G19): per meal, yesterday's counted entries that have no live copy on the shown day yet — the chip
         * shows while this is not empty and hides once they are copied.
         */
        private fun sameAsYesterday(d: DayData): Map<MealSlot, List<String>> {
            val copied = d.entries.mapNotNull { it.entry.copiedFromId }.toSet()
            // 008 FR-E34 (A-12): estimates are never repeated.
            return d.yesterday.filter { it.counts && it.entry.id !in copied && it.entry.source != FoodSource.ESTIMATE }
                .sortedBy { it.entry.loggedAt }
                .groupBy({ it.entry.mealSlot }, { it.entry.id })
        }

        /**
         * T406 "כמו אתמול": yesterday's meal copied into the shown day, same meal; one Undo removes the copies. CR-02:
         * idempotent — once per showing of the chip (copyOnce), never while a copy is being written.
         */
        fun sameAsYesterday(slot: MealSlot) {
            val s = state.value
            val ids = s.meals.firstOrNull { it.slot == slot }?.yesterdayIds.orEmpty().ifEmpty { return }
            val action = "same-as-yesterday:${showingId()}:$slot"
            guarded("same-as-yesterday:$slot") {
                val day = java.time.LocalDate.parse(s.day)
                food.copyOnce(action, ids, app.kalil.core.food.CopyPlan.Target(day, slot))?.let(undoEvents::emit)
            }
        }

        private val _usualChips = kotlinx.coroutines.flow.MutableStateFlow<UsualChipsUi?>(null)

        /** 006 T506 (FR-B13, A-11): up to 3 "usual now" chips for the meal in state NOW; recomputed on resume only. */
        val usualChips: StateFlow<UsualChipsUi?> = _usualChips

        /** 006 A-16: the language on screen (bank names, the name a promoted food keeps). */
        @Volatile private var hebrew = false

        fun setHebrew(on: Boolean) {
            hebrew = on
        }

        /** A-11: on resume — the meal in state NOW today; the screen applies [TodayRules.usualChips] as it draws. */
        fun refreshUsualChips() = viewModelScope.launch {
            val source = usualNow ?: return@launch
            val s = state.first { !it.loading }
            val meal = s.meals.firstOrNull { it.state == SlotState.NOW }
            if (s.dayOffset != 0 || meal == null) {
                _usualChips.value = null
                return@launch
            }
            val picks = runCatching { source.picks(meal.slot, USUAL_CHIPS) }.getOrDefault(emptyList())
            _usualChips.value = UsualChipsUi(meal.slot, picks.mapNotNull { chip(it) })
        }

        private suspend fun chip(u: app.kalil.food.UsualFood): UsualChip? = when (u) {
            is app.kalil.food.UsualFood.Mine -> {
                val kcal = app.kalil.ui.add.AddFoodViewModel.rowKcal(u.food, library.usual(u.food)) ?: return null
                UsualChip(u.food.id, u.food.name, kcal.roundKcal(), u)
            }
            is app.kalil.food.UsualFood.Basic -> {
                val f = app.kalil.food.BankFoods.transient(u.food, hebrew)
                val kcal = app.kalil.ui.add.AddFoodViewModel.rowKcal(f, app.kalil.food.MyFoods.usual(f)) ?: return null
                UsualChip(u.food.link, f.name, kcal.roundKcal(), u)
            }
        }

        /** FR-B13: a chip logs its usual amount into that meal in one tap (Undo in the snackbar, P9). */
        fun logUsualChip(chip: UsualChip) {
            val slot = _usualChips.value?.slot ?: return
            guarded("usual-chip:${chip.key}") {
                when (val f = chip.food) {
                    is app.kalil.food.UsualFood.Mine -> library.quickLog(f.food.id, slot)
                    is app.kalil.food.UsualFood.Basic -> library.quickLogBank(f.food, hebrew, slot)
                }?.let(undoEvents::emit)
            }
        }

        private var lastDismissed: String? = null

        /** A-10: ⋮ / TalkBack "אל תציע" on a chip — gone from the row; the snackbar offers Undo. */
        fun dismissUsualChip(chip: UsualChip) = viewModelScope.launch {
            val id = when (val f = chip.food) {
                is app.kalil.food.UsualFood.Mine -> f.food.id
                is app.kalil.food.UsualFood.Basic -> f.food.id
            }
            deviceLocal?.setDismissed(id, true)
            lastDismissed = id
            _usualChips.update { u -> u?.copy(chips = u.chips.filterNot { it.key == chip.key }) }
            _notices.tryEmit(TodayNotice.USUAL_DISMISSED)
        }

        fun undoUsualDismiss() = viewModelScope.launch {
            lastDismissed?.let { deviceLocal?.setDismissed(it, false) }
            lastDismissed = null
            refreshUsualChips()
        }

        /** 008 FR-E09: Today's footer „פתח מחדש“ — no state, the skipped meals kept; Undo. */
        fun reopenDay() = viewModelScope.launch {
            val day = state.value.day.takeIf { it.isNotEmpty() } ?: return@launch
            val event = dayStatus.oneChange {
                app.kalil.food.UndoEvent.DayChanged(day, dayStatus.reopen(day), app.kalil.food.DayChange.REOPENED)
            }
            undoEvents.emit(event)
        }

        /** 008 FR-E08: the meal card's „לא אכלת · בטל“ — the skip goes; Undo puts it back. */
        fun unskip(slot: MealSlot) = viewModelScope.launch {
            val day = state.value.day.takeIf { it.isNotEmpty() } ?: return@launch
            val event = dayStatus.oneChange {
                val before = dayStatus.unskip(day, setOf(slot))
                app.kalil.food.UndoEvent.DayChanged(day, before, app.kalil.food.DayChange.UNSKIPPED, setOf(slot))
            }
            undoEvents.emit(event)
        }

        /** +250 from the tile, the next-action card and the capture sheet (T062): a glass of water, undoable. */
        fun addWater(ml: Int) = addDrink(app.kalil.core.food.DrinkCatalog.WATER, ml, "")

        /**
         * T414a/b: one drink (a cup, "+ last", "other…") — on [day] (an earlier day, from the drinks sheet) or now.
         * FT-06 (P9): a repeat is logged at once, with Undo — never a "log again?" question.
         */
        fun addDrink(drink: String, ml: Int, name: String, day: String? = null) = viewModelScope.launch {
            if (ml !in 1..WaterRepository.MAX_ML_PER_ENTRY) return@launch
            val request = app.kalil.data.repo.DrinkRequest(drink, ml, name, day = day, catalog = catalog())
            (food.logDrink(request) as? app.kalil.data.repo.DrinkOutcome.Logged)?.let { undoEvents.emit(it.undo) }
        }

        private suspend fun catalog() = settings.drinkCatalog()

        /** Swipe or the editor's Delete in the drinks timeline (T414c): the drink and its linked food go together. */
        fun removeWater(id: String) = viewModelScope.launch {
            food.deleteDrink(id)?.let(undoEvents::emit)
        }

        /**
         * T414a "−": removes the shown day's newest drink (the top of the timeline), with Undo. The rows come
         * ordered by time; the minute of day can't order them — 00:30 is after 23:00 on the same logical day
         * (BUG-028).
         */
        fun removeLastDrink() {
            state.value.waterEntries.lastOrNull()?.let { removeWater(it.id) }
        }

        /** T414c: the timeline editor's save — type, amount, time (null = kept); its linked food follows (G13). */
        fun editDrink(id: String, drink: String, ml: Int, name: String, minute: Int?) = viewModelScope.launch {
            if (ml !in 1..WaterRepository.MAX_ML_PER_ENTRY) return@launch
            val time = minute?.let { java.time.LocalTime.of(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR) }
            food.editDrink(id, app.kalil.data.repo.DrinkEdit(drink, ml, name, time, catalog()))?.let(undoEvents::emit)
        }

        /** T414a: his edited cups (name, drink, size, order, hidden). */
        fun saveCups(cups: List<app.kalil.core.food.Cup>) = viewModelScope.launch { settings.setCups(cups) }

        /** T414c: the shown day's drinks, each with its linked food's kcal (G13). */
        private fun drinkRows(d: DayData): List<WaterItem> = d.water.map { w ->
            val min = LogicalDay.minuteOfDay(w.loggedAt, w.tzOffsetMin)
            // T420b: a Claude drink item owns its drink — its own kcal, not the whole meal's. CR2-01: a meal's plain
            // water has none.
            val owner = app.kalil.data.repo.FoodDrinkStep.ownFoodId(w) ?: w.foodEntryId?.takeIf { w.foodItemId != null }
            val entry = owner?.let { id -> d.entries.firstOrNull { it.entry.id == id } }
            // CR3-08: a drinks-diary drink whose own item he removed (an orphan) has no calories of its own — never
            // the rest of its former food (his sandwich).
            val orphan = w.foodItemId == null &&
                entry != null &&
                app.kalil.data.repo.FoodDrinkStep.ownItem(entry.items) == null
            val kcal = when {
                w.foodItemId != null -> entry?.items?.firstOrNull { it.id == w.foodItemId }?.kcal ?: entry?.kcal ?: 0.0
                orphan -> 0.0
                else -> entry?.kcal ?: 0.0
            }
            val time = "%02d:%02d".format(min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)
            WaterItem(w.id, time, w.ml, w.drink, kcal.roundKcal(), min)
        }

        private fun List<EntryWithItems>.kcal() = filter { it.counts }.sumOf { it.kcal }.roundKcal()

        private fun List<EntryWithItems>.ui(d: DayData) =
            sortedBy { it.entry.loggedAt }.map { e ->
                val single = e.items.singleOrNull()
                val group = groupOf(e, d.mealNames)
                EntryUi(
                    // 012 T629 (FR-W50): a meal of several items lists them (rows keyed by item id, A-9).
                    items = e.items.takeIf { it.size > 1 }?.sortedBy { it.createdAt }
                        ?.map { it.ui(d.portions) }.orEmpty(),
                    group = group.first,
                    groupName = group.second,
                    qty = single?.qty,
                    // T464: a portion name that left its food (or has no food) reads "serving"; the grams stay.
                    unit = single?.let {
                        app.kalil.core.food.PortionLabel.shown(it.unit, it.libraryFoodId?.let(d.portions::get))
                    },
                    grams = single?.grams,
                    itemCount = e.items.size,
                    id = e.entry.id,
                    name = e.items.joinToString(" + ") { it.name }.ifBlank { e.entry.note.orEmpty() },
                    needsReview = !e.counts,
                    kcal = e.kcal.roundKcal(),
                    proteinG = e.proteinG.toInt(),
                    carbsG = e.carbsG.toInt(),
                    fatG = e.fatG.toInt(),
                    photoPath = e.entry.photoPath,
                    time = LogicalDay.minuteOfDay(e.entry.loggedAt, e.entry.tzOffsetMin).let {
                        "%02d:%02d".format(it / MINUTES_PER_HOUR, it % MINUTES_PER_HOUR)
                    },
                    badge = when {
                        // 008 FR-E22 (D-75): PENDING and FAILED are one job — a photo waiting for details.
                        e.entry.aiStatus in app.kalil.core.day.DayState.PHOTO_WAITING ->
                            EntryBadge.PENDING
                        e.entry.aiStatus == AiStatus.PROPOSED -> EntryBadge.REVIEW
                        e.entry.loggedAt > clock.nowMillis() -> EntryBadge.PLANNED // G19: copied ahead, not eaten yet
                        e.entry.source == FoodSource.ESTIMATE -> EntryBadge.ESTIMATE // 008 FR-E35
                        e.entry.source == FoodSource.CLAUDE -> EntryBadge.CLAUDE // T420b C-13, DR-B01
                        e.items.any { it.origin == ItemOrigin.AI } -> EntryBadge.AI
                        else -> EntryBadge.NONE
                    },
                )
            }

        private fun app.kalil.data.entity.FoodItemEntity.ui(portions: Map<String, Set<String>>) = ItemUi(
            id = id,
            name = name,
            kcal = kcal.roundKcal(),
            proteinG = proteinG.toInt(),
            carbsG = carbsG.toInt(),
            fatG = fatG.toInt(),
            qty = qty,
            unit = app.kalil.core.food.PortionLabel.shown(unit, libraryFoodId?.let(portions::get)),
            grams = grams,
        )

        /** 012 T629 (A-20): Claude → „מ-Claude“; a copy → „הועתק“; a My-foods meal → its name; else the time only. */
        private fun groupOf(e: EntryWithItems, mealNames: Map<String, String>): Pair<GroupKind, String?> {
            val meal = e.items.map { it.libraryFoodId }.distinct().singleOrNull()?.let(mealNames::get)
            return when {
                e.entry.source == FoodSource.CLAUDE || e.entry.claudeRef != null -> GroupKind.CLAUDE to null
                e.entry.copiedFromId != null -> GroupKind.COPIED to null
                e.entry.source == FoodSource.LIBRARY && meal != null -> GroupKind.MEAL to meal
                else -> GroupKind.TIME to null
            }
        }

        companion object {
            /** 006 FR-B13: at most this many chips under a meal. */
            const val USUAL_CHIPS = 3

            private const val TICK_MILLIS = 60_000L

            /**
             * How far back ‹ and History's calendar reach (T416, L9: was a week). Ten years = any day he has logged;
             * the bound only keeps the calendar's month paging finite.
             */
            const val MAX_DAYS_BACK = 3653
            private const val END_OF_DAY = 24 * 60 - 1
            private const val MINUTES_PER_HOUR = 60
            private const val STOP_TIMEOUT = 5_000L
            private const val WEEK_DAYS = 7L
            private const val USUAL_MS = app.kalil.core.food.DrinkCups.USUAL_DAYS * 24 * 60 * 60_000
        }
    }

/**
 * G18 / SM-F-12: the day Today shows, as a date (null = today) — never "n days back", so a shown day doesn't shift
 * at the 04:00 rollover. It belongs to the app, not to Today's screen: MainActivity reports start/stop, so the
 * reset works whatever screen was open. Back to today after ≥ 30 min in the background, or when the logical day
 * changes; otherwise the chosen date stays.
 */
@javax.inject.Singleton
class SelectedDay
    @Inject
    constructor(private val clock: DayClock) {
        /** The chosen [day], and the logical day [on] which it was chosen. */
        data class Pick(val day: java.time.LocalDate, val on: java.time.LocalDate)

        private val _picks = kotlinx.coroutines.flow.MutableStateFlow<Pick?>(null)
        val picks: StateFlow<Pick?> = _picks

        private var stoppedAt: Long? = null

        /**
         * The day to show when the logical day is [today]; null = today (a pick from an earlier day is over). CR-07:
         * up to a week ahead too, where planned meals are (G19).
         */
        fun shown(today: java.time.LocalDate): java.time.LocalDate? = shownOf(_picks.value, today)

        private fun shownOf(pick: Pick?, today: java.time.LocalDate): java.time.LocalDate? =
            pick?.takeIf { it.on == today && it.day != today && it.day <= latest(today) }?.day

        fun previous(today: java.time.LocalDate) = step(today, -1)

        fun next(today: java.time.LocalDate) = step(today, 1)

        /**
         * One day back or ahead of the day shown NOW, read and written in one atomic step: two quick taps that both
         * waited for "today" (a suspend read) can't both start from the same day and land on one (TodayViewModelTest).
         */
        private fun step(today: java.time.LocalDate, days: Long) =
            _picks.update { p -> pickOf(today, (shownOf(p, today) ?: today).plusDays(days)) }

        fun toToday() {
            _picks.value = null
        }

        /** T416: History's calendar / day list opens [day] on Today; today = today, a null pick. */
        fun jumpTo(day: java.time.LocalDate, today: java.time.LocalDate) = pick(today, day)

        /** Clamped to [oldest back, a week ahead]; today itself = null. */
        private fun pick(today: java.time.LocalDate, day: java.time.LocalDate) {
            _picks.value = pickOf(today, day)
        }

        private fun pickOf(today: java.time.LocalDate, day: java.time.LocalDate): Pick? {
            val oldest = today.minusDays(TodayViewModel.MAX_DAYS_BACK.toLong())
            val clamped = day.coerceIn(oldest, latest(today))
            return clamped.takeIf { it != today }?.let { Pick(it, today) }
        }

        private fun latest(today: java.time.LocalDate) = app.kalil.core.history.MonthGrid.latest(today)

        fun onAppStop() {
            stoppedAt = clock.nowMillis()
        }

        fun onAppStart() {
            val at = stoppedAt ?: return
            stoppedAt = null
            if (clock.nowMillis() - at >= RESET_AFTER_MS) toToday()
        }

        companion object {
            /** G18: 30 minutes in the background. */
            const val RESET_AFTER_MS = 30 * 60_000L
        }
    }

/**
 * SM-F-13: off-schedule check-ins wait in line instead of overwriting each other; each is re-checked (live, not yet
 * answered) when it comes up and when it is answered, so an undone meal is never asked about or written.
 */
class CheckInQueue(private val needsCheckIn: suspend (String) -> Boolean) {
    private val _head = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val head: StateFlow<String?> = _head
    private val waiting = ArrayDeque<String>()

    suspend fun offer(entryId: String) {
        if (entryId == _head.value || entryId in waiting || !needsCheckIn(entryId)) return
        if (_head.value == null) _head.value = entryId else waiting.addLast(entryId)
    }

    /** The shown entry, if it still needs its answer; the next live one comes up either way. */
    suspend fun answer(): String? {
        val id = _head.value ?: return null
        val live = needsCheckIn(id)
        _head.value = null
        while (waiting.isNotEmpty()) {
            val next = waiting.removeFirst()
            if (needsCheckIn(next)) {
                _head.value = next
                break
            }
        }
        return id.takeIf { live }
    }

    /** After an Undo: the shown meal is gone → the next one comes up. */
    suspend fun refresh() {
        if (_head.value?.let { !needsCheckIn(it) } == true) answer()
    }
}
