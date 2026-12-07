package app.kalil.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalil.R
import app.kalil.core.med.ModuleEntry
import app.kalil.core.med.ModuleGate
import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.BackupBanner
import app.kalil.ui.components.CaptureAction
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.KalilRing
import app.kalil.ui.components.NextActionCard
import app.kalil.ui.components.TripleRings
import app.kalil.ui.components.animatedCount
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.ltr
import app.kalil.ui.food.hhmm
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.KalilTheme
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun TodayRoute(
    onOpenSettings: () -> Unit,
    /** Every "fix it" opens the exact Settings section (003 FR-E06). */
    onOpenSection: (app.kalil.ui.navigation.SettingsSection) -> Unit = { onOpenSettings() },
    /** A forgotten meal for an earlier day → manual entry for that day (T318). */
    onAddToDay: (String, MealSlot?) -> Unit = { _, _ -> },
    /** T408 (L9): an earlier day's Claude, paste, barcode and add sheet log onto that day. */
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit = { _, slot, day -> onAddToDay(day, slot) },
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    /** 008: a photo waiting for details, by entry id, on any day (the close-day sheet's „פתח לפרטים“). */
    onOpenReview: (String) -> Unit = {},
    onOpenProgress: () -> Unit = {},
    /** Bumped by the widgets' Weight button: open the weight dialog. */
    weightRequest: Int = 0,
    /** 008 FR-E20: bumped by the launcher shortcut „צלם ארוחה“ — the camera, the meal by the clock. */
    snapNowRequest: Int = 0,
    /** 008 FR-E04: the evening check was tapped (counter, logical day) → the close-day sheet for that day. */
    closeDayRequest: Pair<Int, String?> = 0 to null,
    onOpenStory: (String) -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
    movementViewModel: app.kalil.ui.movement.MovementViewModel = hiltViewModel(),
    /** Re-audit E-04: the coach, from the avatar menu and the snack sheet. */
    onOpenCoach: () -> Unit = {},
    /** DR-04: Recently deleted, from the avatar menu. */
    onOpenRecentlyDeleted: () -> Unit = {},
    /** P8 (owner): My foods, from the avatar menu. */
    onOpenMyFoods: () -> Unit = {},
    /** DR-28: the Claude note spotlight and a Claude NUDGE open the Claude feed. */
    onOpenClaude: () -> Unit = {},
    /** 011 T611 (ux §2.2): the area cards open Food, Water, Weight and Movement (null water = the drinks sheet). */
    onOpenFood: () -> Unit = {},
    onOpenWaterArea: (() -> Unit)? = null,
    onOpenWeight: () -> Unit = onOpenProgress,
    onOpenMovement: () -> Unit = {},
    /** 005 T473 (A-10 rule 7): the craving sheet opened by his tap (the chip, + › בא לי לנשנש) — a loop stat. */
    onCravingOpen: () -> Unit = {},
    /** 013 FR-C03 (A-32): the one-time safety card opens the check. */
    onOpenSafetyCheck: () -> Unit = {},
    /** 013 FR-I02: „איך זה מחושב?“ under the calorie line → „איך קליל מחשב“; null = not shown. */
    onHowCalculated: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var calendarSheet by rememberSaveable { mutableStateOf(false) }
    // 008 FR-E04: the close-day sheet for this logical day (kept across rotation and process death); null = closed.
    var closeDaySheet by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val movement by movementViewModel.state.collectAsStateWithLifecycle()
    val fastEditRefused by viewModel.fastEditRefused.collectAsStateWithLifecycle()
    // US-D3 #3: the layout is decided when the data first arrives and then only on resume — never while
    // the owner is looking (a fast ending, a window opening don't move anything until the next visit).
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val latest by androidx.compose.runtime.rememberUpdatedState(state to movement)
    // Loaded = Today's day and the movement summary have both arrived (review: no workout spotlight lost).
    val loaded = state.day.isNotEmpty() && movement.summary != null

    fun freeze() {
        // DR-10: "now" from the injected DayClock (time zone and tests), not LocalTime.now().
        viewModel.frozenLayout = todayLayoutOf(latest.first, latest.second, viewModel.minuteOfDayNow(), fontScale)
    }
    // Held in the ViewModel: returning from another screen keeps the layout (no 13:00 fallback frame).
    LaunchedEffect(loaded, fontScale) { if (loaded && viewModel.frozenLayout == null) freeze() }
    // The owner's own choice of life mode re-lays Today at once (it's not something changing under them).
    LaunchedEffect(state.lifeMode) { if (loaded && viewModel.frozenLayout != null) freeze() }
    // Earned celebrations (002 US-D8 #3): checked when the rings or the week change, played once each.
    val celebrate: app.kalil.celebrate.CelebrationViewModel = hiltViewModel()
    LaunchedEffect(loaded, state.day, state.logRing, state.waterRing, state.moveRing, movement.summary?.week) {
        // SM-F-03: only today's rings — a full past day never plays (or uses up) today's moment.
        if (loaded) celebrate.check(state.day, listOf(state.logRing, state.waterRing, state.moveRing))
    }
    var lifeSheet by rememberSaveable { mutableStateOf(false) }
    val storyVm: app.kalil.ui.story.StoryViewModel = hiltViewModel()
    val stories by storyVm.all.collectAsStateWithLifecycle()
    val newStory = stories?.firstOrNull()?.row?.takeIf { it.viewedAt == null }?.id
    if (lifeSheet) {
        val lifeVm: app.kalil.ui.lifemode.LifeModeViewModel = hiltViewModel()
        app.kalil.ui.lifemode.LifeModeSheet(
            current = state.lifeMode, // what Today shows (planned end already applied) — never a stale default
            onChoose = { mode, length ->
                lifeVm.choose(mode, length) { lifeSheet = false } // SM-F-04: from today, not the shown day
            },
            onDismiss = { lifeSheet = false },
        )
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (latest.first.day.isNotEmpty() && latest.second.summary != null) freeze()
        onPauseOrDispose {}
    }
    var workoutDialog by rememberSaveable { mutableStateOf(false) }
    var weightDialog by rememberSaveable { mutableStateOf(false) } // F1-36a: a rotation keeps it open
    // Each widget tap opens the dialog once: coming back to Today never reopens it (review).
    var handledWeight by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(weightRequest) {
        if (weightRequest > handledWeight) {
            handledWeight = weightRequest
            weightDialog = true
        }
    }
    // 008 FR-E21: „צלם לאחר כך“ — the camera; the photo is kept and logged by the view model (once per entry id).
    val snapNow = app.kalil.ui.closeday.rememberSnapNow(viewModel::snapNow)
    var handledCloseDay by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(closeDayRequest.first) {
        if (closeDayRequest.first > handledCloseDay) {
            handledCloseDay = closeDayRequest.first
            closeDayRequest.second?.let { closeDaySheet = it }
        }
    }
    var handledSnapNow by rememberSaveable { mutableStateOf(0) }
    val snapScope = androidx.compose.runtime.rememberCoroutineScope()
    // F1-19: the closed-day ask stays through a rotation; the Today showing then opens the camera.
    val askOpen = app.kalil.ui.daylock.rememberDayLockAsk("snap") {
        snapScope.launch { snapNow.launch(viewModel.clockSlot()) }
    }
    LaunchedEffect(snapNowRequest) {
        if (snapNowRequest > handledSnapNow) {
            handledSnapNow = snapNowRequest
            val slot = viewModel.clockSlot()
            // D-94 (T612a): on a closed day the shortcut asks before the camera — no photo is taken to be lost.
            val closed = viewModel.closedToday()
            if (closed == null) {
                snapNow.launch(slot)
            } else {
                askOpen(closed, "")
            }
        }
    }
    var waterSheet by rememberSaveable { mutableStateOf(false) }
    // 011 T608: the day's change events, shared with Food (check-in, quick calories, notices; home has no rows).
    app.kalil.ui.food.EntryEvents(viewModel, snackbar)
    // 006 T506 (A-11): the usual-now chips are computed when Today resumes, never while it is visible.
    val usualChips by viewModel.usualChips.collectAsStateWithLifecycle()
    val hebrewNow = app.kalil.i18n.AppLanguage.fromTag(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language,
    ) == app.kalil.i18n.AppLanguage.HEBREW
    LaunchedEffect(hebrewNow) { viewModel.setHebrew(hebrewNow) }
    androidx.lifecycle.compose.LifecycleResumeEffect(state.loading, state.dayOffset) {
        if (!state.loading) viewModel.refreshUsualChips()
        onPauseOrDispose {}
    }
    val checkIn by viewModel.checkIn.collectAsStateWithLifecycle()
    val mealMove by viewModel.mealMove.collectAsStateWithLifecycle()
    var snackSheet by rememberSaveable { mutableStateOf(false) }
    // 005 T473 (A-10 rule 7): [onCravingOpen] is called on his tap only — never the check-in reopen, never a rotation.
    var snacks by remember { mutableStateOf(emptyList<app.kalil.data.entity.LibraryFoodEntity>()) }
    // Reloaded whenever the sheet is shown, including after rotation (review L2).
    LaunchedEffect(snackSheet) { if (snackSheet) snacks = viewModel.plannedSnacks() }
    // The 10-minute wait ended while he was away (the notification brought him here): ask "and now?" once.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (viewModel.cravingAnswerDue() && state.dayOffset == 0) snackSheet = true
        onPauseOrDispose {}
    }
    val restoreHeld by app.kalil.backup.RestoreService.held.collectAsStateWithLifecycle()
    // Re-audit A-04: checked on every return (he may have just allowed notifications in Android's settings).
    val appContext = androidx.compose.ui.platform.LocalContext.current
    var remindersBlocked by remember { mutableStateOf(false) }
    // N-02: notifications on, but the phone limits Kalil in the background (battery) or reminders went missing.
    var remindersLimited by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        remindersBlocked = !app.kalil.notify.canNotify(appContext)
        val power = appContext.getSystemService(android.os.PowerManager::class.java)
        val battery = power?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true
        val ledger = app.kalil.notify.AlarmLedger(appContext).read()
        val missed = app.kalil.notify.ReminderRepository.TYPES.any { type ->
            app.kalil.notify.ReminderScheduler.channelOf(type)?.let { ledger.missedRecently(it) } == true
        }
        remindersLimited = !remindersBlocked && (!battery || missed || app.kalil.notify.exactAlarmsDenied(appContext))
        onPauseOrDispose {}
    }
    // Back from the background → today again after 30 min (G18, review H2): SelectedDay, driven by MainActivity.
    // F1-36a
    var pendingCapture by rememberSaveable(stateSaver = PendingCaptureSaver) {
        mutableStateOf<Pair<CaptureMethod, MealSlot?>?>(null)
    }
    val scope = rememberCoroutineScope()
    val medVm = hiltViewModel<app.kalil.ui.med.MedCardViewModel>()
    val medCard = medicationCardSlot(snackbar, medVm) {
        onOpenSection(app.kalil.ui.navigation.SettingsSection.MEDICATION)
    }
    val medHero = rememberMedHero(state, medVm) // 009 T570
    // 011 T613 (FR-H60): „מסך „היום“ התחדש“, once, when the data is from before 1.9.
    val movedVm = hiltViewModel<WhatMovedViewModel>()
    val moved by movedVm.show.collectAsStateWithLifecycle()
    // 013 FR-C03 (A-32): the one-time safety card for existing users — re-read on every return to home.
    val safetyVm = hiltViewModel<app.kalil.ui.safety.SafetyCardViewModel>()
    val safetyShown by safetyVm.show.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        safetyVm.refresh()
        onPauseOrDispose {}
    }
    val sleepVm = hiltViewModel<SleepLineViewModel>()
    val sleepMinutes by sleepVm.minutes.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(LocalMedHero provides medHero) {
        TodayScreen(
            state = state.copy(moveRing = movement.ring),
            movement = movement,
            layout = viewModel.frozenLayout,
            onOpenProgress = onOpenProgress,
            onOpenClaude = onOpenClaude,
            onMicroDone = movementViewModel::microDone,
            onKeysPrompt = viewModel::keysPromptSeen,
            onCoachNext = { viewModel.coachNext() },
            onCoachSkip = { viewModel.coachSkip() },
            onRingsHintSeen = { viewModel.ringsHintSeen() },
            onOpenSettings = onOpenSettings,
            onOpenSection = onOpenSection,
            onOpenLifeMode = { lifeSheet = true },
            onPreviousDay = viewModel::previousDay,
            onNextDay = viewModel::nextDay,
            onAddToDay = onAddToDay,
            onCaptureOnDay = onCaptureOnDay,
            onCraving = {
                onCravingOpen()
                snackSheet = true
            },
            onToday = viewModel::toToday,
            onOpenCoach = onOpenCoach,
            onOpenRecentlyDeleted = onOpenRecentlyDeleted,
            onOpenMyFoods = onOpenMyFoods,
            onOpenCalendar = { calendarSheet = true },
            remindersBlocked = remindersBlocked || remindersLimited,
            remindersLimited = remindersLimited,
            restoreHeld = restoreHeld,
            onStartFast = viewModel::startFast,
            onEndFast = viewModel::endFast,
            onEditFastStart = viewModel::editFastStart,
            onEditFastEnd = viewModel::editFastEnd,
            fastEditRefused = fastEditRefused,
            newStory = newStory,
            onOpenStory = onOpenStory,
            onCapture = { method, slot ->
                when (method) {
                    CaptureMethod.WATER -> waterSheet = true // FT-01: "+" › Drinks opens the drinks sheet
                    CaptureMethod.WEIGHT -> weightDialog = true
                    CaptureMethod.SNACK -> {
                        onCravingOpen()
                        snackSheet = true
                    }
                    CaptureMethod.WORKOUT -> workoutDialog = true
                    // Food inside a fast → ask first (US4 #5); never under the floor (FR-035).
                    else -> scope.launch {
                        if (viewModel.shouldConfirmBreakFast()) {
                            pendingCapture = method to slot
                        } else {
                            onCapture(
                                method,
                                slot,
                            )
                        }
                    }
                }
            },
            onAddWater = viewModel::addWater,
            onAddDrink = { drink, ml, name -> viewModel.addDrink(drink, ml, name) },
            onAddDrinkOnDay = { drink, ml, name, day -> viewModel.addDrink(drink, ml, name, day) },
            // 011 T611: the cards open their areas (the drinks sheet stays for a "+ שתייה" capture).
            onOpenWater = onOpenWaterArea ?: { waterSheet = true },
            onOpenFood = onOpenFood,
            onOpenWeight = onOpenWeight,
            onOpenMovement = onOpenMovement,
            onCloseDay = { closeDaySheet = state.day },
            onReopenDay = viewModel::reopenDay,
            morning = MorningActions({ closeDaySheet = it }, viewModel::hideMorning),
            snackbar = snackbar,
            usual = UsualChipsActions(usualChips, viewModel::logUsualChip) { viewModel.dismissUsualChip(it) },
            mealMove = mealMove,
            onMealMove = viewModel::answerMealMove,
            medCard = medCard,
            whatMoved = if (moved) ({ WhatMovedCard(onDone = movedVm::done) }) else null,
            // One card at a time: the safety card waits until „מה זז“ is done.
            safetyCard = if (safetyShown && !moved) {
                { app.kalil.ui.safety.SafetyCard(onOpen = onOpenSafetyCheck, onDismiss = safetyVm::dismiss) }
            } else {
                null
            },
            sleepLine = sleepMinutes?.let { m -> { SleepLineCard(m, onDismiss = sleepVm::dismiss) } },
            onHowCalculated = onHowCalculated,
        )
    }
    celebrate.playing?.let { m ->
        app.kalil.ui.components.Celebration(m, app.kalil.ui.theme.rememberReduceMotion(), onDone = celebrate::done)
    }
    checkIn?.let { CheckInSheet(onAnswer = viewModel::answerCheckIn) }
    closeDaySheet?.let { day ->
        app.kalil.ui.closeday.CloseDayRoute(
            day,
            onDismiss = { closeDaySheet = null },
            onDetails = { slot, d ->
                closeDaySheet = null
                if (d == state.day && state.dayOffset == 0) {
                    onCapture(CaptureMethod.FAVORITE, slot)
                } else {
                    onCaptureOnDay(CaptureMethod.FAVORITE, slot, d)
                }
            },
            // T554 (first-time audit): a photo of yesterday (the morning card) isn't in today's meals — open it by id.
            onOpenPhoto = { id ->
                closeDaySheet = null
                onOpenReview(id)
            },
            round = { d -> app.kalil.ui.closeday.ClaudeRoundRow(d.day, d.pending) }, // 008 FR-E27
            header = { d -> LowIntakeHeader(d, medVm) }, // 009 FR-RX23
            bubble = medCard == null, // 013 A-16: module on → the low-intake line may show → no bubble (P13)
        )
    }
    if (calendarSheet) {
        // T416 (L9): the calendar to any past day; a tap shows that day here (SelectedDay).
        app.kalil.ui.food.HistoryCalendarRoute(
            shown = runCatching { LocalDate.parse(state.day) }.getOrNull(),
            onDismiss = { calendarSheet = false },
        )
    }
    if (snackSheet) {
        app.kalil.ui.food.CravingSheet(
            viewModel,
            state.energy.remainingKcal,
            snacks,
            onClose = { snackSheet = false },
            onLogOther = { onCapture(CaptureMethod.FAVORITE, MealSlot.SNACK) }, // C-08: all the ways, for a snack
            onAskCoach = onOpenCoach,
        )
    }
    pendingCapture?.let { (method, slot) ->
        BreakFastDialog(
            onConfirm = {
                // The fast is recorded as broken when the food is saved, not here (cancel = no change).
                pendingCapture = null
                onCapture(method, slot)
            },
            onDismiss = { pendingCapture = null },
        )
    }
    if (workoutDialog) {
        val planned = movement.summary?.plannedToday
        app.kalil.ui.movement.WorkoutDialog(
            initialType = planned?.type ?: app.kalil.core.model.WorkoutType.RUN,
            initialMinutes = planned?.minDurationMin,
            onDismiss = { workoutDialog = false },
        ) { type, min, distance, note ->
            movementViewModel.logWorkout(type, min, distance, note)
            workoutDialog = false
        }
    }
    app.kalil.ui.AfterColdStartBlink { app.kalil.ui.settings.WhatsNewOnUpdate() } // R-7 (b)
    if (waterSheet) {
        // T414a–c: on an earlier day the sheet's cups log onto that day (its date is shown in the sheet).
        val day = state.day.takeIf { state.dayOffset > 0 }
        val drinkActions = DrinksActions(
            onAdd = { drink, ml, name -> viewModel.addDrink(drink, ml, name, day) },
            onRemoveLast = viewModel::removeLastDrink,
            onRemove = viewModel::removeWater,
            onEdit = viewModel::editDrink,
            onSaveCups = viewModel::saveCups,
        )
        // 009 FR-RX25: the fluids line after vomiting or diarrhea today (module on, today only).
        val med by medVm.state.collectAsStateWithLifecycle()
        val fluids = ModuleGate.visible(ModuleEntry.FLUIDS_LINE, med.on) && med.fluids
        androidx.compose.runtime.CompositionLocalProvider(LocalFluidsLine provides fluids) {
            WaterSheet(state, drinkActions) { waterSheet = false }
        }
    }
    if (weightDialog) {
        app.kalil.ui.components.WeightDialog(initial = state.weightKg, referenceKg = state.weightKg, onDismiss = {
            weightDialog =
                false
        }) {
            viewModel.logWeight(it)
            weightDialog = false
        }
    }
}

