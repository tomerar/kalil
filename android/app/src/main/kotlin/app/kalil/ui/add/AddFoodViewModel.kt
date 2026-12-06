package app.kalil.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.search.FoodSearch
import app.kalil.core.food.search.SearchFood
import app.kalil.core.food.search.UsualNow
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.local.DeviceLocalStore
import app.kalil.data.repo.DayClock
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogOutcome
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount
import app.kalil.food.FoodBank
import app.kalil.food.LibraryRepository
import app.kalil.food.MyFoods
import app.kalil.food.RepeatYesterday
import app.kalil.food.UndoEvents
import app.kalil.food.UsualFood
import app.kalil.food.UsualNowSource
import app.kalil.ui.library.AmountDraft
import app.kalil.ui.library.AmountStep
import app.kalil.ui.library.FoodValuesSource
import app.kalil.ui.library.amountStep
import app.kalil.ui.library.usualStep
import app.kalil.ui.library.valuesSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 006 T504 (FR-B10, A-27): what a row's "+" logs and its kcal — the row's text and its "+" use the same `usual()`. */
data class PickAmount(val amount: FoodAmount, val kcal: Double)

/**
 * 006 A-2: a row of Add food — one of his foods, or a bank food whose [entity] is its transient definition (nothing is
 * saved until he logs it).
 */
sealed interface FoodPick {
    val key: String
    val entity: LibraryFoodEntity

    data class Library(override val entity: LibraryFoodEntity) : FoodPick {
        override val key: String get() = entity.id
    }

    data class Bank(val food: BankFood, override val entity: LibraryFoodEntity) : FoodPick {
        override val key: String get() = food.link
    }
}

data class AddFoodUiState(
    val query: String = "",
    /** null = automatic (by meal window). */
    val slot: MealSlot? = null,
    val favorites: List<LibraryFoodEntity> = emptyList(),
    val recents: List<LibraryFoodEntity> = emptyList(),
    /** 006: his foods matching the query ("שלך"). */
    val results: List<LibraryFoodEntity> = emptyList(),
    /** T407: the amount step of the tapped food (null = closed). */
    val step: AmountStep? = null,
    /** 007 FR-M07 (A-4, A-14): the query is calories — the first row „רשום N קק״ל“; null = not a number. */
    val quick: Int? = null,
    /** 007 FR-M21 (A-13): the filter while typing („הכל · שלך · ארוחות ומתכונים · בסיסי“). */
    val filter: AddFilter = AddFilter.ALL,
    /** 007 FR-M20: section 2 „שלך“ — ★ first by use, then recents, at most 10, none already under usual now. */
    val mine: List<LibraryFoodEntity> = emptyList(),
    /** 007 FR-M10 (A-31): the one-time "type calories in the search" hint, on this showing only. */
    val hint: Boolean = false,
    /** T408: an earlier day the food goes to (yyyy-MM-dd); null = now. */
    val day: String? = null,
    /** 006 FR-B05: "עכשיו בדרך כלל" before typing (up to 6, his foods first, then bank basics on a fresh install). */
    val usual: List<FoodPick> = emptyList(),
    /** 006 FR-B04: bank foods matching the query ("בסיסי", at most 8) and how many more "עוד" shows. */
    val bank: List<FoodPick.Bank> = emptyList(),
    val moreBank: Int = 0,
    /** 006 FR-B10: each listed row's usual amount and kcal, by [FoodPick.key] / library id. */
    val amounts: Map<String, PickAmount> = emptyMap(),
    /** 006 A-10: the food just dismissed ("won't be suggested · Undo"). */
    val dismissed: String? = null,
    /** 006 T509: the amount step is for a bank food (logging it promotes it). */
    val stepBank: BankFood? = null,
    /** 006 T509 / FR-B11: where the amount step's values come from (a bank food, promoted or not); null = no line. */
    val stepSource: app.kalil.ui.library.FoodValuesSource? = null,
    /** 006 T505 (A-13): "כמו אתמול" — row 1 of usual now (it counts toward the 6). */
    val repeat: RepeatYesterday? = null,
)

/** 007 FR-M21 (A-13): Add food's filters while typing. */
enum class AddFilter { ALL, YOURS, MEALS, BASICS }

