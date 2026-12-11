package app.kalil.ui.today

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.TestDb
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.FoodRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.settings.SettingsStore
import app.kalil.food.LibraryRepository
import app.kalil.food.UndoEvent
import app.kalil.food.UndoEvents
import app.kalil.ui.clickWhenStill
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

/** Scrolls Today's list to [text] once it is there (the view model's data arrives from Room off the main thread). */
fun androidx.compose.ui.test.junit4.ComposeTestRule.scrollTo(text: String, substring: Boolean = false) = eventually {
    runCatching {
        onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(androidx.compose.ui.test.hasText(text, substring = substring))
    }.isSuccess
}

/**
 * 004 Phase 21 on-screen rig: the real [TodayViewModel] on the test database (2026-11-07 13:00 Bangkok, the default
 * meal windows), rendered by [TodayScreen] with the same handlers [TodayRoute] wires. [taps] counts the owner's
 * performed actions for the P10 tap budgets (a typed number = one keypad action).
 */
class TodayRig(dir: File) {
    val t = TestDb()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "rig.preferences_pb") })
    val food = FoodRepository(t.db, t.dayClock)
    val undo = UndoEvents()

    /** As the app wires it: one writer, so a day write is one journaled change (011 review R3). */
    val days by lazy {
        app.kalil.data.repo.DayStatusRepository(t.db.dayStatusDao(), t.dayClock, food.writeClock, food.changes)
    }

    /** 011 T605: the change bar over the rig's journal (the app docks it above the navigation bar). */
    val bar by lazy {
        app.kalil.ui.changes.ChangeBarViewModel(
            app.kalil.data.journal.ChangeJournalRepository(t.db, food.changes),
            t.dayClock,
        ).also {
            it.tapWindowMs = 0 // scripted taps follow each other at once (R11's window: its own tests)
            made += it // QA-23: the bar observes the journal too — stopped before the database closes
        }
    }

    /**
     * B41: Today's first full state is in. Before its view model has loaded, the list holds only part of the screen
     * (the med card can be there already); the header, a banner and the area cards arrive with the load and push what
     * the test scrolled to off screen — and out of composition, taking an open dose sheet with it. Tap after this.
     */
    fun screenLoaded(): Boolean = !(restarted ?: vm).state.value.loading

    /**
     * B41: the bar shows the newest change in the journal — the one the test just made. Until the journal's flow
     * re-emits, the bar can still show an earlier group (the medication saved in the set-up), and [bar]'s `act()`
     * would revert that one (F47_G1 waited 30 s for a dose Undo that never came, full run only).
     */
    fun barOnNewest(): Boolean {
        val newest = runBlocking { t.db.changeJournalDao().all().lastOrNull()?.groupId } ?: return false
        return bar.state.value?.group?.groupId == newest
    }

    val library = LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock)
    val selected = SelectedDay(t.dayClock)
    var taps = 0

    init {
        val now = t.clock.millis()
        runBlocking {
            t.db.mealWindowDao().upsertAll(
                DefaultSchedule.mealWindows.map {
                    MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
                },
            )
        }
    }

    val vm: TodayViewModel by lazy {
        vmMade = true
        newVm()
    }

    /** A new Today view model on the same data — what the app makes after a process death (cancel its scope). */
    fun newVm(): TodayViewModel {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val habits = app.kalil.habits.HabitsRepository(t.db, t.dayClock)
        return TodayViewModel(
            t.dayClock,
            app.kalil.data.repo.ProfileRepository(t.db.profileDao(), t.dayClock),
            food,
            // As Hilt wires them: one stamper, one journal writer (J2: a weigh-in from home takes the change bar).
            app.kalil.data.repo.WaterRepository(t.db.waterEntryDao(), t.dayClock, food.writeClock, food.changes),
            app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock, food.writeClock, food.changes),
            t.db.mealWindowDao(),
            settings,
            undo,
            days,
            t.db.targetHistoryDao(),
            habits,
            library,
            app.kalil.habits.FastingAlarms(
                ctx,
                habits,
                app.kalil.notify.ReminderRepository(t.db, t.dayClock),
                t.dayClock,
            ),
            app.kalil.habits.CravingTimer(ctx, t.dayClock),
            t.db.claudeMessageDao(),
            selected,
            app.kalil.habits.MealMoves(t.db, t.dayClock, settings, habits).takeIf { withMealMoves },
            app.kalil.data.testUsualNow(t, food, local = local).takeIf { withUsualNow },
            local,
            app.kalil.food.PhotoStore(ctx, t.dayClock),
            morningSource().takeIf { withMorning },
            app.kalil.day.ConsistencySource(t.db, t.dayClock, app.kalil.lifemode.LifeModeRepository(t.db, t.dayClock))
                .takeIf { withConsistency },
        ).also { made += it } // QA-23: every Today view model is stopped before the database closes
    }

    /** 008 T552: build the view model with the consistency chip (off by default, as before). */
    var withConsistency = false

    /** 008 T551: build the view model with the yesterday card and the lapse line (off by default, as before). */
    var withMorning = false

    fun morningSource(): app.kalil.day.MorningSource {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        return app.kalil.day.MorningSource(
            t.db,
            t.dayClock,
            food,
            app.kalil.day.CloseDaySource(t.db, food, t.dayClock, app.kalil.food.PhotoStore(ctx, t.dayClock)),
            app.kalil.lifemode.LifeModeRepository(t.db, t.dayClock),
            local,
        )
    }

    /** 006 T506: build the view model with Today's usual-now chips (off by default, as before). */
    var withUsualNow = false
    val local = app.kalil.data.testLocal()

    /** T478 (A-6): the view model the app makes after a restart; [Today] shows it once [restart] ran. */
    var restarted by androidx.compose.runtime.mutableStateOf<TodayViewModel?>(null)
        private set

    /** A process death and a new Today on the same data and settings. */
    fun restart() {
        restarted = newVm()
    }

    /** T418 / FT-09: build the view model with the "you usually eat…" card (off by default, as before). */
    var withMealMoves = false

    /** T416: History on the same data and the same [selected] day. */
    val history: app.kalil.ui.diary.HistoryViewModel by lazy {
        historyMade = true
        app.kalil.ui.diary.HistoryViewModel(
            t.dayClock,
            food,
            app.kalil.data.repo.ProfileRepository(t.db.profileDao(), t.dayClock),
            app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock),
            t.db.targetHistoryDao(),
            selected,
        )
    }

    /** T416: Today with its calendar icon wired to History's sheet, as [TodayRoute] does. */
    @Composable
    fun TodayWithCalendar() {
        var open by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(false)
        }
        Today(onOpenCalendar = { open = true })
        if (open) {
            val h by history.state.collectAsStateWithLifecycle()
            val day by vm.state.collectAsStateWithLifecycle()
            KalilTheme {
                app.kalil.ui.food.HistoryCalendarSheet(
                    h,
                    runCatching { java.time.LocalDate.parse(day.day) }.getOrNull(),
                    onOpen = history::open,
                    onDismiss = { open = false },
                )
            }
        }
    }

    /** 008 T548: the close-day sheet's view model on the same data ([handle] = its saved state). */
    val closeHandle = androidx.lifecycle.SavedStateHandle()
    val closeVm: app.kalil.ui.closeday.CloseDayViewModel by lazy {
        newCloseVm()
    }

    fun newCloseVm(): app.kalil.ui.closeday.CloseDayViewModel {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        return app.kalil.ui.closeday.CloseDayViewModel(
            closeHandle,
            app.kalil.day.CloseDaySource(
                t.db,
                food,
                t.dayClock,
                app.kalil.food.PhotoStore(ctx, t.dayClock),
                app.kalil.data.testUsualNow(t, food, local = local),
                library,
            ),
            food,
            days,
            library,
            undo,
        ).also { made += it }
    }

    /** View models a test hosts over this rig: stopped with the rig's own before the database closes (QA-23). */
    val made = mutableListOf<androidx.lifecycle.ViewModel>()

    /** J20: the close-day sheet's view model after a process death ([restartClose]); null = [closeVm]. */
    var closeRestarted by androidx.compose.runtime.mutableStateOf<app.kalil.ui.closeday.CloseDayViewModel?>(null)
        private set

    /** A process death under the open sheet: a new close-day view model on the same saved state. */
    fun restartClose() {
        closeRestarted = newCloseVm()
    }

    /** 009 T568: the medication module on the same data. 016 FR-MA01: Today shows nothing of it, on or off. */
    val med = app.kalil.med.MedicationRepository(t.db, t.dayClock)
    val symptoms = app.kalil.med.SideEffectWrites(med, local, t.dayClock)

    /** The close-day reading the medication lines use (the photos on this rig's clock). */
    private val closeDaySource by lazy {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        app.kalil.day.CloseDaySource(t.db, food, t.dayClock, app.kalil.food.PhotoStore(ctx, t.dayClock))
    }

    /** 009 T570: the protein chips' and the low-intake line's source, with the real bank. */
    val care by lazy {
        app.kalil.med.MedCareSource(
            t.db,
            food,
            t.dayClock,
            closeDaySource,
            app.kalil.notify.ReminderRepository(t.db, t.dayClock),
            library,
            app.kalil.data.TestBank.bank(),
            local,
            undo,
        )
    }

    /** 016 T733: the feel sheet's view model (FR-MA81…MA90) on the same data. */
    var feelVm by androidx.compose.runtime.mutableStateOf(newFeelVm())
        private set

    private fun newFeelVm() = app.kalil.ui.med.area.MedFeelViewModel(
        med,
        t.dayClock,
        app.kalil.med.MedFeelSource(
            t.db,
            food,
            app.kalil.data.repo.WaterRepository(t.db.waterEntryDao(), t.dayClock),
            t.dayClock,
            closeDaySource,
            app.kalil.lifemode.LifeModeRepository(t.db, t.dayClock),
            care,
        ),
        care,
        symptoms,
    ).also { made += it }

    /** A process death under the feel sheet: a new view model on the same data. */
    fun restartFeel() {
        feelVm = newFeelVm()
    }

    /**
     * Keeps the feel state live while the area is not on screen (`WhileSubscribed`): a collector on the main looper,
     * so a test can read `feelVm.ui.value` and wait with the compose clock. Cancel the job when done.
     */
    fun watchFeel(): kotlinx.coroutines.Job =
        kotlinx.coroutines.MainScope().launch { feelVm.ui.collect {} }

    /** 016 T733: the area page's view model (the hero, the rows, the learn inputs). */
    val areaVm by lazy {
        app.kalil.ui.med.area.MedAreaViewModel(
            med,
            t.dayClock,
            app.kalil.data.repo.WeightRepository(t.db.weightEntryDao(), t.dayClock),
            app.kalil.med.MedDeviceEffects(local, ApplicationProvider.getApplicationContext()),
        ).also { made += it }
    }

    /** 016 T734a: Tools' view model, on the same data. */
    val toolsVm by lazy {
        app.kalil.ui.med.area.MedToolsViewModel(
            med,
            t.dayClock,
            symptoms,
            app.kalil.med.MedDeviceEffects(local, ApplicationProvider.getApplicationContext()),
        ).also { made += it }
    }

    /** 016 T734c: the form's view model, on the same data. */
    val formVm by lazy {
        app.kalil.ui.med.area.MedFormViewModel(med, t.dayClock, app.kalil.notify.ReminderRepository(t.db, t.dayClock))
            .also { made += it }
    }

    /** 016 T734d: the area's module switch (⋮ › off and delete), on the same database. */
    val modulesVm by lazy {
        app.kalil.ui.med.ModulesViewModel(
            app.kalil.med.testModuleState(ApplicationProvider.getApplicationContext(), t),
            app.kalil.med.MedDeviceEffects(local, ApplicationProvider.getApplicationContext()),
        ).also { made += it }
    }

    /** 016 T734d: the whole area host (its sheets, ⋮ and the form) on the rig's view models, with the bar. */
    @Composable
    fun MedAreaHost(onBack: () -> Unit = {}) {
        androidx.compose.runtime.LaunchedEffect(Unit) { bar.medAreaShown(true) }
        KalilTheme {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                    app.kalil.ui.med.area.MedAreaHost(
                        onBack = onBack,
                        onOpenChanges = {},
                        viewModel = areaVm,
                        modules = modulesVm,
                        feelVm = feelVm,
                        formVm = formVm,
                    )
                }
                app.kalil.ui.changes.ChangeBarHost(bar, onOpenChanges = {})
            }
        }
    }

    /** 016 T734c: the form as the area and Tools host it (its questions after a save included), with the bar. */
    @Composable
    fun MedForm(id: String? = null, onDone: () -> Unit = {}) {
        val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
        androidx.compose.runtime.LaunchedEffect(Unit) { bar.medAreaShown(true) }
        KalilTheme {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                    app.kalil.ui.areas.AreaScaffold(app.kalil.R.string.area_med, {}, {}, snackbar) {
                        item { app.kalil.ui.med.area.MedFormRoute(id, onDone, formVm) }
                    }
                    app.kalil.ui.med.area.MedFormDialogs(formVm, snackbar)
                }
                app.kalil.ui.changes.ChangeBarHost(bar)
            }
        }
    }

    /** 016 T734a/b: Tools as `MedToolsDest` shows it (the summary and the form stand in as labels), with the bar. */
    @Composable
    fun MedTools(onBack: () -> Unit = {}, target: String? = null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { bar.medAreaShown(true) }
        KalilTheme {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                    app.kalil.ui.med.area.MedToolsHost(
                        onBack = onBack,
                        onOpenChanges = {},
                        target = target,
                        viewModel = toolsVm,
                        summary = { androidx.compose.material3.Text("summary stand-in") },
                        form = { id, _ -> androidx.compose.material3.Text("form stand-in ${id ?: "new"}") },
                        formDialogs = {},
                    )
                }
                app.kalil.ui.changes.ChangeBarHost(bar)
            }
        }
    }

    /**
     * 016 T733: the medication area as `MedAreaHost` wires the page, the feel sheet and the help card (the 1.9.6
     * bridges left out), with the change bar under it — shown as inside the area (A-1).
     */
    @Composable
    fun MedArea(onFeelClosed: () -> Unit = {}) {
        val ui by areaVm.ui.collectAsStateWithLifecycle()
        val feel by feelVm.ui.collectAsStateWithLifecycle()
        var feelOpen by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(false)
        }
        var help by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(false)
        }
        var learnOpen by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(false)
        }
        androidx.compose.runtime.LaunchedEffect(Unit) { bar.medAreaShown(true) }
        KalilTheme {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                    if (ui.loaded) {
                        app.kalil.ui.med.area.MedAreaScreen(
                            ui,
                            app.kalil.ui.med.area.MedAreaActions(
                                onFeel = { feelOpen = true },
                                onLearn = { learnOpen = true },
                                onHideAreaNew = areaVm::hideAreaNew,
                            ),
                            feel = feel,
                        )
                    }
                    if (feelOpen) {
                        app.kalil.ui.med.area.MedFeelHost(feelVm, ui.learn.glp1, null, onDismiss = {
                            feelOpen = false
                            onFeelClosed()
                        }) { help = true }
                    }
                    if (help) app.kalil.ui.med.area.MedHelpSheet(null) { help = false }
                    if (learnOpen) {
                        app.kalil.ui.med.area.MedLearnSheet(ui.learn.cards, ui.learn.pick(feel.gap != null)) {
                            learnOpen = false
                        }
                    }
                }
                app.kalil.ui.changes.ChangeBarHost(bar, onOpenChanges = {})
            }
        }
    }

    /** Captured „+“ / ⋮ open from the sheet: (slot, day) and the photo entry ids. */
    val details = mutableListOf<Pair<MealSlot, String>>()

    /** 008 T548: Today with its footer and pending line wired to the close-day sheet, as [TodayRoute] does. */
    @Composable
    fun TodayWithCloseDay(
        snackbar: SnackbarHostState = remember { SnackbarHostState() },
        /** 011 T611: the meals (and their skip / estimate lines) are in Food; the footer is on both. */
        food: Boolean = false,
    ) {
        var sheet by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf<String?>(null)
        }
        val day by (restarted ?: vm).state.collectAsStateWithLifecycle()
        if (food) {
            Food(snackbar = snackbar, onCloseDay = { sheet = day.day })
        } else {
            Today(snackbar = snackbar, onCloseDay = { sheet = day.day }, onYesterday = { sheet = it })
        }
        sheet?.let { d ->
            KalilTheme {
                app.kalil.ui.closeday.CloseDayRoute(
                    d,
                    onDismiss = { sheet = null },
                    onDetails = { slot, on -> details += slot to on },
                    onOpenPhoto = {},
                    viewModel = closeRestarted ?: closeVm,
                )
            }
        }
    }

    /** Logs a one-item meal into [slot] (now, or on [day]); returns its id. */
    fun log(name: String, kcal: Double, slot: MealSlot, day: String? = null, grams: Double? = 100.0): String =
        runBlocking {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem(name, grams, kcal, 10.0, 10.0, 5.0, ItemOrigin.MANUAL)),
                    slot,
                    day = day,
                ),
            ).entryId
        }

    fun live(day: String = "2026-11-07") = runBlocking { food.observeDay(day).first() }

    /** The newest Undo offered (what the snackbar would show). */
    fun lastUndo(): UndoEvent? = undo.flow.replayCache.lastOrNull()

    @Composable
    fun Today(
        snackbar: SnackbarHostState = remember { SnackbarHostState() },
        onCapture: (app.kalil.ui.add.CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
        onOpenCalendar: () -> Unit = {},
        onCloseDay: () -> Unit = {},
        onYesterday: (String) -> Unit = {},
        onOpenFood: () -> Unit = {},
        onOpenWater: () -> Unit = {},
        onOpenChanges: (() -> Unit)? = null,
        /** J11: the craving chip („בא לי לנשנש“, from 14:00), as `TodayRoute` opens its sheet. */
        onCraving: () -> Unit = {},
    ) {
        val vm = restarted ?: vm
        val state by vm.state.collectAsStateWithLifecycle()
        val usualChips by vm.usualChips.collectAsStateWithLifecycle()
        KalilTheme {
            androidx.compose.foundation.layout.Column {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                    TodayScreen(
                        state,
                        {},
                        usual = UsualChipsActions(usualChips, vm::logUsualChip) { vm.dismissUsualChip(it) },
                        onCapture = onCapture,
                        onPreviousDay = { vm.previousDay() },
                        onNextDay = { vm.nextDay() },
                        snackbar = snackbar,
                        onOpenFood = onOpenFood,
                        onOpenWater = onOpenWater,
                        onAddWater = { vm.addWater(it) },
                        onAddDrink = { d, ml, n -> vm.addDrink(d, ml, n) },
                        claudeInstalled = true,
                        onOpenCalendar = onOpenCalendar,
                        onCloseDay = onCloseDay,
                        morning = MorningActions(onYesterday) { vm.hideMorning(it) },
                        onReopenDay = { vm.reopenDay() },
                        onCoachNext = { vm.coachNext() },
                        onRingsHintSeen = { vm.ringsHintSeen() },
                        onCraving = onCraving,
                    )
                }
                app.kalil.ui.changes.ChangeBarHost(bar, onOpenChanges = onOpenChanges)
            }
        }
    }

    /** 011 T608: the Food area on the same view model, as `FoodDayRoute` wires it (+ the change bar under it). */
    @Composable
    fun Food(
        snackbar: SnackbarHostState = remember { SnackbarHostState() },
        onCapture: (app.kalil.ui.add.CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
        onOpenEntry: (EntryUi) -> Unit = {},
        onOpenCalendar: () -> Unit = {},
        onOpenChanges: () -> Unit = {},
        onCloseDay: () -> Unit = {},
        /** 012 T629: an item row of a multi-item meal (default: the meal's editor, as `FoodDayScreen`). */
        onOpenItem: ((EntryUi, String) -> Unit)? = null,
    ) {
        val vm = restarted ?: vm
        val state by vm.state.collectAsStateWithLifecycle()
        val selection by vm.selection.collectAsStateWithLifecycle()
        val allSelected by vm.allPicked.collectAsStateWithLifecycle()
        val usualChips by vm.usualChips.collectAsStateWithLifecycle()
        KalilTheme {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.changes.LocalUndoAction provides app.kalil.ui.changes.rememberUndoAction(bar),
            ) {
                androidx.compose.foundation.layout.Column {
                    // 014 T664 (D-109): the „+“ is the frame's — hosted the way the app's frame hosts it.
                    app.kalil.ui.FabFrame(androidx.compose.ui.Modifier.weight(1f)) {
                        app.kalil.ui.food.FoodDayScreen(
                            state,
                            onPreviousDay = { vm.previousDay() },
                            onNextDay = { vm.nextDay() },
                            onToday = { vm.toToday() },
                            onOpenChanges = onOpenChanges,
                            onOpenCalendar = onOpenCalendar,
                            onCapture = onCapture,
                            onOpenEntry = onOpenEntry,
                            onOpenItem = onOpenItem ?: { e, _ -> onOpenEntry(e) },
                            onDeleteEntry = { vm.deleteEntry(it) },
                            onCloseDay = onCloseDay,
                            onReopenDay = { vm.reopenDay() },
                            entryActions = app.kalil.ui.closeday.rememberSnapNow(vm::snapNow).let { snap ->
                                remember(vm, snap) { vm.entryActions(snap::launch) }
                            },
                            usual = UsualChipsActions(usualChips, vm::logUsualChip) { vm.dismissUsualChip(it) },
                            selection = selection,
                            allSelected = allSelected,
                            snackbar = snackbar,
                        )
                    }
                    app.kalil.ui.changes.ChangeBarHost(bar)
                }
            }
        }
    }

    /** One performed action (P10) — on screen and still (B41, BUG-154: [app.kalil.ui.clickWhenStill]). */
    fun SemanticsNodeInteraction.tap(): SemanticsNodeInteraction = also {
        taps++
        clickWhenStill() // BUG-154: never on a row still moving (one click, as before)
    }

    /** One long-press (≈ 500 ms, FR-L04) — one action. */
    fun SemanticsNodeInteraction.hold(): SemanticsNodeInteraction = also {
        taps++
        performTouchInput { longClick() }
    }

    /** One keypad action: typed one character at a time (1.0.1 lesson). */
    fun SemanticsNodeInteraction.type(text: String): SemanticsNodeInteraction = also {
        taps++
        text.forEach { performTextInput(it.toString()) }
    }

    private var vmMade = false
    private var historyMade = false

    fun close() {
        // The view model's flows stop before the database closes (a late read would hit a closed connection).
        stopViewModels(
            listOfNotNull(if (vmMade) vm else null, restarted, if (historyMade) history else null) + made,
        )
        // Room's invalidation work may still be on its executor: let it settle before the database closes.
        Thread.sleep(CLOSE_SETTLE_MS)
        scope.cancel()
        t.close()
    }
}