/** Today (ux-flows §2): items 1–4 fit the first viewport on a 6.7" phone. */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onOpenSettings: () -> Unit,
    onOpenSection: (app.kalil.ui.navigation.SettingsSection) -> Unit = { onOpenSettings() },
    movement: app.kalil.ui.movement.MovementUi = app.kalil.ui.movement.MovementUi(),
    onMicroDone: () -> Unit = {},
    onKeysPrompt: () -> Unit = {},
    onCoachNext: () -> Unit = {},
    onCoachSkip: () -> Unit = {},
    /** T478 (A-6): the one-time rings hint was read. */
    onRingsHintSeen: () -> Unit = {},
    onCapture: (CaptureMethod, MealSlot?) -> Unit = { _, _ -> },
    onAddWater: (Int) -> Unit = {},
    /** T414a "+ אחרון": the tile logs his last drink again (drink code, ml, its name). */
    onAddDrink: (String, Int, String) -> Unit = { _, ml, _ -> onAddWater(ml) },
    /** FT3-03: on an earlier day the tile's "+250" / "+ last" log onto that day (drink, ml, name, day). */
    onAddDrinkOnDay: (String, Int, String, String) -> Unit = { drink, ml, name, _ -> onAddDrink(drink, ml, name) },
    /** 011 T611: the area cards open their areas (ux §2.2). */
    onOpenWater: () -> Unit = {},
    onOpenFood: () -> Unit = {},
    onOpenWeight: () -> Unit = {},
    onOpenMovement: () -> Unit = {},
    /** A-14: whether the Claude app is on the phone (the next step's small „צלם ב-Claude“); null = ask the phone. */
    claudeInstalled: Boolean? = null,
    /** 008 FR-E04: the footer row „לסגור את היום“ and „+ N תמונות ממתינות“ open the close-day sheet. */
    onCloseDay: () -> Unit = {},
    onReopenDay: () -> Unit = {},
    /** 008 FR-E50: the yesterday card's „להשלים“ (the sheet for that day) and „לא עכשיו“. */
    morning: MorningActions = MorningActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    /** Frozen at resume by [TodayRoute] (US-D3 #3); computed now when absent (previews, tests). */
    layout: app.kalil.core.layout.TodayLayout? = null,
    onOpenProgress: () -> Unit = {},
    onOpenLifeMode: () -> Unit = {},
    /** ‹ day › (T318): earlier days to fix a forgotten meal; delete by swipe (U-D-06, U-D-07). */
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onAddToDay: (String, MealSlot?) -> Unit = { _, _ -> },
    /** T408 (L9): on an earlier day, Claude / paste / barcode / the add sheet log onto that day. */
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit = { _, slot, day -> onAddToDay(day, slot) },
    /** 003 T319: "Craving something?" (afternoon/evening, in the Snack section) and the fasting card's buttons. */
    onCraving: () -> Unit = {},
    onStartFast: () -> Unit = {},
    onEndFast: () -> Unit = {},
    /** DR-33: the fasting hero's edited start / end (minute of the day) and whether the last edit was refused. */
    onEditFastStart: (Int) -> Unit = {},
    onEditFastEnd: (Int) -> Unit = {},
    fastEditRefused: Boolean = false,
    /** An unseen Weekly Story (Monday): a calm card under the next step. */
    newStory: String? = null,
    onOpenStory: (String) -> Unit = {},
    onToday: () -> Unit = {},
    onOpenCoach: () -> Unit = {},
    onOpenRecentlyDeleted: () -> Unit = {},
    /** P8 (owner): My foods from the avatar menu. */
    onOpenMyFoods: () -> Unit = {},
    /** T416 (L9): the calendar icon by the date — any past day. */
    onOpenCalendar: () -> Unit = {},
    remindersBlocked: Boolean = false,
    remindersLimited: Boolean = false,
    /** NEW-01 (T449): a cut-short Replace restore waits for his answer in Settings › Backups. */
    restoreHeld: Boolean = false,
    onOpenClaude: () -> Unit = {},
    /** 006 T506 / 011 A-14: his usual for the meal that is due — the next step's „כרגיל“ (null = none). */
    usual: UsualChipsActions = UsualChipsActions(),
    /** T418 "להזיז?": his usual time for a meal is far from its window (today only); null = no card. */
    mealMove: app.kalil.core.reminders.MoveSuggestion? = null,
    onMealMove: (Boolean) -> Unit = {},
    /** 009 T568 (P13): the medication card — null while the module is off, so Today is exactly 1.7.0's. */
    medCard: (@Composable () -> Unit)? = null,
    /** 011 T613 (ux §11): the one-time „מה זז“ card at the top of home; null when there is nothing to relearn. */
    whatMoved: (@Composable () -> Unit)? = null,
    /** 012 T628 (FR-W34): the short-night line under the header (below the backup banner); null = none. */
    sleepLine: (@Composable () -> Unit)? = null,
    /** 013 FR-C03 (A-32): the one-time „בדיקה קצרה לפני שממשיכים“ card; null = none. */
    safetyCard: (@Composable () -> Unit)? = null,
    /** 013 FR-I02: the calorie line's „איך זה מחושב?“; null = not shown (previews, tests). */
    onHowCalculated: (() -> Unit)? = null,
) {
    // 003 review H2 / re-audit R-01: on an earlier day nothing may quietly land on today. Food goes to the day on
    // screen (manual entry for that day); water, weight and workouts are "now" things — Today comes back first.
    val past = state.dayOffset > 0
    // CR-07: a day ahead shows its planned meals (open, ⋮, swipe); logging something new happens on today.
    val ahead = state.dayOffset < 0
    val capture = app.kalil.ui.food.rememberDayCapture(
        state,
        onCapture,
        onCaptureOnDay,
        onAddToDay,
        onToday,
        onOpenWater,
    )
    // 014 T664 (FR-V11, D-109, amends 011 FR-H05): the frame's „+“ captures for the day shown, with Food's hide rules —
    // none on a day ahead (FT3-05) or a closed day (F-D94). It belongs to the frame; Today's own primary action stays
    // the next-step card.
    app.kalil.ui.components.FrameFab(
        app.kalil.ui.navigation.TopLevelDestination.TODAY,
        capture.takeIf { !ahead && !state.dayComplete },
    )
    // FT3-03: an earlier day's tile logs onto that day (with Undo), as its "More drinks" does; a day ahead's goes to
    // today (its card says so).
    val addWater: (Int) -> Unit = when {
        state.dayOffset == 0 -> onAddWater
        state.dayOffset > 0 -> { ml -> onAddDrinkOnDay(app.kalil.core.food.DrinkCatalog.WATER, ml, "", state.day) }
        else -> { ml ->
            onToday()
            onAddWater(ml)
        }
    }
    val addDrink: (String, Int, String) -> Unit = when {
        state.dayOffset == 0 -> onAddDrink
        state.dayOffset > 0 -> { drink, ml, name -> onAddDrinkOnDay(drink, ml, name, state.day) }
        else -> { drink, ml, name ->
            onToday()
            onAddDrink(drink, ml, name)
        }
    }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val plan =
        // FALLBACK_MINUTE: only before the first freeze (empty state) and in previews/tests — deterministic.
        layout ?: todayLayoutOf(state, movement, FALLBACK_MINUTE, fontScale)
    val context = androidx.compose.ui.platform.LocalContext.current
    val claude = claudeInstalled ?: remember(context) { app.kalil.claude.ClaudeApp.installed(context) }
    // 011 T611 (FR-H03, ux §2.4): the 1.8 banners that are not about data safety wait in one sheet.
    val status = statusItems(
        StatusInputs(
            state,
            remindersBlocked,
            remindersLimited,
            restoreHeld,
            mealMove,
            newStory,
            // Function table: Claude's note waits in the sheet; a workout / meal spotlight stays by the next step.
            plan.spotlight?.takeIf { it == app.kalil.core.layout.Spotlight.ClaudeNote },
        ),
        StatusActions(onOpenSection, onKeysPrompt, onMealMove, onOpenStory) { spot ->
            Spotlight(spot, movement, capture, onMicroDone, state.claudeNote, onOpenClaude)
        },
    )
    var statusOpen by rememberSaveable { mutableStateOf(false) }
    // A-14: his usual for the meal that is due, by the 1.8 rule (no usual in a fast, on another day, while craving).
    val usualChip = usual.ui?.let { ui ->
        val meal = state.meals.firstOrNull { it.slot == ui.slot } ?: return@let null
        ui.chips.firstOrNull()?.takeIf {
            app.kalil.core.today.TodayRules.usualChips(
                ui.slot,
                meal.state,
                state.dayOffset,
                state.cravingChip,
                state.fasting,
                false,
                state.lifeMode,
            )
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            LazyColumn(
                // 014 FR-V10: the frame keeps its bottom stack (nav, „+“, change bar) below the list.
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(BENTO_GAP), // design-system v2 §E (DR-B07)
            ) {
                item {
                    Header(
                        state,
                        onOpenSettings,
                        onOpenLifeMode,
                        onPreviousDay,
                        onNextDay,
                        onOpenCoach,
                        onOpenRecentlyDeleted,
                        onOpenMyFoods,
                        onOpenCalendar,
                        onRingsHintSeen,
                    )
                }
                // P6: a broken backup stays an inline banner (data safety), never in the sheet — at the top, where 1.8
                // had it, so it is seen at any text size (ux §2.1 lists it 6th; the safer place, build log T611).
                if (state.backupBroken) {
                    item(key = "backup") {
                        BackupBanner(onFix = { onOpenSection(app.kalil.ui.navigation.SettingsSection.BACKUP) })
                    }
                }
                // 012 FR-W34: after a short night, one quiet line — below the backup banner (data safety first).
                if (sleepLine != null && state.dayOffset == 0) item(key = "sleep_line") { sleepLine() }
                // A8: the first-Today tips, each next to what it explains.
                if (state.coachMark == 0) {
                    item { CoachMark(state.coachMark, onCoachNext, onCoachSkip) }
                }
                if (whatMoved != null && state.dayOffset == 0) item(key = "what_moved") { whatMoved() }
                if (safetyCard != null && state.dayOffset == 0) item(key = "safety_card") { safetyCard() }
                item(key = "hero") {
                    Column {
                        HeroSlot(
                            plan.hero,
                            state,
                            onOpenProgress,
                            FastActions(onStartFast, onEndFast, onEditFastStart, onEditFastEnd, fastEditRefused),
                            onPending = onCloseDay.takeIf { state.dayOffset >= 0 },
                            // 013 A-21 (P13): no bubble while the medication card or its protein chips can show.
                            calmBubble = calmBubble(state.lifeMode, medCard != null || LocalMedHero.current != null),
                        )
                        // 009 FR-RX21: under the ring, outside its click (each chip is its own TalkBack stop).
                        LocalMedHero.current?.let { h ->
                            h.gap?.let { ProteinGapChips(it, h.onChip, Modifier.padding(horizontal = 16.dp)) }
                        }
                        // 013 FR-I02: under the calorie line, outside the ring's click; none while targets rest (CALM).
                        if (onHowCalculated != null && plan.hero != app.kalil.core.layout.Hero.CALM) {
                            app.kalil.ui.components.CalcLink(
                                onHowCalculated,
                                Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                    }
                }
                if (state.coachMark == 1) item { CoachMark(1, onCoachNext, onCoachSkip) }
                if (past) {
                    item(key = "past") {
                        NextActionCard(
                            text = stringResource(R.string.past_day_text),
                            actionLabel = stringResource(R.string.past_day_add),
                            // F1-27 (D-94): manual entry for that day (re-audit E-10), behind the same closed-day
                            // ask as the Food card's „+ הוסף“ (on an earlier day MANUAL opens manual entry there).
                            onAction = { capture(CaptureMethod.MANUAL, null) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else if (ahead) {
                    item(key = "ahead") {
                        NextActionCard(
                            text = stringResource(R.string.ahead_day_text),
                            actionLabel = stringResource(R.string.ahead_day_today),
                            onAction = onToday,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    item(key = "next") {
                        NextAction(
                            state.nextAction,
                            capture,
                            NextActions(
                                onOpenLifeMode,
                                addWater,
                                onOpenClaude,
                                state.day,
                                morning,
                                HomeNext(
                                    usualChip,
                                    usual.ui?.slot,
                                    usual.onLog,
                                    onCraving.takeIf { state.cravingChip },
                                    claude,
                                ),
                            ),
                            state.lapse,
                        )
                    }
                }
                plan.spotlight?.takeIf { it != app.kalil.core.layout.Spotlight.ClaudeNote && !past && !ahead }?.let {
                    item(key = "spotlight") {
                        Spotlight(it, movement, capture, onMicroDone, state.claudeNote, onOpenClaude)
                    }
                }
                // 011 T613: the third tip points at the area cards (home has no FAB since T611; FR-H05).
                if (state.coachMark == 2) item(key = "coach_cards") { CoachMark(2, onCoachNext, onCoachSkip) }
                item(key = "areas") {
                    HomeAreaCards(
                        state,
                        movement,
                        HomeAreaActions(
                            onOpenFood = onOpenFood,
                            // ux §2.3: on an earlier day „+ הוסף“ adds to that day; a planned day is read-only (A-15).
                            onAddFood = { capture(CaptureMethod.FAVORITE, currentMeal(state)) }.takeIf { !ahead },
                            onReopenFood = onReopenDay.takeIf { !ahead },
                            onOpenWater = onOpenWater,
                            onAddDrink = addDrink.takeIf { state.dayOffset == 0 },
                            onOpenWeight = onOpenWeight,
                            onWeigh = { onCapture(CaptureMethod.WEIGHT, null) }.takeIf { state.dayOffset == 0 },
                            onOpenMovement = onOpenMovement,
                            onWorkout = { onCapture(CaptureMethod.WORKOUT, null) }.takeIf { state.dayOffset == 0 },
                        ),
                    )
                }
                // P13: the medication card only while the module is on (today only, as 1.8).
                if (medCard != null && state.dayOffset == 0) item(key = "med") { medCard() }
                if (status.isNotEmpty()) {
                    item(key = "status") {
                        StatusLine(status.size, { statusOpen = true }, Modifier.padding(horizontal = 16.dp))
                    }
                }
                // FT2-09: a day ahead can't be marked complete (it hasn't happened).
                if (!ahead) item(key = "footer") { DayFooter(state, onCloseDay, onReopenDay) }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) { data ->
                // 007 A-16: the quick-calories snackbar has two actions; every other one is the usual one-action bar.
                if (data.visuals is QuickSnackVisuals) {
                    QuickSnackbar(data)
                } else {
                    androidx.compose.material3.Snackbar(data)
                }
            }
        }
    }
    if (statusOpen) StatusSheet(status) { statusOpen = false }
}

/** The meal that is due now (the Food card's „+ הוסף“ adds to it); null = by the clock in Add food. */
private fun currentMeal(state: TodayUiState): MealSlot? =
    state.meals.firstOrNull { it.state == app.kalil.core.today.SlotState.NOW }?.slot

@Composable
internal fun captureActions(
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    pasteHighlighted: Boolean = false,
): List<CaptureAction> = listOf(
    // T353 order: Snap in Claude | Paste (007 T526: one split row) · recents · barcode · manual · craving,
    // then water, weight, workout.
    CaptureAction(
        Icons.Rounded.PhotoCamera,
        stringResource(R.string.capture_claude),
        trailing = CaptureAction(
            Icons.Rounded.ContentPaste,
            stringResource(R.string.capture_paste_claude),
            accent = pasteHighlighted,
        ) {
            onCapture(CaptureMethod.PASTE, null)
        },
    ) {
        onCapture(CaptureMethod.CLAUDE, null)
    },
    CaptureAction(Icons.Rounded.Star, stringResource(R.string.capture_favorite)) {
        onCapture(CaptureMethod.FAVORITE, null)
    },
    CaptureAction(Icons.Rounded.QrCodeScanner, stringResource(R.string.capture_barcode)) {
        onCapture(CaptureMethod.BARCODE, null)
    },
    CaptureAction(Icons.Rounded.Edit, stringResource(R.string.capture_manual)) {
        onCapture(CaptureMethod.MANUAL, null)
    },
    CaptureAction(Icons.Rounded.Cookie, stringResource(R.string.capture_snack)) {
        onCapture(CaptureMethod.SNACK, null)
    },
    CaptureAction(Icons.Rounded.WaterDrop, stringResource(R.string.capture_water)) {
        onCapture(CaptureMethod.WATER, null)
    },
    CaptureAction(Icons.Rounded.MonitorWeight, stringResource(R.string.capture_weight)) {
        onCapture(CaptureMethod.WEIGHT, null)
    },
    CaptureAction(Icons.Rounded.FitnessCenter, stringResource(R.string.capture_workout)) {
        onCapture(CaptureMethod.WORKOUT, null)
    },
)

@Composable
private fun Header(
    state: TodayUiState,
    onOpenSettings: () -> Unit,
    onOpenLifeMode: () -> Unit,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onOpenCoach: () -> Unit = {},
    onOpenRecentlyDeleted: () -> Unit = {},
    onOpenMyFoods: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onRingsHintSeen: () -> Unit = {},
) {
    // U-D-11: the three rings explain themselves on tap (a legend with words and numbers).
    var legend by rememberSaveable { mutableStateOf(false) } // F1-36a
    val openLegend = {
        legend = true
        if (state.ringsHint) onRingsHintSeen() // T478 (A-6): a tap on the rings or on the hint sets it
    }
    Column(Modifier.fillMaxWidth()) {
        HeaderRow(
            state,
            onOpenSettings,
            onOpenLifeMode,
            onPreviousDay,
            onNextDay,
            onOpenCoach,
            onOpenRecentlyDeleted,
            onOpenMyFoods,
            onOpenCalendar,
            openLegend,
        )
        // T478 (A-6, P1): one time, after the first-Today tour — the rings have words behind a tap.
        if (state.ringsHint) {
            Box(
                Modifier.align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = openLegend)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.rings_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (legend) RingsLegend(state, onDismiss = { legend = false })
}

@Composable
private fun HeaderRow(
    state: TodayUiState,
    onOpenSettings: () -> Unit,
    onOpenLifeMode: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
    onOpenMyFoods: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenLegend: () -> Unit,
) {
    // P5-01 (BUG-079): at 200 % text the greeting and the chips get the full width (rows of their own) — beside the
    // arrows, rings, gear and avatar „Good afternoon“ broke mid-word and „This week: 3 of 3“ took three lines.
    val large = androidx.compose.ui.platform.LocalDensity.current.fontScale >= app.kalil.ui.components.STACK_FONT_SCALE
    val greeting = state.greeting?.let { stringResource(greetingRes(it)) }
    val chips: @Composable () -> Unit = { HeaderChips(state) }
    if (large && greeting != null) {
        Text(
            greeting,
            style = MaterialTheme.typography.headlineSmall.copy(
                lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
            ),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
    }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // ‹ day › (T318, U-D-06): step a day back to fix a forgotten meal; the calendar by the date jumps (T416).
        IconButton(
            onClick = onPreviousDay,
            enabled = state.dayOffset < TodayViewModel.MAX_DAYS_BACK,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_previous_day),
            )
        }
        Column(Modifier.weight(1f)) {
            // DR-32: a time-of-day greeting (headlineSmall, §H), the date under it, and the logging streak.
            if (greeting != null && !large) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall)
            }
            // A FlowRow: at 200 % text the calendar moves under the date instead of squeezing it.
            androidx.compose.foundation.layout.FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    formatDay(state.day),
                    style = if (greeting != null) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    color = if (greeting != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                // T416 (L9, P8): the calendar to any past day, next to the date it changes (the Diary tab is the other
                // way). In the FlowRow: at 200 % it moves under the date instead of squeezing it.
                IconButton(onClick = onOpenCalendar) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.history_open_calendar),
                    )
                }
                if (!large) chips()
            }
            if (!large) LifeModeChip(state, onOpenLifeMode)
        }
        if (state.dayOffset > -app.kalil.core.food.CopyPlan.MAX_DAYS_AHEAD) { // CR-07: up to a week ahead
            IconButton(onClick = onNextDay) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_day),
                )
            }
        }
        Box(
            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(onClickLabel = stringResource(R.string.rings_legend_open), onClick = onOpenLegend),
            contentAlignment = Alignment.Center,
        ) { TripleRings(state.logRing, state.waterRing, state.moveRing) }
        // R-17 / A-09: Settings has its own visible gear (P5); the menu keeps life mode and Claude.
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
        }
        // Avatar → Settings & Life mode (002 US-D3 #1).
        var menu by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.cd_avatar_menu))
            }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.settings_title)) },
                    onClick = {
                        menu = false
                        onOpenSettings()
                    },
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.life_mode_menu)) },
                    onClick = {
                        menu = false
                        onOpenLifeMode()
                    },
                )
                // Re-audit E-04: the coach needs only the Google key — never hidden behind the Claude tab.
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.coach_menu)) },
                    onClick = {
                        menu = false
                        onOpenCoach()
                    },
                )
                // DR-04: deleted meals, water, weights and workouts come back from here (30 days).
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.recently_deleted_title)) },
                    onClick = {
                        menu = false
                        onOpenRecentlyDeleted()
                    },
                )
                // P8 (owner): My foods from Today too, not only from the add sheet and Settings.
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.my_foods_title)) },
                    onClick = {
                        menu = false
                        onOpenMyFoods()
                    },
                )
            }
        }
    }
    if (large) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { chips() }
        LifeModeChip(state, onOpenLifeMode, Modifier.padding(horizontal = 16.dp))
    }
}