/**
 * Add Food hub (T037, T407): favorites (top 8), recents, search, methods. A tap on a food opens its amount step with
 * the usual amount (G23); the row's "+" logs that amount in one tap; quick calories at the top. On an earlier day
 * (T408) everything lands on that day.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("TooManyFunctions") // the hub's actions: search, usual now, the amount step, quick kcal, dismiss
class AddFoodViewModel
    @Inject
    constructor(
        private val handle: SavedStateHandle,
        private val library: LibraryRepository,
        private val undo: UndoEvents,
        private val food: FoodRepository,
        private val bankSource: FoodBank,
        private val usualSource: UsualNowSource,
        private val local: DeviceLocalStore,
        journal: app.kalil.data.journal.ChangeJournalRepository,
    ) : ViewModel() {
        // V2-01: what he typed survives process death like the fields showing it (their rememberSaveable).
        private val query = MutableStateFlow(handle.get<String>(QUERY).orEmpty())
        private val slot = MutableStateFlow(
            handle.get<String>("slot")?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
        )
        private val day: String? = handle.get<String>("day")
        private val step = MutableStateFlow<AmountStep?>(null)
        private val stepBank = MutableStateFlow<BankFood?>(null)
        private val stepSource = MutableStateFlow<FoodValuesSource?>(null)
        private val allBank = MutableStateFlow(false)

        /** A-13: kept with the query (process death), reset when the screen closes (a new view model). */
        private val filter = MutableStateFlow(
            handle.get<String>(FILTER)?.let { f -> AddFilter.entries.firstOrNull { it.name == f } } ?: AddFilter.ALL,
        )
        private val hint = MutableStateFlow(false)
        private val usualFoods = MutableStateFlow<List<UsualFood>>(emptyList())
        private val repeat = MutableStateFlow<RepeatYesterday?>(null)
        private val dismissedName = MutableStateFlow<String?>(null)
        private var lastDismissed: String? = null

        /** 006 A-16: the app's language now (the route sets it): bank names, and the name a promoted food keeps. */
        private val hebrew = MutableStateFlow(false)

        /**
         * 011 T609: how many logs this flow made — the screen stays (FR-H30); each one clears the search.
         * F1-35a (H3-4): kept with the query (process death) — the field's saved „cleared at“ mark compares against it.
         */
        private val _logged = MutableStateFlow(handle.get<Int>(LOGGED) ?: 0)
        val logged: StateFlow<Int> = _logged

        /** FR-H33: „כמו אתמול“ logs a whole meal and leaves, as 1.8 did. */
        private val _leave = MutableStateFlow(false)
        val leave: StateFlow<Boolean> = _leave

        /** 011 T609 (A-28): the meal tray — what this flow added, rebuilt from the database after process death. */
        val flow = AddFlow(handle, food, journal, viewModelScope, slot, day)

        /** FR-M15: „שמור לאוכל שלי“ from the tray after quick calories — the one save writer (with its clash ask). */
        val saves = app.kalil.ui.today.TodaySaves(library, viewModelScope) {}

        private val bankFoods = flow { emit(bankSource.foods()) }

        /** A-6: the index is rebuilt off the main thread when his library changes; a query is then cheap. */
        private val index = combine(library.observeMyFoods(), bankFoods, ::Pair).mapLatest { (mine, bank) ->
            withContext(Dispatchers.Default) { FoodSearch(mine.map(::searchFood), bank) } // the database read stays put
        }

        private data class Found(val yours: List<String>, val bank: List<BankFood>, val more: Int)

        private val found = combine(index, query, allBank, filter, ::Quad).mapLatest { input ->
            val ix = input.a
            val q = input.b
            val all = input.c
            val f = input.d
            if (q.isBlank()) {
                Found(emptyList(), emptyList(), 0)
            } else {
                // A-13: „בסיסי“ = the bank only, uncapped; „שלך“ / „ארוחות ומתכונים“ = his rows only.
                val limit = if (all || f == AddFilter.BASICS) Int.MAX_VALUE else FoodSearch.BANK_SHOWN
                val r = withContext(Dispatchers.Default) { ix.search(q, System.currentTimeMillis(), limit) }
                when (f) {
                    AddFilter.ALL -> Found(r.yours, r.bank, r.moreBank)
                    AddFilter.BASICS -> Found(emptyList(), r.bank, 0)
                    AddFilter.YOURS, AddFilter.MEALS -> Found(r.yours, emptyList(), 0)
                }
            }
        }

        private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

        private val lists = combine(
            library.observeFavorites(),
            library.observeRecents(),
            library.observeMyFoods(),
            found,
        ) { fav, rec, mine, f ->
            val byId = mine.associateBy { it.id }
            val yours = f.yours.mapNotNull { byId[it] }.let { list ->
                if (filter.value == AddFilter.MEALS) list.filter { it.isMeal || it.totalGrams != null } else list
            }
            Lists(fav.take(FAVORITES_SHOWN), rec, yours, f.bank, f.more)
        }

        private data class Lists(
            val favorites: List<LibraryFoodEntity>,
            val recents: List<LibraryFoodEntity>,
            val yours: List<LibraryFoodEntity>,
            val bank: List<BankFood>,
            val more: Int,
        )

        private val shown = combine(lists, usualFoods, hebrew) { l, u, he ->
            val usual = u.map { pick(it, he) }
            // FR-M20: section 2 „שלך“ = ★ first (by use), then recents — at most 10, none already in usual now.
            val usualIds = usual.map { it.entity.id }.toSet()
            val mine = (l.favorites.sortedByDescending { it.useCount } + l.recents)
                .distinctBy { it.id }.filterNot { it.id in usualIds }.take(MINE_SHOWN)
            Shown(
                l.copy(
                    recents = l.recents.filterNot {
                        it.id in usualIds
                    },
                ),
                usual,
                l.bank.map { bankPick(it, he) },
                mine,
            )
        }.mapLatest { s -> s.copy(amounts = amounts(s)) }

        private data class Shown(
            val lists: Lists,
            val usual: List<FoodPick>,
            val bank: List<FoodPick.Bank>,
            val mine: List<LibraryFoodEntity> = emptyList(),
            val amounts: Map<String, PickAmount> = emptyMap(),
        )

        val state: StateFlow<AddFoodUiState> = combine(
            combine(query, slot, filter, hint) { q, s, f, h -> Quad(q, s, f, h) },
            shown,
            step,
            stepBank,
            combine(dismissedName, repeat, stepSource, ::Triple),
        ) { head, sh, st, sb, (dn, rp, src) ->
            val q = head.a
            AddFoodUiState(
                q,
                head.b,
                sh.lists.favorites,
                sh.lists.recents,
                sh.lists.yours,
                st,
                app.kalil.core.food.search.QuickQuery.kcal(q),
                head.c,
                sh.mine,
                head.d,
                day,
                usual = sh.usual,
                bank = sh.bank,
                moreBank = sh.lists.more,
                amounts = sh.amounts,
                dismissed = dn,
                stepBank = sb,
                stepSource = src,
                repeat = rp,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            AddFoodUiState(
                query = query.value,
                slot = slot.value,
                quick = app.kalil.core.food.search.QuickQuery.kcal(query.value),
                filter = filter.value,
                day = day,
            ),
        )

        /** The one running "usual now" computation (T511: a newer slot cancels it). */
        internal var usualJob: Job? = null
            private set

        init {
            // 007 A-11: no "by the time" — the picker opens on the "+" meal, else the clock's (OTHER outside windows).
            viewModelScope.launch {
                if (slot.value == null) {
                    runCatching { library.preselect(null, day) }.getOrNull()?.let { s ->
                        if (slot.value == null) onSlot(s)
                    }
                }
            }
            refreshUsual()
            // A-31: the hint shows once per install, the first time Add food opens.
            viewModelScope.launch { hint.value = runCatching { local.takeAddFoodHint() }.getOrDefault(false) }
            // F1-13 (ux §9): a log saved on a step of this flow (manual, barcode, My foods, the label, review) returns
            // to the tray. The step's Undo offer says what it wrote; the one already offered before this flow is not
            // the flow's, and this screen's own logs are in the tray already.
            viewModelScope.launch {
                val before = undo.flow.replayCache.lastOrNull()
                undo.flow.collect { e -> if (e !== before && e is app.kalil.food.UndoEvent.Logged) flow.fromStep(e) }
            }
        }

        /** FR-M21: a filter chip while typing (A-13). */
        fun onFilter(f: AddFilter) {
            filter.value = f
            handle[FILTER] = f.name
        }

        fun setHebrew(on: Boolean) {
            hebrew.value = on
        }

        /** A-11 (as on Today): suggestions are computed when the screen opens or resumes, never while he looks. */
        fun refreshUsual() {
            usualJob?.cancel() // T511: a stale slot's result never lands after the new one
            usualJob = viewModelScope.launch {
                // A-13: yesterday only, on today (an earlier day's sheet adds to that day, no repeat row)
                val again = if (day ==
                    null
                ) {
                    runCatching { usualSource.repeatYesterday(slot.value) }.getOrNull()
                } else {
                    null
                }
                val limit = UsualNow.SHOWN - if (again != null) 1 else 0
                val picks = runCatching { usualSource.picks(slot.value, limit) }.getOrDefault(emptyList())
                ensureActive() // runCatching swallowed a cancellation: write nothing
                usualFoods.value = picks
                repeat.value = again
            }
        }

        fun onQuery(q: String) {
            query.value = q
            handle[QUERY] = q
            if (q.isBlank()) allBank.value = false
        }

        fun onSlot(s: MealSlot?) {
            slot.value = s
            handle["slot"] = s?.name // SM-F-10: the chosen meal survives process death
            refreshUsual() // A-9: the slot is the chip he chose
        }

        /** FR-B04: "עוד" — every bank match. */
        fun showAllBank() {
            allBank.value = true
        }

        /**
         * One log per id: made once and kept in the saved state (SM-F-05), so a retry or a process death never logs
         * twice; 011 T609: a new one after each log, as the flow stays open for the next item.
         */
        private var entryId: String = handle.get<String>(ENTRY_ID) ?: DayClock.newId().also { handle[ENTRY_ID] = it }

        /** The rows whose "+" is saving now; [writes] lets one write run at a time. */
        private val saving = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val writes = kotlinx.coroutines.sync.Mutex()

        /** T407 "+": [foodId] at its usual amount, in one tap (a double tap logs once). */
        fun log(foodId: String) = once(foodId) { library.quickLog(foodId, slot.value, entryId, day) }

        /** 006: "+" on any row — his food, or a bank food (its first log makes it his, A-2). */
        fun logPick(p: FoodPick) = when (p) {
            is FoodPick.Library -> log(p.entity.id)
            is FoodPick.Bank -> once(p.key) { library.quickLogBank(p.food, hebrew.value, slot.value, entryId, day) }
        }

        /** T407: a tap on a food opens the amount step with its usual amount, in the unit he used last. */
        fun open(f: LibraryFoodEntity) {
            stepBank.value = null
            stepSource.value = null
            step.value = usualStep(f, MyFoods.usual(f))
            viewModelScope.launch {
                // FR-B11 (T511): a promoted food still shows where its values come from ("Your values" once edited)
                val src = MyFoods.bankLink(f)?.let { valuesSource(f, bankSource.byId(it)) }
                stepSource.update { s -> if (step.value?.food?.id == f.id) src else s }
                val usual = library.usual(f) // in the unit of his last item ("2 slices")
                step.update { s -> if (s?.food?.id == f.id && s.draft == s.usual) usualStep(f, usual) else s }
            }
        }

        /** 006 A-2: a bank food's amount step runs on its transient definition; nothing is saved before Log. */
        fun openPick(p: FoodPick) = when (p) {
            is FoodPick.Library -> open(p.entity)
            is FoodPick.Bank -> {
                stepBank.value = p.food
                stepSource.value = if (p.food.usda) FoodValuesSource.USDA else FoodValuesSource.MOH
                step.value = usualStep(p.entity, MyFoods.usual(p.entity))
            }
        }

        fun onDraft(draft: AmountDraft) = step.update { s -> s?.let { amountStep(it.food, draft, it.usual) } }

        fun dismissStep() {
            step.value = null
            stepBank.value = null
            stepSource.value = null
        }

        /** The amount step's Log (2nd tap; a bank food's 3rd from the meal header). */
        fun logStep() {
            val s = step.value ?: return
            val amount = s.draft.amount()?.takeUnless { s.overCap } ?: return // F1-24: within the caps
            val bank = stepBank.value
            once(bank?.link ?: s.food.id) {
                if (bank != null) {
                    library.logBank(bank, hebrew.value, amount, slot.value, entryId, day)
                } else {
                    library.logMyFood(s.food.id, amount, slot.value, entryId, day)
                }
            }
        }

        /**
         * 006 T505 (FR-B06, A-13): repeats yesterday's meal into this one, once per showing of the sheet — the same
         * `copyOnce` as Today's "כמו אתמול" chip, action `usual-repeat:<showingId>:<slot>`; one Undo removes the
         * copies.
         */
        fun repeatYesterday() {
            val r = repeat.value ?: return
            once(REPEAT_KEY) {
                // F1-22 (H2-7): read when the sheet opened — on a new day since (04:00) the row is read again and
                // nothing is copied (never the day before yesterday onto yesterday).
                val now = usualSource.repeatYesterday(r.slot)
                if (now?.today != r.today) {
                    repeat.value = now
                    return@once null
                }
                val action = "usual-repeat:$entryId:${r.slot}"
                val target = app.kalil.core.food.CopyPlan.Target(java.time.LocalDate.parse(r.today), r.slot)
                food.copyOnce(action, r.entryIds, target)?.also { undo.emit(it) }?.also { _leave.value = true }
            }
        }

        /** A-10: ⋮ "אל תציע" — hidden from usual now until he restores it; Undo for 6 s (P9). */
        fun dismiss(p: FoodPick) = viewModelScope.launch {
            val id = dismissId(p)
            local.setDismissed(id, true)
            lastDismissed = id
            usualFoods.update { list -> list.filterNot { dismissId(it) == id } }
            dismissedName.value = p.entity.name
        }

        fun undoDismiss() = viewModelScope.launch {
            lastDismissed?.let { local.setDismissed(it, false) }
            lastDismissed = null
            dismissedName.value = null
            refreshUsual()
        }

        fun dismissShown() {
            dismissedName.value = null
        }

        /**
         * T407 / 007 FR-M07 quick calories (US-L4): the query is a number („רשום N קק״ל“) — kcal only, logged as one
         * item named [name]; never saved as a food (A-34). The Undo snackbar may offer „שמור לאוכל שלי“ (T525).
         */
        fun logQuickKcal(name: String) {
            val kcal = app.kalil.core.food.search.QuickQuery.kcal(query.value)?.toDouble()
                ?.takeIf { it > 0 && it <= NutritionValidator.MAX_KCAL_PER_ITEM } ?: return
            val item = NewItem(name, null, kcal, 0.0, 0.0, 0.0, ItemOrigin.MANUAL)
            // A-16 → 011 T609: the tray's line 2 offers „שמור לאוכל שלי“ (Today no longer gets a quick snackbar).
            once(QUICK_KEY, quickKcal = kcal) {
                food.log(LogRequest(FoodSource.MANUAL, listOf(item), slot.value, day = day, entryId = entryId))
            }
        }

        private fun pick(u: UsualFood, hebrew: Boolean): FoodPick = when (u) {
            is UsualFood.Mine -> FoodPick.Library(u.food)
            is UsualFood.Basic -> bankPick(u.food, hebrew)
        }

        private fun bankPick(b: BankFood, hebrew: Boolean) = FoodPick.Bank(b, BankFoods.transient(b, hebrew))

        /** A-27: one batch query for the last units of every listed food; then the same `usual()` as "+". */
        private suspend fun amounts(s: Shown): Map<String, PickAmount> {
            val mine = (
                s.lists.favorites + s.lists.recents + s.lists.yours + s.mine +
                    s.usual.filterIsInstance<FoodPick.Library>().map { it.entity }
            ).distinctBy { it.id }
            // only the row text's unit: a failed read shows the amount by weight, never breaks the hub
            val units = runCatching { library.lastUnits(mine.map { it.id }) }.getOrDefault(emptyMap())
            val rows = mine.map { it.id to it to MyFoods.usual(it, units[it.id]) } +
                (s.usual.filterIsInstance<FoodPick.Bank>() + s.bank).map {
                    it.key to it.entity to
                        MyFoods.usual(it.entity)
                }
            return rows.mapNotNull { (keyed, amount) ->
                val (key, f) = keyed
                rowKcal(f, amount)?.let { key to PickAmount(amount, it) }
            }.toMap()
        }

        /**
         * One "+" (FR-H31). A double tap of the same row logs once; another row's "+" tapped meanwhile waits its turn
         * (011 review R15) — each write then has its own id, rotated after the one before it was saved.
         */
        private fun once(key: String, quickKcal: Double? = null, write: suspend () -> Any?) = viewModelScope.launch {
            if (key in saving || _leave.value) return@launch // a double tap logs once
            saving += key
            try {
                writes.withLock { if (!_leave.value) logOnce(key, quickKcal, write) }
            } finally {
                saving -= key
            }
        }

        private suspend fun logOnce(key: String, quickKcal: Double?, write: suspend () -> Any?) {
            val outcome = try {
                withContext(NonCancellable) {
                    // F1-32 (H3-7): restored after a process death with the id the last "+" already used — this tap
                    // is a new item: it gets its own id (never dropped as „already saved“).
                    write().let { first ->
                        if (first !is LogOutcome.AlreadySaved) return@let first
                        entryId = DayClock.newId().also { handle[ENTRY_ID] = it }
                        write()
                    }
                }
            } catch (e: app.kalil.data.journal.DayClosedException) {
                // 011 review R8 (D-94): „פתח והוסף“ runs this same "+" — the tray, the next id and the search follow.
                food.changes.dayLockAsks.instead(e) { writes.withLock { logOnce(key, quickKcal, write) } }
                return
            }
            // F1-13: into the tray before its Undo is offered (the tray also takes offered logs from the flow's steps)
            if (outcome != null) flow.added(key, outcome, quickKcal)
            (outcome as? LogOutcome)?.let(undo::emit)
            if (outcome != null) {
                step.value = null
                stepBank.value = null
                stepSource.value = null
                // 011 T609: the next item gets its own id; the search clears for it (ux §13.2)
                entryId = DayClock.newId().also { handle[ENTRY_ID] = it }
                onQuery("")
                handle[LOGGED] = _logged.updateAndGet { it + 1 }
            }
        }

        companion object {
            private const val ENTRY_ID = "new_entry_id"
            private const val QUERY = "add_query"
            private const val LOGGED = "add_logged"
            private const val FILTER = "add_filter"

            /** FR-M20: section „שלך“ shows at most this many rows. */
            const val MINE_SHOWN = 10
            const val FAVORITES_SHOWN = 8

            /** The tray's ×N keys of the rows that are not a food: „כמו אתמול“ and quick calories. */
            private const val REPEAT_KEY = "repeat"
            private const val QUICK_KEY = "quick"
            private const val STOP_TIMEOUT = 5_000L

            /** A-10: dismissals are keyed by the bank id (a bank food) or the library id. */
            fun dismissId(p: FoodPick): String = when (p) {
                is FoodPick.Bank -> p.food.id
                is FoodPick.Library -> p.entity.id
            }

            fun dismissId(u: UsualFood): String = when (u) {
                is UsualFood.Basic -> u.food.id
                is UsualFood.Mine -> u.food.id
            }

            /** A library row as the one search sees it (A-6). */
            fun searchFood(f: LibraryFoodEntity) = SearchFood(
                f.id,
                f.name,
                MyFoods.aliases(f.aliasesJson),
                f.favorite,
                f.useCount,
                f.lastUsedAt,
                archived = f.archivedAt != null,
            )

            /** What [amount] of [f] is in kcal — a meal by its servings, every other food by `:core`. */
            fun rowKcal(f: LibraryFoodEntity, amount: FoodAmount): Double? =
                if (f.isMeal && f.totalGrams == null) {
                    (amount as? FoodAmount.Servings)?.let { f.kcalPerServing * it.count }
                } else {
                    MyFoods.item(MyFoods.definition(f), amount)?.kcal
                }
        }
    }