private const val CLOSE_SETTLE_MS = 300L

/**
 * Cancels each view model's scope and waits until its work — a read on `Dispatchers.Default` among it — has ended, so
 * closing the database next can't fail a read that then leaks into the next test (QA-23, `TestDbCloseTest`).
 * On the Robolectric main thread it idles the main looper while it waits: a cancelled coroutine that comes back from a
 * read resumes there (`viewModelScope` is Main), and the old `runBlocking { join() }` blocked exactly that looper — it
 * gave up after 2 s without a word and the database closed under the read. A view model that is still running after
 * [STOP_WAIT_MS] now fails its own test instead of a later one.
 */
fun stopViewModels(vms: List<androidx.lifecycle.ViewModel>) {
    val jobs = vms.mapNotNull { it.viewModelScope.coroutineContext[kotlinx.coroutines.Job] }
    jobs.forEach { it.cancel() }
    val mainLooper = android.os.Looper.getMainLooper()
    val onMain = mainLooper.thread == Thread.currentThread()
    val end = System.currentTimeMillis() + STOP_WAIT_MS
    while (jobs.any { !it.isCompleted }) {
        check(System.currentTimeMillis() < end) { "QA-23: a view model still runs $STOP_WAIT_MS ms after cancel" }
        if (onMain) org.robolectric.Shadows.shadowOf(mainLooper).idle()
        Thread.sleep(STOP_POLL_MS)
    }
}

private const val STOP_WAIT_MS = 10_000L
private const val STOP_POLL_MS = 5L