/** The header's day words: „Tomorrow · planned“ and the week's consistency chip (beside the date, or under it). */
@Composable
private fun HeaderChips(state: TodayUiState) {
    // FT2-09: a day ahead says so — "Tomorrow · planned" or "Planned" — never looks like today.
    if (state.dayOffset < 0) {
        Text(
            stringResource(
                if (state.dayOffset == -1) R.string.today_ahead_tomorrow else R.string.today_ahead_planned,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    // 008 FR-E61: consistency, not a streak — today only, none in Sick/Break, none with nothing to count.
    val paused = !app.kalil.core.lifemode.LifeModeRules.effects(state.lifeMode).showTargets
    // BUG-032: the open state lives outside the chip's condition, so it survives a process death.
    var consistencySheet by rememberSaveable { mutableStateOf(false) }
    val week = state.consistency.week
    if (week != null && state.dayOffset == 0 && !paused) {
        ConsistencyChip(week, { consistencySheet = true })
        if (consistencySheet) ConsistencySheet(state.consistency.bars) { consistencySheet = false }
    }
}

/** A neutral chip (never a data colour) that says which life mode is on; tap to change. */
@Composable
private fun LifeModeChip(state: TodayUiState, onOpenLifeMode: () -> Unit, modifier: Modifier = Modifier) {
    if (state.lifeMode == app.kalil.core.layout.LifeMode.NORMAL) return
    val name = stringResource(app.kalil.ui.lifemode.modeName(state.lifeMode))
    val cd = stringResource(R.string.life_mode_chip_cd, name)
    androidx.compose.material3.AssistChip(
        onClick = onOpenLifeMode,
        label = { Text(name) },
        modifier = modifier.semantics { contentDescription = cd },
    )
}

@Composable
private fun Hero(state: TodayUiState, onPending: (() -> Unit)? = null) {
    val e = state.energy
    val over = e.overKcal > 0
    // DR-30: the hero numbers roll on the value spring; TalkBack reads the exact numbers (cd below).
    val shown = animatedCount(if (over) e.overKcal else e.remainingKcal, "hero")
    val eaten = animatedCount(e.eatenKcal, "eaten")
    val value = if (over) "+${formatNumber(shown)}" else formatNumber(shown)
    val caption = stringResource(leftCaption(state, over))
    val fraction = ltr("${formatNumber(eaten)} / ${formatNumber(e.targetKcal)}")
    val consumed = stringResource(R.string.today_consumed_of, fraction)
    val cd = if (over) {
        stringResource(R.string.today_ring_cd_over, formatNumber(e.overKcal), formatNumber(e.targetKcal))
    } else {
        stringResource(
            ringCd(state), // FT2-09, FT3-04
            formatNumber(e.remainingKcal),
            formatNumber(e.targetKcal),
        )
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        KalilRing(
            progress = e.progress,
            value = value,
            unit = stringResource(R.string.unit_kcal),
            caption = "$caption\n$consumed",
            contentDescription = cd,
            size = 220.dp,
            hero = true,
        )
        PendingPhotosLine(state.pendingPhotos, onPending)
        val medHero = LocalMedHero.current // 009 T570: null while the module is off (the 1.7.0 hero)
        val proteinText = stringResource(
            if (medHero?.firstMeal == true) R.string.med_protein_first else R.string.today_protein,
            ltr("${formatNumber(state.proteinG)} / ${formatNumber(state.proteinTargetG)}"),
        )
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) {
                contentDescription =
                    proteinText
            },
        ) {
            Text(proteinText, style = MaterialTheme.typography.labelLarge)
            val reduced = app.kalil.ui.theme.rememberReduceMotion()
            val protein by androidx.compose.animation.core.animateFloatAsState(
                if (state.proteinTargetG >
                    0
                ) {
                    (state.proteinG.toFloat() / state.proteinTargetG).coerceIn(0f, 1f)
                } else {
                    0f
                },
                app.kalil.ui.theme.KalilMotion.ringFill(reduced),
                label = "protein",
            )
            LinearProgressIndicator(
                progress = { protein },
                color = KalilTheme.data.protein,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                drawStopIndicator = {},
            )
        }
    }
}

/**
 * 008 FR-E24 (P1): while photos wait for details the total is never mistaken for complete — „+ 2 תמונות ממתינות“
 * under it.
 */
@Composable
private fun PendingPhotosLine(count: Int, onOpen: (() -> Unit)?) {
    if (count <= 0) return
    val text = androidx.compose.ui.platform.LocalResources.current.getQuantityString(
        R.plurals.pending_photos_line,
        count,
        count,
    )
    // 008 FR-E24: a tap opens the close-day sheet, where each photo gets its details.
    if (onOpen != null) {
        androidx.compose.material3.TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** DR-33: the kcal ring on the end side of the fasting split hero (no protein bar: there is no room). */
@Composable
private fun CompactRing(state: TodayUiState) {
    val e = state.energy
    val over = e.overKcal > 0
    val value = formatNumber(if (over) e.overKcal else e.remainingKcal).let { if (over) "+$it" else it }
    val cd = if (over) {
        stringResource(R.string.today_ring_cd_over, formatNumber(e.overKcal), formatNumber(e.targetKcal))
    } else {
        stringResource(
            ringCd(state), // FT2-09, FT3-04
            formatNumber(e.remainingKcal),
            formatNumber(e.targetKcal),
        )
    }
    KalilRing(
        progress = e.progress,
        value = value,
        unit = stringResource(R.string.unit_kcal),
        caption = stringResource(leftCaption(state, over)),
        contentDescription = cd,
        size = 120.dp,
    )
}

/**
 * FT2-09: a day ahead is planned, not "left today" (FT3-09: over target there is "as planned", no "tomorrow"). FT3-04:
 * an earlier day says "left that day".
 */
private fun ringCd(state: TodayUiState): Int = when {
    state.dayOffset < 0 -> R.string.today_ring_cd_planned
    state.dayOffset > 0 -> R.string.today_ring_cd_past
    else -> R.string.today_ring_cd
}

internal fun leftCaption(state: TodayUiState, over: Boolean): Int = when {
    over && state.dayOffset < 0 -> R.string.today_planned_over_caption
    over -> R.string.today_over_caption
    state.dayOffset < 0 -> R.string.today_planned_caption
    state.dayOffset > 0 -> R.string.past_left_caption
    else -> R.string.today_left_caption
}

/** 008 FR-E50: the yesterday card's „להשלים“ → the close-day sheet for that day; „לא עכשיו“ (true = the card). */
class MorningActions(val onYesterday: (String) -> Unit = {}, val onHide: (Boolean) -> Unit = {})

/** The NextActionCard's non-capture buttons (DR-B02). */
private class NextActions(
    val onOpenLifeMode: () -> Unit,
    val onAddWater: (Int) -> Unit,
    val onOpenClaude: () -> Unit,
    val day: String = "",
    val morning: MorningActions = MorningActions(),
    val home: HomeNext = HomeNext(),
)

/** 011 A-14: the next step's meal buttons — his usual, the craving flow from 14:00, and whether Claude is here. */
internal class HomeNext(
    val usual: UsualChip? = null,
    val usualSlot: MealSlot? = null,
    val onUsual: (UsualChip) -> Unit = {},
    val onCraving: (() -> Unit)? = null,
    val claude: Boolean = true,
)

@Composable
private fun NextAction(
    action: NextAction,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    more: NextActions,
    lapse: app.kalil.core.day.Lapse? = null,
) {
    val m = Modifier.padding(horizontal = 16.dp)
    // FR-E70: the kind line sits in the yesterday card; else a one-line card above the hero (not over FR-E52's card).
    if (lapse != null && action !is NextAction.Yesterday && action != NextAction.SuggestLifeMode) {
        Column {
            LapseCard(lapse, { more.morning.onHide(false) }, m.padding(bottom = 8.dp))
            NextActionHero(action, onCapture, more, lapse)
        }
    } else {
        NextActionHero(action, onCapture, more, lapse)
    }
}

@Composable
private fun NextActionHero(
    action: NextAction,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    more: NextActions,
    lapse: app.kalil.core.day.Lapse?,
) {
    val m = Modifier.padding(horizontal = 16.dp)
    val snap = stringResource(R.string.action_snap)
    when (action) {
        // FR-E52: two quiet days — the life-mode card speaks with line B's words.
        NextAction.SuggestLifeMode -> NextActionCard(
            stringResource(R.string.lapse_back),
            stringResource(R.string.next_life_mode_action),
            more.onOpenLifeMode,
            m,
            line = stringResource(R.string.next_life_mode_text),
        )
        is NextAction.Yesterday -> YesterdayCard(
            action,
            lapse,
            { more.morning.onYesterday(LocalDate.parse(more.day).minusDays(1).toString()) },
            { more.morning.onHide(true) },
            m,
        )
        is NextAction.FastClosesSoon -> NextActionCard(
            stringResource(
                if (action.cutOff) R.string.next_cutoff_closes else R.string.next_fast_closes,
                formatNumber(action.minutes),
            ),
            snap,
            { onCapture(CaptureMethod.CLAUDE, null) },
            m,
        )
        // ux-flows §2.3 example: "💧 a glass of water — 1,250/2,500".
        is NextAction.DrinkWater -> NextActionCard(
            stringResource(R.string.next_water, ltr("${formatNumber(action.ml)}/${formatNumber(action.goalMl)}")),
            ltr(stringResource(R.string.water_add_250)),
            { more.onAddWater(WATER_STEP_ML) },
            m,
        )
        is NextAction.ClaudeNudge -> NextActionCard(
            action.title,
            stringResource(R.string.next_claude_open),
            more.onOpenClaude,
            m,
        )
        is NextAction.SnapMeal, is NextAction.LogMissed, NextAction.SnapFirstMeal -> {
            val slot = (action as? NextAction.SnapMeal)?.slot ?: (action as? NextAction.LogMissed)?.slot
            val text = when (action) {
                is NextAction.SnapMeal -> stringResource(R.string.next_meal_due, stringResource(slotName(action.slot)))
                is NextAction.LogMissed ->
                    stringResource(R.string.next_log_missed, stringResource(slotName(action.slot)))
                else -> stringResource(R.string.next_first_meal)
            }
            val home = more.home
            // His usual for the meal that is due (the first meal of the day: the one the usual is for).
            val usual = home.usual?.takeIf { slot == null || home.usualSlot == slot }
            MealDueCard(
                text,
                slot ?: home.usualSlot.takeIf { usual != null },
                usual,
                home.onUsual,
                { onCapture(CaptureMethod.FAVORITE, it) },
                { onCapture(CaptureMethod.CLAUDE, slot) }.takeIf { home.claude },
                m,
            )
        }
        // The card is an anchor (US-D3 #2): with nothing to do it stays, calmly. From 14:00 „בא לי לנשנש“ (FR-H03).
        else -> {
            val home = more.home
            val text = stringResource(if (home.claude) R.string.next_none else R.string.next_none_plain)
            when {
                home.onCraving != null ->
                    NextActionCard(text, stringResource(R.string.craving_chip), home.onCraving, m)
                home.claude -> NextActionCard(text, snap, { onCapture(CaptureMethod.CLAUDE, null) }, m)
                else -> NextActionCard(
                    text,
                    stringResource(R.string.area_quick_add_cd),
                    { onCapture(CaptureMethod.FAVORITE, null) },
                    m,
                )
            }
        }
    }
}

@Composable
private fun RingsLegend(state: TodayUiState, onDismiss: () -> Unit) {
    val colors = app.kalil.ui.theme.KalilTheme.data
    val pct = { v: Float -> (v.coerceIn(0f, 1f) * PERCENT).toInt() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rings_legend_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendRow(colors.calories, stringResource(R.string.rings_legend_log, pct(state.logRing)))
                LegendRow(colors.water, stringResource(R.string.rings_legend_water, pct(state.waterRing)))
                LegendRow(colors.movement, stringResource(R.string.rings_legend_move, pct(state.moveRing)))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.rings_legend_close))
            }
        },
    )
}

@Composable
private fun LegendRow(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(12.dp).background(color, androidx.compose.foundation.shape.CircleShape))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HeroSlot(
    hero: app.kalil.core.layout.Hero,
    state: TodayUiState,
    onOpenProgress: () -> Unit,
    fast: FastActions = FastActions(),
    onPending: (() -> Unit)? = null,
    calmBubble: app.kalil.ui.components.BubbleKind? = null,
) {
    // One hero height for every variant: the anchors below never move between states (US-D3 #2, F15 G2).
    Box(Modifier.fillMaxWidth().heightIn(min = HERO_MIN_HEIGHT), contentAlignment = Alignment.Center) {
        HeroContent(hero, state, onOpenProgress, fast, onPending, calmBubble)
    }
}

/**
 * 013 A-21 (placement-map row 11): Sick → SICK_DAY, Break → BREAK replace the CALM hero's icon — Today's only bubble.
 * Travel keeps the normal hero; with the medication module showing anything on Today there is none (P13).
 */
internal fun calmBubble(
    mode: app.kalil.core.layout.LifeMode,
    medication: Boolean,
): app.kalil.ui.components.BubbleKind? =
    when {
        medication -> null
        mode == app.kalil.core.layout.LifeMode.SICK -> app.kalil.ui.components.BubbleKind.SICK_DAY
        mode == app.kalil.core.layout.LifeMode.BREAK -> app.kalil.ui.components.BubbleKind.BREAK
        else -> null
    }

@Composable
private fun HeroContent(
    hero: app.kalil.core.layout.Hero,
    state: TodayUiState,
    onOpenProgress: () -> Unit,
    fast: FastActions,
    onPending: (() -> Unit)?,
    calmBubble: app.kalil.ui.components.BubbleKind? = null,
) {
    // Hidden delight #1 (002 T237): long-press the ring → a mini timeline of the day (TalkBack: long-press action).
    var timeline by rememberSaveable { mutableStateOf(false) } // F1-36a
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    if (timeline) DayTimelineSheet(state, onDismiss = { timeline = false })
    when (hero) {
        // Ring → Progress › target (shared element, US-D5 #1).
        app.kalil.core.layout.Hero.RING -> Box(
            Modifier.kalilShared(app.kalil.ui.navigation.SharedKeys.RING)
                .combinedClickable(
                    onClickLabel = stringResource(R.string.cd_open_progress),
                    onClick = onOpenProgress,
                    onLongClickLabel = stringResource(R.string.timeline_title),
                    onLongClick = {
                        haptics.perform(app.kalil.ui.haptics.KalilHaptic.LONG_PRESS) // DR-29
                        timeline = true
                    },
                    hapticFeedbackEnabled = false,
                ),
        ) {
            Column {
                Hero(state, onPending)
                // Eating window / cut-off open: the fasting card stays under the ring (review: was lost).
                // (Only these states: a fast starting while Today is visible must not push the anchors — F15 M1.)
                if (state.fasting is app.kalil.core.habits.FastState.Eating ||
                    state.fasting is app.kalil.core.habits.FastState.Open
                ) {
                    FastingCard(
                        state.fasting,
                        state.fastLiftedToday,
                        Modifier.padding(16.dp),
                        fast.takeIf { state.dayOffset == 0 },
                    )
                }
            }
        }
        // The fasting hero while fasting; if the fast ended while Today was open, the ring (never an empty box).
        app.kalil.core.layout.Hero.FASTING -> when (val fasting = state.fasting) {
            // DR-33: the split hero — the fasting timer (start side) and the kcal ring (end side).
            is app.kalil.core.habits.FastState.Fasting -> FastingSplitHero(
                fasting,
                state.fastTimes,
                state.fastStreak,
                state.fastHistory,
                fast.takeIf { state.dayOffset == 0 },
            ) { CompactRing(state) }
            is app.kalil.core.habits.FastState.KitchenClosed ->
                FastingCard(
                    state.fasting,
                    state.fastLiftedToday,
                    Modifier.padding(horizontal = 16.dp),
                    fast.takeIf { state.dayOffset == 0 },
                )
            else -> Hero(state, onPending)
        }
        app.kalil.core.layout.Hero.CALM -> app.kalil.ui.components.SpotlightTile(
            icon = Icons.Rounded.SelfImprovement,
            title = stringResource(R.string.calm_title),
            body = stringResource(R.string.calm_body),
            accent = MaterialTheme.colorScheme.onSecondaryContainer, // neutral, never a data color (FR-D09)
            actionLabel = null,
            onAction = {},
            modifier = Modifier.padding(horizontal = 16.dp),
            bubble = calmBubble,
        )
    }
}

/** The one spotlight (US-D3 #1): only this slot changes between states. */
@Composable
private fun Spotlight(
    spot: app.kalil.core.layout.Spotlight,
    movement: app.kalil.ui.movement.MovementUi,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onMicroDone: () -> Unit,
    note: ClaudeNoteUi? = null,
    onOpenClaude: () -> Unit = {},
) {
    val m = Modifier.padding(horizontal = 16.dp)
    when (spot) {
        is app.kalil.core.layout.Spotlight.MealWindow -> app.kalil.ui.components.SpotlightTile(
            Icons.Rounded.PhotoCamera,
            stringResource(R.string.spot_meal_title, stringResource(slotName(spot.slot))),
            stringResource(R.string.spot_meal_body),
            KalilTheme.data.calories,
            stringResource(R.string.action_snap),
            { onCapture(CaptureMethod.CLAUDE, spot.slot) },
            m,
        )
        app.kalil.core.layout.Spotlight.Workout -> {
            val type = movement.summary?.plannedToday?.type
            app.kalil.ui.components.SpotlightTile(
                Icons.Rounded.FitnessCenter,
                stringResource(
                    R.string.spot_workout_title,
                    type?.let { stringResource(app.kalil.movement.workoutTypeName(it)) } ?: "",
                ),
                stringResource(R.string.spot_workout_body),
                KalilTheme.data.movementStrong,
                stringResource(R.string.tile_log),
                { onCapture(CaptureMethod.WORKOUT, null) },
                m,
            )
        }
        app.kalil.core.layout.Spotlight.MicroWorkout -> app.kalil.ui.components.SpotlightTile(
            Icons.Rounded.SelfImprovement,
            stringResource(R.string.spot_micro_title),
            stringResource(R.string.spot_micro_body),
            KalilTheme.data.movementStrong,
            ltr("+1"),
            onMicroDone,
            m,
        )
        // DR-28 (ux-flows §2.6): the latest unread Claude card, collapsed, with "All messages".
        app.kalil.core.layout.Spotlight.ClaudeNote -> if (note != null) {
            app.kalil.ui.components.SpotlightTile(
                Icons.Rounded.AutoAwesome,
                note.title.ifBlank { stringResource(R.string.spot_claude_title) },
                note.body.ifBlank { stringResource(R.string.spot_claude_title) },
                MaterialTheme.colorScheme.onSecondaryContainer, // neutral: Claude is not a data color
                stringResource(R.string.spot_claude_all),
                onOpenClaude,
                m,
                onClick = onOpenClaude,
                onClickLabel = stringResource(R.string.cd_open_claude),
                bodyMaxLines = 2,
            )
        }
    }
}

fun slotName(slot: MealSlot) = when (slot) {
    MealSlot.BREAKFAST -> R.string.slot_breakfast
    MealSlot.LUNCH -> R.string.slot_lunch
    MealSlot.DINNER -> R.string.slot_dinner
    MealSlot.SNACK -> R.string.slot_snack
    MealSlot.OTHER -> R.string.slot_other
}

private fun greetingRes(part: app.kalil.core.today.DayPart) = when (part) {
    app.kalil.core.today.DayPart.MORNING -> R.string.greeting_morning
    app.kalil.core.today.DayPart.AFTERNOON -> R.string.greeting_afternoon
    app.kalil.core.today.DayPart.EVENING -> R.string.greeting_evening
    app.kalil.core.today.DayPart.NIGHT -> R.string.greeting_night
}

@Composable
private fun formatDay(day: String): String {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return ""
    return date.format(
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]),
    )
}

@Composable
internal fun formatKg(kg: Double): String =
    NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 1 }.format(kg)

/**
 * T418 (US-L9, G14) "אתה בדרך כלל אוכל ארוחת צהריים ב-14:00. להזיז?" — two answers, both one tap: move the window
 * (and its reminder) to his usual time, or keep it (not asked again for 14 days).
 */
@Composable
internal fun MealMoveCard(move: app.kalil.core.reminders.MoveSuggestion, onAnswer: (Boolean) -> Unit) {
    val name = stringResource(slotName(move.slot)).lowercase(LocalConfiguration.current.locales[0])
    val at = app.kalil.ui.components.ltrRun(hhmm(move.suggested.startMin))
    Surface(
        shape = app.kalil.ui.theme.HeroShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.meal_move_text, name, at),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            // FT2-04: at large text the two answers stack (full width), so neither breaks mid-word.
            val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= LARGE_FONT
            val no: @Composable () -> Unit = {
                androidx.compose.material3.TextButton(
                    onClick = { onAnswer(false) },
                    modifier = Modifier.heightIn(min = 48.dp).then(if (stacked) Modifier.fillMaxWidth() else Modifier),
                ) { Text(stringResource(R.string.meal_move_no)) }
            }
            val yes: @Composable () -> Unit = {
                androidx.compose.material3.Button(
                    onClick = { onAnswer(true) },
                    modifier = Modifier.heightIn(min = 48.dp).then(if (stacked) Modifier.fillMaxWidth() else Modifier),
                ) { Text(stringResource(R.string.meal_move_yes, at)) }
            }
            if (stacked) {
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    yes()
                    no()
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    no()
                    yes()
                }
            }
        }
    }
}

/** ux-flows §1.7: "mark day complete" — tells the weekly target update this day is fully logged (T074). */
@Composable
internal fun DayFooter(
    state: TodayUiState,
    onCloseDay: () -> Unit,
    onReopen: () -> Unit,
) {
    // 008 FR-E04, FR-E09: the switch became a door — open → „לסגור את היום“ (the sheet); closed → its state + reopen.
    androidx.compose.foundation.layout.Column(
        // 014 T664 (FR-V10): the frame keeps the bottom stack (nav, „+“, change bar) out of the list: no FAB lane.
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
    ) {
        val closed = state.dayState
        if (closed == null) {
            androidx.compose.material3.OutlinedButton(
                onClick = onCloseDay,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    when (state.dayOffset) {
                        0 -> stringResource(R.string.close_day_open_footer)
                        else -> app.kalil.ui.closeday.closeDayTitle(state.day, false, state.dayOffset == 1)
                    },
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    stringResource(app.kalil.ui.closeday.closedText(closed)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.TextButton(onClick = onReopen, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.close_day_reopen))
                }
            }
        }
    }
}

internal const val WATER_STEP_ML = 250

/** FT2-04: from this font scale the meal-move answers stack. */
private const val LARGE_FONT = 1.5f

private val BENTO_GAP = 12.dp
private const val PERCENT = 100
private const val MINUTES_PER_HOUR = 60
private val HERO_MIN_HEIGHT = 300.dp
private const val FALLBACK_MINUTE = 13 * MINUTES_PER_HOUR

@KalilPreviews
@Composable
private fun TodayPreview() = KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) }

@Composable
private fun CoachMark(step: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val text = when (step) {
        0 -> R.string.coach_ring
        1 -> R.string.coach_next
        else -> R.string.coach_1
    }
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics {
            liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
            Text(
                stringResource(R.string.coach_step, formatNumber(step + 1), formatNumber(COACH_MARKS)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                stringResource(text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                androidx.compose.material3.TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.coach_skip))
                }
                androidx.compose.material3.TextButton(onClick = onNext) {
                    Text(stringResource(if (step < COACH_MARKS - 1) R.string.coach_next_tip else R.string.coach_done))
                }
            }
        }
    }
}

private const val COACH_MARKS = app.kalil.data.settings.SettingsStore.COACH_MARKS

/** The day in time order: meals and water with their times (hidden delight, never needed for anything). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DayTimelineSheet(state: TodayUiState, onDismiss: () -> Unit) {
    val water = stringResource(R.string.timeline_water)
    val kcal = stringResource(R.string.unit_kcal)
    val ml = stringResource(R.string.unit_ml)
    val meals = state.meals.flatMap { m ->
        m.entries.map { it.time to "${it.name} · ${ltr("${formatNumber(it.kcal)} $kcal")}" }
    }
    val drinks = state.waterEntries.map { it.time to "$water · ${ltr("${formatNumber(it.ml)} $ml")}" }
    // In logical-day order: 01:30 after midnight belongs after 23:00 (the day starts at 04:00).
    val rows = (meals + drinks).sortedBy { (time, _) ->
        val (h, m) = time.split(":").map { it.toIntOrNull() ?: 0 }
        Math.floorMod(h * MINUTES_PER_HOUR + m - DAY_START_MIN, MINUTES_PER_DAY_UI)
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.timeline_title), style = MaterialTheme.typography.titleLarge)
            if (rows.isEmpty()) {
                Text(
                    stringResource(R.string.timeline_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            rows.forEach { (time, what) ->
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text(ltr(time), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp))
                    Text(what, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private const val DAY_START_MIN = 4 * 60
private const val MINUTES_PER_DAY_UI = 24 * 60

/** F1-36a: the break-fast question waiting for an answer (method and meal) survives a rotation. */
internal val PendingCaptureSaver = androidx.compose.runtime.saveable.Saver<Pair<CaptureMethod, MealSlot?>?, String>(
    save = { pending -> pending?.let { (method, slot) -> app.kalil.ui.add.CaptureKey.encode(method, slot) } },
    restore = { text -> app.kalil.ui.add.CaptureKey.decode(text) },
)
