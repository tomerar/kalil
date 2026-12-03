package app.kalil.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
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
import app.kalil.core.today.SlotState
import app.kalil.food.UndoEvent
import app.kalil.food.collectLatestWhileResumed
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.components.BackupBanner
import app.kalil.ui.components.CaptureAction
import app.kalil.ui.components.EntryRow
import app.kalil.ui.components.EntryRowMenu
import app.kalil.ui.components.KalilPreviews
import app.kalil.ui.components.KalilRing
import app.kalil.ui.components.MealSlotSection
import app.kalil.ui.components.MealSlotState
import app.kalil.ui.components.MetricTile
import app.kalil.ui.components.NextActionCard
import app.kalil.ui.components.TripleRings
import app.kalil.ui.components.animatedCount
import app.kalil.ui.components.formatCompact
import app.kalil.ui.components.formatNumber
import app.kalil.ui.components.itemAmountText
import app.kalil.ui.components.ltr
import app.kalil.ui.navigation.kalilShared
import app.kalil.ui.theme.KalilTheme
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.launch
import java.io.File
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
    onOpenEntry: (EntryUi) -> Unit = {},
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
    /** T403: open the edit sheet for this meal (e.g. Review › "Enter manually"); [onEditRequestHandled] clears it. */
    editRequest: String? = null,
    onEditRequestHandled: () -> Unit = {},
    /** 005 T473 (A-10 rule 7): the craving sheet opened by his tap (the chip, + › בא לי לנשנש) — a loop stat. */
    onCravingOpen: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // T403 (US-L1, G21): a logged meal opens the edit sheet over Today. A new session per opening = a fresh form.
    var editEntry by rememberSaveable { mutableStateOf<String?>(null) }
    var editSession by rememberSaveable { mutableStateOf("") }
    var calendarSheet by rememberSaveable { mutableStateOf(false) }
    // 008 FR-E04: the close-day sheet for this logical day (kept across rotation and process death); null = closed.
    var closeDaySheet by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(editRequest) {
        editRequest?.let {
            editSession = app.kalil.data.repo.DayClock.newId()
            editEntry = it
            onEditRequestHandled()
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val sheetScope = rememberCoroutineScope()
    val notSavedText = stringResource(R.string.snack_edit_not_saved)
    val changedText = stringResource(R.string.snack_edit_not_saved_changed)
    val restoreLabel = stringResource(R.string.action_restore_draft)
    val sheetContext = LocalContext.current
    editEntry?.let { id ->
        val sheet = hiltViewModel<app.kalil.ui.edit.EditEntryViewModel>(key = "edit-$editSession")
        LaunchedEffect(sheet, id) { sheet.open(id) }
        app.kalil.ui.edit.EditEntrySheet(
            sheet,
            onClose = { editEntry = null },
            // FT2-01: the meal stays as it was; Keep editing reopens the same sheet (same session) with his draft.
            // FT3-01: the snackbar says why. CR3-02: the session travels with the event - a stale snackbar's Keep
            // editing reopens this draft, never another meal's sheet opened since.
            onNotSaved = { why ->
                val session = editSession
                editEntry = null
                val text = if (why == app.kalil.ui.edit.NotSaved.MEAL_CHANGED) changedText else notSavedText
                sheetScope.launch {
                    if (snackbar.showUndo(text, restoreLabel, talkBackOn(sheetContext))) {
                        editSession = session
                        editEntry = id
                    }
                }
            },
        )
    }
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
    var weightDialog by remember { mutableStateOf(false) }
    // Each widget tap opens the dialog once: coming back to Today never reopens it (review).
    var handledWeight by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(weightRequest) {
        if (weightRequest > handledWeight) {
            handledWeight = weightRequest
            weightDialog = true
        }
    }
    val logged = stringResource(R.string.snack_logged)
    // 008 FR-E21: „צלם לאחר כך“ — the camera; the photo is kept and logged by the view model (once per entry id).
    val snapNow = app.kalil.ui.closeday.rememberSnapNow(viewModel::snapNow)
    val snapFailed = stringResource(R.string.snap_failed)
    var handledCloseDay by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(closeDayRequest.first) {
        if (closeDayRequest.first > handledCloseDay) {
            handledCloseDay = closeDayRequest.first
            closeDayRequest.second?.let { closeDaySheet = it }
        }
    }
    var handledSnapNow by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(snapNowRequest) {
        if (snapNowRequest > handledSnapNow) {
            handledSnapNow = snapNowRequest
            snapNow.launch(viewModel.clockSlot())
        }
    }
    val deleted = stringResource(R.string.snack_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val waterRemoved = stringResource(R.string.snack_drink_removed)
    val mlUnit = stringResource(R.string.unit_ml)
    val edited = stringResource(R.string.snack_edited)
    val moved = stringResource(R.string.snack_moved)
    val copied = stringResource(R.string.snack_copied)
    val replaced = stringResource(R.string.snack_claude_updated)
    val saveToMyFoods = stringResource(R.string.quick_save_action)
    var quickSave by rememberSaveable { mutableStateOf<Double?>(null) }
    val resources = androidx.compose.ui.platform.LocalResources.current
    var waterSheet by rememberSaveable { mutableStateOf(false) }
    var focusEntry by remember { mutableStateOf<String?>(null) }
    // DR-35: the new entry glows for 2 s (ux-flows §2 "after any log … a 2-second highlight").
    var highlightEntry by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlightEntry) {
        if (highlightEntry != null) {
            kotlinx.coroutines.delay(app.kalil.ui.theme.KalilMotion.HIGHLIGHT_MILLIS)
            highlightEntry = null
        }
    }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // NEW-10, R2-08: an Undo offered again (Today left RESUMED while its snackbar showed, or was recreated by a
    // rotation) does its one-time steps once.
    val context = LocalContext.current
    LaunchedEffect(lifecycle) {
        // G20: a new action replaces the shown snackbar (latest wins: the older one is simply kept, never undone).
        viewModel.undo.collectLatestWhileResumed(lifecycle) { event ->
            if (viewModel.firstShow(event) && event is UndoEvent.Logged) {
                viewModel.onLogged(event.entryId) // off-schedule → check-in
                focusEntry = event.entryId // F16 M1: Today scrolls to the new entry
                highlightEntry = event.entryId
            }
            val text = when (event) {
                is UndoEvent.Logged -> event.snapSlot?.let { slot ->
                    if (slot == MealSlot.OTHER) {
                        resources.getString(R.string.snap_saved_other)
                    } else {
                        resources.getString(R.string.snap_saved, resources.getString(slotName(slot)))
                    }
                } ?: logged
                // CR-13 / FT-03 (G11): "Item deleted", or "Meal deleted · 3 items".
                is UndoEvent.Deleted -> viewModel.deletedItemCount(listOf(event.entryId)).let { n ->
                    if (n > 1) resources.getQuantityString(R.plurals.snack_deleted_meal, n, n) else deleted
                }
                // T414e: "נשמר · בטל" — Saved · Coffee · 200 ml, with Undo.
                is UndoEvent.WaterLogged -> resources.getString(
                    R.string.snack_drink_saved,
                    resources.getString(
                        R.string.drinks_amount,
                        resources.getString(drinkNameRes(event.drink)),
                        app.kalil.ui.components.ltrRun("${event.ml} $mlUnit"),
                    ),
                )
                is UndoEvent.WaterDeleted -> waterRemoved
                is UndoEvent.DrinkEdited -> edited
                is UndoEvent.Edited -> edited
                // FT-21: says where — "Moved to Lunch", with the day when it is another one.
                is UndoEvent.Moved -> viewModel.movedTo(event)?.let { (slot, day) ->
                    val meal = resources.getString(slotName(slot))
                    val locale = resources.configuration.locales[0]
                    val where = if (day == viewModel.state.value.day) meal else "$meal · ${movedDay(day, locale)}"
                    resources.getString(R.string.snack_moved_to, where)
                } ?: moved
                is UndoEvent.Copied -> copied
                is UndoEvent.Replaced -> replaced // T420b: a Claude correction updated the meal (G10)
                // 008 FR-E06, FR-E09: the day's state or a skip changed — what changed, with Undo.
                is UndoEvent.DayChanged -> dayChangedText(resources, event)
                is UndoEvent.DeletedMany -> viewModel.deletedItemCount(
                    event.entryIds,
                ).coerceAtLeast(event.entryIds.size)
                    .let { n -> resources.getQuantityString(R.plurals.snack_deleted_many, n, n) }
            }
            // Consumed once the snackbar ended (dismissed, timed out, Undo) — never before it was seen (NEW-10).
            val quick = (event as? UndoEvent.Logged)?.quickKcal
            if (quick != null) {
                // 007 T525 (A-16): a quick-calories log also offers „שמור לאוכל שלי“.
                var choice = QuickChoice.NONE
                viewModel.offerUndo(event) {
                    choice = snackbar.showQuickUndo(text, undoLabel, saveToMyFoods, talkBackOn(context))
                    choice == QuickChoice.UNDO
                }
                when (choice) {
                    QuickChoice.UNDO -> viewModel.undo(event)
                    QuickChoice.SAVE -> quickSave = quick
                    QuickChoice.NONE -> Unit
                }
                return@collectLatestWhileResumed
            }
            val undo = viewModel.offerUndo(event) { snackbar.showUndo(text, undoLabel, talkBackOn(context)) }
            if (undo) viewModel.undo(event)
        }
    }
    // T405: selection mode lives in the view model (it survives rotation); its plain messages go to the snackbar.
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val allSelected by viewModel.allPicked.collectAsStateWithLifecycle()
    val selectionCleared = stringResource(R.string.select_cleared)
    val savedAsMeal = stringResource(R.string.select_saved_meal)
    val usualDismissed = stringResource(R.string.usual_chip_dismissed)
    LaunchedEffect(Unit) {
        viewModel.notices.collect { n ->
            when (n) {
                // 006 A-10 (P9): "won't be suggested · Undo"
                TodayNotice.USUAL_DISMISSED ->
                    if (snackbar.showUndo(usualDismissed, undoLabel, talkBackOn(context))) viewModel.undoUsualDismiss()
                TodayNotice.SELECTION_CLEARED -> snackbar.showSnackbar(selectionCleared)
                TodayNotice.SAVED_AS_MEAL -> snackbar.showSnackbar(savedAsMeal)
                TodayNotice.SNAP_FAILED -> snackbar.showSnackbar(snapFailed)
            }
        }
    }
    // 007 T525: the name dialog of a quick entry saved from its snackbar, then „נשמר לאוכל שלי · בטל“.
    quickSave?.let { kcal ->
        QuickSaveDialog(onSave = { name ->
            quickSave = null
            viewModel.saveQuick(name, kcal)
        }, onDismiss = { quickSave = null })
    }
    val savedText = stringResource(R.string.quick_saved)
    // R12: the offer is state — a rotation while it shows starts this again with the same offer
    val savedOffer by viewModel.savedToMyFoods.collectAsStateWithLifecycle()
    LaunchedEffect(savedOffer) {
        val delta = savedOffer ?: return@LaunchedEffect
        val undo = snackbar.showUndo(savedText, undoLabel, talkBackOn(context))
        viewModel.savedShown()
        if (undo) viewModel.undoSave(delta)
    }
    // 007 A-9: the selection's save asks before it updates or numbers a taken name.
    val saveClash by viewModel.saveClash.collectAsStateWithLifecycle()
    saveClash?.let { app.kalil.ui.library.SaveClashDialog(it.prompt, viewModel::onSaveClash) }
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
    // FT-09: "Meal time moved · Undo" after Move on the "you usually eat…" card.
    val mealMoved = stringResource(R.string.snack_meal_time_moved)
    LaunchedEffect(Unit) {
        viewModel.mealMoveUndo.collect { before ->
            if (snackbar.showUndo(mealMoved, undoLabel, talkBackOn(context))) viewModel.undoMealMove(before)
        }
    }
    val workoutLogged = stringResource(R.string.snack_workout_logged)
    val microLogged = stringResource(R.string.snack_micro_logged)
    LaunchedEffect(Unit) {
        movementViewModel.undo.collect { u ->
            val text = if (u is app.kalil.ui.movement.MovementUndo.Workout) workoutLogged else microLogged
            if (snackbar.showUndo(text, undoLabel, talkBackOn(context))) movementViewModel.undo(u) // G20
        }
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
    var pendingCapture by remember { mutableStateOf<Pair<CaptureMethod, MealSlot?>?>(null) }
    val scope = rememberCoroutineScope()
    val medVm = hiltViewModel<app.kalil.ui.med.MedCardViewModel>()
    val medCard = medicationCardSlot(snackbar, medVm) {
        onOpenSection(app.kalil.ui.navigation.SettingsSection.MEDICATION)
    }
    val medHero = rememberMedHero(state, medVm) // 009 T570
    androidx.compose.runtime.CompositionLocalProvider(LocalMedHero provides medHero) {
        TodayScreen(
            state = state.copy(moveRing = movement.ring),
            movement = movement,
            layout = viewModel.frozenLayout,
            onOpenProgress = onOpenProgress,
            focusEntryId = focusEntry,
            onFocused = { focusEntry = null }, // scroll once, never again on later list changes (review)
            highlightEntryId = highlightEntry,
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
            onDeleteEntry = { viewModel.deleteEntry(it) },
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
            onOpenEntry = { e ->
                if (e.needsReview) {
                    onOpenEntry(e)
                } else {
                    editSession = app.kalil.data.repo.DayClock.newId()
                    editEntry = e.id
                }
            },
            onAddWater = viewModel::addWater,
            onAddDrink = { drink, ml, name -> viewModel.addDrink(drink, ml, name) },
            onAddDrinkOnDay = { drink, ml, name, day -> viewModel.addDrink(drink, ml, name, day) },
            onOpenWater = { waterSheet = true },
            onCloseDay = { closeDaySheet = state.day },
            onReopenDay = viewModel::reopenDay,
            morning = MorningActions({ closeDaySheet = it }, viewModel::hideMorning),
            snackbar = snackbar,
            entryActions = remember(viewModel, snapNow) { viewModel.entryActions(snapNow::launch) },
            usual = UsualChipsActions(usualChips, viewModel::logUsualChip) { viewModel.dismissUsualChip(it) },
            selection = selection,
            allSelected = allSelected,
            mealMove = mealMove,
            onMealMove = viewModel::answerMealMove,
            medCard = medCard,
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
        )
    }
    if (calendarSheet) {
        // T416 (L9): the calendar to any past day; a tap shows that day here (SelectedDay).
        app.kalil.ui.diary.HistoryCalendarRoute(
            shown = runCatching { LocalDate.parse(state.day) }.getOrNull(),
            onDismiss = { calendarSheet = false },
        )
    }
    if (snackSheet) {
        SnackSheet(
            remainingKcal = state.energy.remainingKcal,
            snacks = snacks,
            kcal = viewModel.plannedKcal,
            onLog = {
                viewModel.logSnack(it)
                snackSheet = false
            },
            onWater = { viewModel.addWater(WATER_STEP_ML) },
            onLogOther = {
                snackSheet = false
                viewModel.snackClosed()
                onCapture(CaptureMethod.FAVORITE, MealSlot.SNACK) // C-08: all the ways to log, for a snack
            },
            onDismiss = {
                snackSheet = false
                viewModel.snackClosed()
            },
            onAskCoach = {
                snackSheet = false
                viewModel.snackClosed()
                onOpenCoach()
            },
            waitEndsAt = viewModel.cravingEndsAt(),
            onStartWait = viewModel::startCravingWait,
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
    app.kalil.ui.settings.WhatsNewOnUpdate()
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
    onOpenEntry: (EntryUi) -> Unit = {},
    onAddWater: (Int) -> Unit = {},
    /** T414a "+ אחרון": the tile logs his last drink again (drink code, ml, its name). */
    onAddDrink: (String, Int, String) -> Unit = { _, ml, _ -> onAddWater(ml) },
    /** FT3-03: on an earlier day the tile's "+250" / "+ last" log onto that day (drink, ml, name, day). */
    onAddDrinkOnDay: (String, Int, String, String) -> Unit = { drink, ml, name, _ -> onAddDrink(drink, ml, name) },
    onOpenWater: () -> Unit = {},
    /** 008 FR-E04: the footer row „לסגור את היום“ and „+ N תמונות ממתינות“ open the close-day sheet. */
    onCloseDay: () -> Unit = {},
    onReopenDay: () -> Unit = {},
    /** 008 FR-E50: the yesterday card's „להשלים“ (the sheet for that day) and „לא עכשיו“. */
    morning: MorningActions = MorningActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    /** Frozen at resume by [TodayRoute] (US-D3 #3); computed now when absent (previews, tests). */
    layout: app.kalil.core.layout.TodayLayout? = null,
    onOpenProgress: () -> Unit = {},
    /** A just-logged entry: Today scrolls its meal into view (F16 M1; the shared element falls back to a fade). */
    focusEntryId: String? = null,
    onFocused: () -> Unit = {},
    onOpenLifeMode: () -> Unit = {},
    /** ‹ day › (T318): earlier days to fix a forgotten meal; delete by swipe (U-D-06, U-D-07). */
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onAddToDay: (String, MealSlot?) -> Unit = { _, _ -> },
    /** T408 (L9): on an earlier day, Claude / paste / barcode / the add sheet log onto that day. */
    onCaptureOnDay: (CaptureMethod, MealSlot?, String) -> Unit = { _, slot, day -> onAddToDay(day, slot) },
    onDeleteEntry: (String) -> Unit = {},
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
    /** DR-35: the entry just logged, highlighted for [app.kalil.ui.theme.KalilMotion.HIGHLIGHT_MILLIS]. */
    highlightEntryId: String? = null,
    onOpenClaude: () -> Unit = {},
    /** 004 Phase 21: the rows' ⋮ menu, selection mode and move/copy targets. */
    entryActions: TodayEntryActions = TodayEntryActions(),
    /** 006 T506: the usual-now chips under the meal in state NOW (null = none). */
    usual: UsualChipsActions = UsualChipsActions(),
    /** T405: the selected meals (empty = not in selection mode); [allSelected] = it came from "Select all". */
    selection: Set<String> = emptySet(),
    allSelected: Boolean = false,
    /** T418 "להזיז?": his usual time for a meal is far from its window (today only); null = no card. */
    mealMove: app.kalil.core.reminders.MoveSuggestion? = null,
    onMealMove: (Boolean) -> Unit = {},
    /** 009 T568 (P13): the medication card — null while the module is off, so Today is exactly 1.7.0's. */
    medCard: (@Composable () -> Unit)? = null,
) {
    // 003 review H2 / re-audit R-01: on an earlier day nothing may quietly land on today. Food goes to the day on
    // screen (manual entry for that day); water, weight and workouts are "now" things — Today comes back first.
    val past = state.dayOffset > 0
    // CR-07: a day ahead shows its planned meals (open, ⋮, swipe); logging something new happens on today.
    val ahead = state.dayOffset < 0
    val capture: (CaptureMethod, MealSlot?) -> Unit = if (!past) {
        { method, slot ->
            if (ahead) onToday()
            if (method == CaptureMethod.WATER) onOpenWater() else onCapture(method, slot)
        }
    } else {
        { method, slot ->
            if (method == CaptureMethod.WATER) {
                onOpenWater() // FT-01: the drinks sheet, which logs onto the day on screen
            } else if (method in PAST_DAY_ON_DAY) {
                onCaptureOnDay(method, slot, state.day) // T408 (L9): Claude, paste, barcode, recents → that day
            } else if (method in PAST_DAY_FOOD) {
                onAddToDay(state.day, slot) // the meal he tapped stays that meal (re-audit E-06)
            } else {
                onToday()
                onCapture(method, slot)
            }
        }
    }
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
    var fabExpanded by remember { mutableStateOf(false) }
    // T404/T406: the ⋮ Move / Copy picker for these rows.
    var picker by remember { mutableStateOf<MoveCopyRequest?>(null) }
    picker?.takeIf { state.day.isNotEmpty() }?.let { request ->
        val shown = LocalDate.parse(state.day)
        val today = shown.plusDays(state.dayOffset.toLong())
        MoveCopyDialog(
            request,
            days = targetDays(shown, today),
            today = today,
            onPick = { days, slot ->
                picker = null
                entryActions.onMoveCopy(request.ids, request.copy, days, slot)
            },
            onDismiss = { picker = null },
            shown = shown,
        )
    }
    val selecting = selection.isNotEmpty()
    // T405: the contextual bars' heights (px), top to bottom; 0 when not selecting.
    var bars by remember { mutableStateOf(0 to 0) }
    if (!selecting && bars != (0 to 0)) bars = 0 to 0
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var saveMeal by remember { mutableStateOf<String?>(null) }
    // G22: Back leaves selection mode first.
    androidx.activity.compose.BackHandler(enabled = selecting) { entryActions.onClearSelection() }
    if (confirmDeleteAll && selecting) {
        // D4-06: the dialog counts food items, as the snackbar after it does.
        val items = state.meals.flatMap { it.entries }.filter { it.id in selection }.sumOf { it.itemCount }
        DeleteAllDialog(items.coerceAtLeast(selection.size), onDelete = {
            confirmDeleteAll = false
            entryActions.onDeleteSelected()
        }, onKeep = { confirmDeleteAll = false })
    }
    saveMeal?.let { name ->
        SaveMealDialog(name, onSave = {
            saveMeal = null
            entryActions.onSaveSelected(it)
        }, onDismiss = { saveMeal = null })
    }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val plan =
        // FALLBACK_MINUTE: only before the first freeze (empty state) and in previews/tests — deterministic.
        layout ?: todayLayoutOf(state, movement, FALLBACK_MINUTE, fontScale)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            val reducedMotion = app.kalil.ui.theme.rememberReduceMotion()
            LaunchedEffect(focusEntryId, state.meals) {
                val meal = state.meals.indexOfFirst { m -> m.entries.any { it.id == focusEntryId } }
                if (focusEntryId != null && meal >= 0) {
                    val index = itemsBeforeMeals(state, plan, remindersBlocked, restoreHeld, medCard != null) + meal
                    if (reducedMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index)
                    onFocused()
                }
            }
            // T405: while selecting, the list sits between the contextual bars — no row hides behind them.
            val density = androidx.compose.ui.platform.LocalDensity.current
            LazyColumn(
                modifier = Modifier.padding(
                    top = with(density) { bars.first.toDp() },
                    bottom = with(density) { bars.second.toDp() },
                ),
                state = listState,
                // Bottom padding = FAB (64) + its margin (16) + 16 dp: the last text never sits under it (US-D3 #5).
                contentPadding = PaddingValues(bottom = 112.dp),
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
                if (state.backupBroken) {
                    item {
                        BackupBanner(onFix = { onOpenSection(app.kalil.ui.navigation.SettingsSection.BACKUP) })
                    }
                }
                // NEW-01 (T449, B20): an unfinished restore never applies by itself over newer data; he chooses.
                if (restoreHeld) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.restore_held_banner),
                            stringResource(R.string.restore_held_action),
                            onAction = { onOpenSection(app.kalil.ui.navigation.SettingsSection.BACKUP) },
                        )
                    }
                }
                // Re-audit A-04: reminders that can't arrive are said out loud, with the fix.
                if (remindersBlocked) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(
                                if (remindersLimited) {
                                    R.string.reminders_limited_banner
                                } else {
                                    R.string.reminders_blocked_banner
                                },
                            ),
                            stringResource(R.string.action_fix),
                            onAction = { onOpenSection(app.kalil.ui.navigation.SettingsSection.REMINDERS) },
                        )
                    }
                }
                if (state.syncTokenRejected) {
                    item {
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.sync_token_banner),
                            stringResource(R.string.action_fix),
                            onAction = { onOpenSection(app.kalil.ui.navigation.SettingsSection.CLAUDE) },
                        )
                    }
                }
                if (state.keysPrompt && state.claudeRepoRestored) { // D-52: only the GitHub key is left
                    item {
                        // Re-audit R-05: a restored Claude connection needs its GitHub key again — say so.
                        app.kalil.ui.components.NoticeBanner(
                            stringResource(R.string.keys_prompt_both),
                            stringResource(R.string.keys_prompt_action),
                        ) {
                            onKeysPrompt()
                            onOpenSection(app.kalil.ui.navigation.SettingsSection.CLAUDE)
                        }
                    }
                }
                // A8: three tips on the first Today, each next to what it explains.
                if (state.coachMark == 0 || state.coachMark == 2) {
                    item { CoachMark(state.coachMark, onCoachNext, onCoachSkip) }
                }
                item(key = "hero") {
                    Column {
                        HeroSlot(
                            plan.hero,
                            state,
                            onOpenProgress,
                            FastActions(onStartFast, onEndFast, onEditFastStart, onEditFastEnd, fastEditRefused),
                            onPending = onCloseDay.takeIf { state.dayOffset >= 0 },
                        )
                        // 009 FR-RX21: under the ring, outside its click (each chip is its own TalkBack stop).
                        LocalMedHero.current?.let { h ->
                            h.gap?.let { ProteinGapChips(it, h.onChip, Modifier.padding(horizontal = 16.dp)) }
                        }
                    }
                }
                if (state.coachMark == 1) item { CoachMark(1, onCoachNext, onCoachSkip) }
                if (state.dayOffset > 0) {
                    item(key = "past") {
                        NextActionCard(
                            text = stringResource(R.string.past_day_text),
                            actionLabel = stringResource(R.string.past_day_add),
                            onAction = { onAddToDay(state.day, null) },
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
                            NextActions(onOpenLifeMode, addWater, onOpenClaude, state.day, morning),
                            state.lapse,
                        )
                    }
                }
                if (medCard != null && state.dayOffset == 0) item(key = "med") { medCard() }
                item(key = "anchors") {
                    Anchors(
                        plan.columns,
                        state,
                        movement,
                        addDrink,
                        if (ahead) ({ capture(CaptureMethod.WATER, null) }) else onOpenWater,
                        capture,
                        onMicroDone,
                        { onOpenSection(app.kalil.ui.navigation.SettingsSection.STEPS) },
                        onOpenProgress,
                    )
                }
                plan.spotlight?.let { spot ->
                    item(key = "spotlight") {
                        Spotlight(spot, movement, capture, onMicroDone, state.claudeNote, onOpenClaude)
                    }
                }
                if (showGestureHint(state)) {
                    item(key = "gesture-hint") { GestureHint(state.gestureHint ?: 0, entryActions.onHintSeen) }
                }
                val rows = MealRows(
                    onOpenEntry,
                    onDeleteEntry,
                    { picker = it },
                    entryActions,
                    selection,
                    sameAsToday = state.dayOffset < 0,
                )
                items(state.meals, key = {
                    it.slot.name
                }) { section ->
                    val craving = section.slot == MealSlot.SNACK && state.cravingChip && state.dayOffset == 0
                    // 006 T506 (A-11, R36): the rule is applied as Today draws (the list is from the last resume).
                    val chips = usual.ui?.takeIf {
                        it.slot == section.slot &&
                            app.kalil.core.today.TodayRules.usualChips(
                                section.slot,
                                section.state,
                                state.dayOffset,
                                state.cravingChip,
                                state.fasting,
                                rows.selecting,
                                state.lifeMode,
                            )
                    }?.chips.orEmpty()
                    Meal(
                        section,
                        capture,
                        rows,
                        onCraving.takeIf { craving },
                        usual = usual.copy(ui = usual.ui?.copy(chips = chips)),
                        pastDay = past,
                        highlightEntryId = highlightEntryId,
                        aheadDay = ahead,
                    )
                }
                // T418: like the story, under the meals — appearing never moves the anchors.
                mealMove?.takeIf { state.dayOffset == 0 }?.let { move ->
                    item(key = "meal-move") { MealMoveCard(move, onMealMove) }
                }
                // Monday's story sits under the meals: appearing while Today is open never moves the anchors.
                newStory?.let { id ->
                    item(key = "story") {
                        NextActionCard(
                            text = stringResource(R.string.story_new),
                            actionLabel = stringResource(R.string.story_open),
                            onAction = { onOpenStory(id) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                // FT2-09: a day ahead can't be marked complete (it hasn't happened).
                if (ahead) {
                    item { Spacer(Modifier.padding(bottom = 96.dp)) } // room above the FAB, as the footer leaves
                } else {
                    item { DayFooter(state, onCloseDay, onReopenDay) }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp)) { data ->
                // 007 A-16: the quick-calories snackbar has two actions; every other one is the usual one-action bar.
                if (data.visuals is QuickSnackVisuals) {
                    QuickSnackbar(
                        data,
                    )
                } else {
                    androidx.compose.material3.Snackbar(data)
                }
            }
            if (selecting) {
                SelectionTopBar(
                    selection.size,
                    onClose = entryActions.onClearSelection,
                    onSelectAll = entryActions.onSelectAll,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .onSizeChanged { bars = it.height to bars.second },
                )
                val slots = state.meals.filter { m -> m.entries.any { it.id in selection } }.map { it.slot }.toSet()
                SelectionBottomBar(
                    onMove = { picker = MoveCopyRequest(selection.toList(), copy = false, slots) },
                    onCopy = { picker = MoveCopyRequest(selection.toList(), copy = true, slots) },
                    onDelete = {
                        if (allSelected &&
                            selection.size > 1
                        ) {
                            confirmDeleteAll = true
                        } else {
                            entryActions.onDeleteSelected()
                        }
                    },
                    onSaveMeal = {
                        saveMeal = state.meals.flatMap { it.entries }.filter { it.id in selection }
                            .joinToString(" + ") { it.name }.take(SAVED_NAME_CHARS)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .onSizeChanged { bars = bars.first to it.height },
                )
            } else if (!ahead) {
                // FT3-05: no FAB on a day ahead — its card's "Back to today" is the way to add (it never hides it).
                // 007 FR-M17 (A-22): „הדבק“'s highlight is recomputed each time the sheet opens (window focused).
                val pasteHint = app.kalil.ui.components.LocalPasteHint.current
                val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
                LaunchedEffect(fabExpanded, focused) { if (fabExpanded && focused) pasteHint.refresh() }
                app.kalil.ui.components.KalilFabMenu(
                    expanded = fabExpanded,
                    onExpandedChange = { fabExpanded = it },
                    onPrimary = { capture(CaptureMethod.CLAUDE, null) }, // long-press: straight to Claude (D-52)
                    items = captureActions(capture, pasteHint.highlighted),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                        .kalilShared(app.kalil.ui.navigation.SharedKeys.CAPTURE), // FAB → Review container transform
                )
            }
        }
    }
}

@Composable
private fun captureActions(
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
    var legend by remember { mutableStateOf(false) }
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
            val greeting = state.greeting?.let { stringResource(greetingRes(it)) }
            if (greeting != null) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall)
            }
            // A FlowRow: at 200 % text the streak chip moves under the date instead of squeezing its number.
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
            if (state.lifeMode != app.kalil.core.layout.LifeMode.NORMAL) {
                // A neutral chip (never a data colour) that says which mode is on; tap to change.
                val name = stringResource(app.kalil.ui.lifemode.modeName(state.lifeMode))
                val cd = stringResource(R.string.life_mode_chip_cd, name)
                androidx.compose.material3.AssistChip(
                    onClick = onOpenLifeMode,
                    label = { Text(name) },
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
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
        else -> {
            val (text, slot) = when (action) {
                NextAction.SnapFirstMeal -> stringResource(R.string.next_snap_first) to null
                is NextAction.SnapMeal ->
                    stringResource(R.string.next_snap_meal, stringResource(slotName(action.slot))) to action.slot
                is NextAction.LogMissed ->
                    stringResource(R.string.next_log_missed, stringResource(slotName(action.slot))) to action.slot
                // The card is an anchor (US-D3 #2): with nothing to do it stays, calmly.
                else -> stringResource(R.string.next_none) to null
            }
            NextActionCard(text, snap, { onCapture(CaptureMethod.CLAUDE, slot) }, m)
        }
    }
}

/** How many LazyColumn items precede the meals — mirrors the `item {}` calls in [TodayScreen] exactly. */
private fun itemsBeforeMeals(
    state: TodayUiState,
    plan: app.kalil.core.layout.TodayLayout,
    remindersBlocked: Boolean = false,
    restoreHeld: Boolean = false,
    medCard: Boolean = false,
): Int = listOf(
    true, // header
    state.backupBroken,
    restoreHeld,
    remindersBlocked,
    state.syncTokenRejected,
    state.keysPrompt && state.claudeRepoRestored, // re-audit A-10: every banner above the meals counts
    state.coachMark == 0 || state.coachMark == 2,
    true, // hero
    state.coachMark == 1,
    true, // next action
    medCard && state.dayOffset == 0, // 009 T568
    true, // anchors
    plan.spotlight != null,
    showGestureHint(state),
).count { it }

/** FR-L11: the gesture hint shows once the first-Today tips are done and there is a row to try it on. */
private fun showGestureHint(state: TodayUiState): Boolean =
    state.gestureHint != null && state.coachMark == null && state.meals.any { it.entries.isNotEmpty() }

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
) {
    // One hero height for every variant: the anchors below never move between states (US-D3 #2, F15 G2).
    Box(Modifier.fillMaxWidth().heightIn(min = HERO_MIN_HEIGHT), contentAlignment = Alignment.Center) {
        HeroContent(hero, state, onOpenProgress, fast, onPending)
    }
}

@Composable
private fun HeroContent(
    hero: app.kalil.core.layout.Hero,
    state: TodayUiState,
    onOpenProgress: () -> Unit,
    fast: FastActions,
    onPending: (() -> Unit)?,
) {
    // Hidden delight #1 (002 T237): long-press the ring → a mini timeline of the day (TalkBack: long-press action).
    var timeline by remember { mutableStateOf(false) }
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
        )
    }
}

/** Fixed anchors (US-D3 #2): water at the start, weight + steps stacked at the end; then workouts/micro. */
@Composable
private fun Anchors(
    columns: Int,
    state: TodayUiState,
    movement: app.kalil.ui.movement.MovementUi,
    onAddDrink: (String, Int, String) -> Unit,
    onOpenWater: () -> Unit,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onMicroDone: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProgress: () -> Unit,
) {
    val ml = stringResource(R.string.unit_ml)
    val haptics = app.kalil.ui.haptics.rememberKalilHaptics()
    val sum = movement.summary
    // DR-30: tile numbers roll on the value spring (instant with reduce motion).
    val waterMl = animatedCount(state.waterMl, "water")
    val steps = animatedCount(sum?.steps ?: 0, "steps")
    val micro = animatedCount(sum?.microDone ?: 0, "micro")
    // T461 (DR-31): a tile's body opens its "today + 7 days" sheet; the sheet's action keeps the 1.4.0 tap.
    var sheet by rememberSaveable { mutableStateOf<TileSheet?>(null) }
    // Steps turned off / the quick-exercise target set to 0 while its sheet is open → that sheet goes away.
    val shown = sheet?.takeIf {
        (it != TileSheet.STEPS || movement.stepsOn) && (it != TileSheet.MICRO || movement.microTarget > 0)
    }
    if (shown != null) {
        TileDetailSheet(
            shown,
            state,
            movement,
            TileSheetActions(
                onOpenProgress = onOpenProgress,
                onLogWeight = { onCapture(CaptureMethod.WEIGHT, null) },
                onLogWorkout = { onCapture(CaptureMethod.WORKOUT, null) },
                onMicroDone = onMicroDone,
            ),
            onDismiss = { sheet = null },
        )
    }
    val weekLabel = stringResource(R.string.tile_open_week)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(BENTO_GAP)) {
        app.kalil.ui.components.BentoGrid(
            columns,
            start = { m ->
                // T414a "+ אחרון" (P10: one tap): his last drink again; none yet → his first cup.
                val last = state.lastDrink ?: app.kalil.core.food.DrinkCups.last(emptyList(), state.cups)!!
                val lastName = drinkName(last.drink)
                val plus = ltr("+${formatNumber(last.ml)}")
                val again = stringResource(
                    R.string.drinks_add_again_cd,
                    stringResource(R.string.drinks_amount, lastName, mlText(last.ml)),
                )
                app.kalil.ui.components.WaterAnchorTile(
                    icon = Icons.Rounded.WaterDrop,
                    label = stringResource(R.string.drinks_title),
                    value = "${formatNumber(waterMl)} $ml",
                    goal = "${formatNumber(state.waterGoalMl)} $ml",
                    progress = if (state.waterGoalMl > 0) state.waterMl.toFloat() / state.waterGoalMl else 0f,
                    color = KalilTheme.data.water,
                    actionLabel = if (last.drink == app.kalil.core.food.DrinkCatalog.WATER) plus else "$lastName $plus",
                    actionDescription = again,
                    onAction = {
                        haptics.perform(app.kalil.ui.haptics.KalilHaptic.SEGMENT_TICK) // every tap counts and ticks
                        onAddDrink(last.drink, last.ml, lastName)
                    },
                    onClick = onOpenWater,
                    modifier = m,
                    moreLabel = stringResource(R.string.drinks_more),
                )
            },
            end = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(BENTO_GAP)) {
                    MetricTile(
                        Icons.Rounded.MonitorWeight,
                        stringResource(R.string.capture_weight),
                        state.weightKg?.let { "${formatKg(it)} ${stringResource(R.string.unit_kg)}" } ?: "—",
                        KalilTheme.data.weightTrend,
                        // Tap → its 7-day sheet, whose action opens the weight chart (shared element from this tile,
                        // US-D5 #1, T461); "Log" adds today's weight.
                        modifier = Modifier.fillMaxWidth().kalilShared(app.kalil.ui.navigation.SharedKeys.WEIGHT),
                        actionLabel = stringResource(R.string.tile_log),
                        onAction = { onCapture(CaptureMethod.WEIGHT, null) },
                        onClick = { sheet = TileSheet.WEIGHT },
                        onClickLabel = weekLabel,
                    )
                    MetricTile(
                        Icons.AutoMirrored.Rounded.DirectionsRun,
                        stringResource(R.string.tile_steps),
                        sum?.steps?.takeIf { movement.stepsOn }?.let { formatNumber(steps) } ?: "—",
                        KalilTheme.data.movement,
                        modifier = Modifier.fillMaxWidth(),
                        // §G compact goal ("10k" / "10 אלף"); the count itself stays exact.
                        goal = if (movement.stepsOn) formatCompact(movement.stepGoal) else null,
                        actionLabel = if (movement.stepsOn) null else stringResource(R.string.tile_steps_enable),
                        onAction = if (movement.stepsOn) null else onOpenSettings,
                        onClick = if (movement.stepsOn) ({ sheet = TileSheet.STEPS }) else null, // steps off: no sheet
                        onClickLabel = weekLabel,
                    )
                }
            },
        )
        // FR-055: planned-workout adherence this week + micro-workouts today.
        app.kalil.ui.components.BentoGrid(
            columns,
            start = { m ->
                MetricTile(
                    Icons.Rounded.FitnessCenter,
                    stringResource(R.string.tile_workouts),
                    sum?.let { formatNumber(it.week.done) } ?: "—",
                    KalilTheme.data.movement,
                    modifier = m,
                    goal = sum?.let { formatNumber(it.week.planned) },
                    actionLabel = stringResource(R.string.tile_log),
                    onAction = { onCapture(CaptureMethod.WORKOUT, null) },
                    onClick = { sheet = TileSheet.WORKOUTS },
                    onClickLabel = weekLabel,
                )
            },
            end = { m ->
                if (movement.microTarget > 0) {
                    MetricTile(
                        Icons.Rounded.SelfImprovement,
                        stringResource(R.string.tile_micro),
                        formatNumber(micro),
                        KalilTheme.data.movement,
                        modifier = m,
                        goal = formatNumber(movement.microTarget),
                        actionLabel = ltr("+1"),
                        onAction = onMicroDone,
                        onClick = { sheet = TileSheet.MICRO },
                        onClickLabel = weekLabel,
                    )
                } else { // target 0: no tile, no sheet
                    Spacer(m)
                }
            },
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

@Composable
private fun Meal(
    section: MealSectionUi,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    rows: MealRows,
    onCraving: (() -> Unit)? = null,
    pastDay: Boolean = false,
    highlightEntryId: String? = null,
    /** FT2-02: a day ahead — no per-meal "+" (anything added from there goes to today, the card says so). */
    aheadDay: Boolean = false,
    usual: UsualChipsActions = UsualChipsActions(),
) {
    val context = LocalContext.current
    val range = if (section.startMin != null &&
        section.endMin != null
    ) {
        "${hhmm(section.startMin)}–${hhmm(section.endMin)}"
    } else {
        ""
    }
    MealSlotSection(
        title = stringResource(slotName(section.slot)),
        timeRange = range,
        kcal = section.kcal,
        state = when (section.state) {
            SlotState.LOGGED -> MealSlotState.LOGGED
            SlotState.MISSED -> MealSlotState.MISSED
            // An open window without food offers "snap" right away, like a missed one.
            SlotState.NOW -> MealSlotState.MISSED
            SlotState.UPCOMING -> MealSlotState.UPCOMING
        },
        // An earlier day's "Add" stays manual entry for that day (re-audit E-10); today it is Claude.
        onSnap = { onCapture(if (pastDay) CaptureMethod.MANUAL else CaptureMethod.CLAUDE, section.slot) },
        // Re-audit E-10: on an earlier day the button adds a meal to that day — it says so.
        snapLabel = if (pastDay) stringResource(R.string.past_day_add_short) else null,
        footer = mealFooter(
            section,
            rows,
            mealChips(
                section,
                onCraving,
                rows,
                usual.ui?.chips.orEmpty(),
                usual,
                snap = rows.actions.onSnapNow.takeIf {
                    !pastDay && !aheadDay && (section.state == SlotState.NOW || section.state == SlotState.MISSED)
                },
            ),
        ),
        // T406: "+" adds to this meal (the add sheet with the meal chosen) — ≤ 2 taps with the row's "+" (P10).
        headerEnd = if (rows.selecting || aheadDay) {
            null
        } else {
            {
                val cd = stringResource(R.string.add_to_meal_cd, stringResource(slotName(section.slot)))
                IconButton(onClick = { onCapture(CaptureMethod.FAVORITE, section.slot) }) {
                    Icon(Icons.Rounded.Add, contentDescription = cd)
                }
            }
        },
        headerStart = if (rows.selecting && section.entries.isNotEmpty()) {
            {
                val name = stringResource(slotName(section.slot))
                val cd = stringResource(R.string.select_meal_cd, name)
                androidx.compose.material3.TriStateCheckbox(
                    state = rows.mealState(section),
                    onClick = { rows.actions.onToggleMeal(section.slot) },
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        } else {
            null
        },
    ) {
        section.entries.forEach { e ->
            EntryRow(
                // 008 FR-E24: a photo without details reads „תמונה · 13:10“.
                name = e.name.ifBlank {
                    if (e.badge == app.kalil.ui.components.EntryBadge.PENDING) {
                        stringResource(R.string.pending_photo_name, e.time)
                    } else {
                        e.name
                    }
                },
                kcal = e.kcal,
                proteinG = e.proteinG,
                carbsG = e.carbsG,
                fatG = e.fatG,
                photo = e.photoPath?.let { rememberAsyncImagePainter(File(context.filesDir, it)) },
                badge = e.badge,
                onClick = { rows.click(e) },
                onDelete = { rows.onDelete(e.id) }, // swipe, ⋮ or TalkBack action; Undo in the snackbar (T404)
                menu = rows.menuFor(e, section.slot),
                onLongClick = { rows.actions.onSelect(e.id) }, // T405: long-press = selection mode only (G22)
                selected = rows.selected(e),
                amount = if (e.qty != null) itemAmountText(e.qty, e.unit, e.grams) else null,
                // Meal row → entry detail (shared element; reviews use the capture transform).
                modifier = if (e.needsReview) {
                    Modifier
                } else {
                    Modifier.kalilShared(
                        app.kalil.ui.navigation.SharedKeys.entry(e.id),
                    )
                }.highlighted(e.id == highlightEntryId),
            )
        }
    }
}

/** 008 FR-E08: a skipped meal's quiet line above its chips. */
private fun mealFooter(
    section: MealSectionUi,
    rows: MealRows,
    chips: (@Composable () -> Unit)?,
): (@Composable () -> Unit)? = if (section.skipped && !rows.selecting) {
    {
        SkippedLine(section.slot, rows.actions.onUnskip)
        chips?.invoke()
    }
} else {
    chips
}

/** The chips under a meal: "כמו אתמול" (T406, while yesterday's meal isn't copied yet) and "Craving something?". */
private fun mealChips(
    section: MealSectionUi,
    onCraving: (() -> Unit)?,
    rows: MealRows,
    usualChips: List<UsualChip> = emptyList(),
    usual: UsualChipsActions = UsualChipsActions(),
    /** 008 FR-E20: the leading „צלם לאחר כך“ chip (today's NOW/MISSED meal); null = none. */
    snap: ((MealSlot) -> Unit)? = null,
): (@Composable () -> Unit)? {
    val again = section.yesterdayIds.isNotEmpty() && !rows.selecting
    val snapNow = snap.takeIf { !rows.selecting }
    val extra = onCraving != null || usualChips.isNotEmpty()
    if (!again && !extra && snapNow == null) return null
    return {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            snapNow?.let { SnapLaterChip(section.slot, it) }
            if (again) {
                val repeatCd = stringResource(R.string.repeat_add_cd)
                androidx.compose.material3.AssistChip(
                    onClick = { rows.actions.onSameAsYesterday(section.slot) },
                    label = {
                        val chip = if (rows.sameAsToday) R.string.same_as_today else R.string.same_as_yesterday
                        Text(stringResource(chip))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Replay, null) },
                    // 007 FR-M28: TalkBack says what it does — „רשום כמו אתמול“
                    modifier = Modifier.heightIn(min = 48.dp).let { m ->
                        if (rows.sameAsToday) m else m.semantics { contentDescription = repeatCd }
                    },
                )
            }
            // 006 T506 (FR-B13): after "כמו אתמול", up to 3 usual foods — a tap logs the usual amount (Undo).
            usualChips.forEach { chip -> UsualFoodChip(chip, usual) }
            onCraving?.let { open ->
                androidx.compose.material3.AssistChip(
                    onClick = open,
                    label = { Text(stringResource(R.string.craving_chip)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

private fun dayChangedText(res: android.content.res.Resources, e: UndoEvent.DayChanged): String {
    val meals = e.slots.joinToString(", ") { res.getString(slotName(it)) }
    return when (e.change) {
        app.kalil.food.DayChange.CLOSED -> res.getString(R.string.snack_day_closed)
        app.kalil.food.DayChange.PARTIAL -> res.getString(R.string.snack_day_partial)
        app.kalil.food.DayChange.FASTED -> res.getString(R.string.snack_day_fasted)
        app.kalil.food.DayChange.REOPENED -> res.getString(R.string.snack_day_reopened)
        app.kalil.food.DayChange.SKIPPED -> res.getString(R.string.snack_close_skipped, meals)
        app.kalil.food.DayChange.UNSKIPPED -> res.getString(R.string.snack_close_unskipped, meals)
    }
}

/** 008 FR-E08: a meal he said he didn't eat — a quiet „לא אכלת · בטל“ (the skip goes, with Undo). */
@Composable
private fun SkippedLine(slot: MealSlot, onUnskip: (MealSlot) -> Unit) {
    val cd = stringResource(R.string.close_day_unskip_cd, stringResource(slotName(slot)))
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.close_day_skipped_line),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.TextButton(
            onClick = { onUnskip(slot) },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
        ) { Text(stringResource(R.string.action_undo)) }
    }
}

/**
 * 008 FR-E20, A-8: „צלם לאחר כך“ — a photo now, details later. Its own icon (AddAPhoto), never the camera of
 * „צלם ב-Claude“; TalkBack says what happens: „צלם את ארוחת צהריים עכשיו, פרטים אחר כך“.
 */
@Composable
private fun SnapLaterChip(slot: MealSlot, onSnap: (MealSlot) -> Unit) {
    val cd = stringResource(R.string.snap_later_cd, stringResource(slotName(slot)))
    androidx.compose.material3.AssistChip(
        onClick = { onSnap(slot) },
        label = { Text(stringResource(R.string.snap_later)) },
        leadingIcon = { Icon(Icons.Rounded.AddAPhoto, null) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = cd },
    )
}

/** 006 T506: what Today shows and does with the usual-now chips. */
data class UsualChipsActions(
    val ui: UsualChipsUi? = null,
    val onLog: (UsualChip) -> Unit = {},
    val onDismiss: (UsualChip) -> Unit = {},
)

/**
 * "+ תפוח · 76" — a tap logs it; „אל תציע“ (A-10) by long-press, the TalkBack action, or the labelled ⋮ beside it
 * (T511: a 48 dp button of its own, never a small clickable inside the chip).
 */
@Composable
private fun UsualFoodChip(chip: UsualChip, usual: UsualChipsActions) {
    val kcal = "${app.kalil.ui.components.formatNumber(chip.kcal)} ${stringResource(R.string.unit_kcal)}"
    val spoken = stringResource(R.string.usual_chip_cd, chip.name, app.kalil.ui.components.formatNumber(chip.kcal))
    val dontSuggest = stringResource(R.string.add_food_dont_suggest)
    var menu by remember { mutableStateOf(false) }
    val shape = androidx.compose.material3.AssistChipDefaults.shape
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            // An assist chip's look (32 dp, outlined) with a long-press: AssistChip has no onLongClick.
            Surface(
                shape = shape,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.minimumInteractiveComponentSize()
                    .clip(shape)
                    .combinedClickable(
                        onLongClickLabel = dontSuggest,
                        onLongClick = { menu = true },
                        onClick = { usual.onLog(chip) },
                    )
                    .semantics {
                        contentDescription = spoken
                        customActions = listOf(
                            androidx.compose.ui.semantics.CustomAccessibilityAction(dontSuggest) {
                                usual.onDismiss(chip)
                                true
                            },
                        )
                    },
            ) {
                Row(
                    Modifier.heightIn(min = 32.dp).padding(start = 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${chip.name} · $kcal", style = MaterialTheme.typography.labelLarge, maxLines = 2)
                }
            }
            androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(dontSuggest) },
                    onClick = {
                        menu = false
                        usual.onDismiss(chip)
                    },
                )
            }
        }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, stringResource(R.string.pick_menu_cd, chip.name))
        }
    }
}

/**
 * T404/T405: what a meal row does — open (edit sheet), delete, the ⋮ Move/Copy picker and Duplicate; in selection mode
 * a tap toggles it instead, and the meal header gets a checkbox.
 */
private class MealRows(
    val onOpen: (EntryUi) -> Unit,
    val onDelete: (String) -> Unit,
    val onPick: (MoveCopyRequest) -> Unit,
    val actions: TodayEntryActions,
    val selection: Set<String>,
    /** FT3-02: on a day ahead the chip copies today's meal ("Same as today"). */
    val sameAsToday: Boolean = false,
) {
    val selecting: Boolean get() = selection.isNotEmpty()

    fun click(e: EntryUi) = if (selecting) actions.onToggle(e.id) else onOpen(e)

    fun selected(e: EntryUi): Boolean? = if (selecting) e.id in selection else null

    /** The meal header's checkbox state: all, some or none of its rows selected. */
    fun mealState(section: MealSectionUi): androidx.compose.ui.state.ToggleableState {
        val n = section.entries.count { it.id in selection }
        return when (n) {
            0 -> androidx.compose.ui.state.ToggleableState.Off
            section.entries.size -> androidx.compose.ui.state.ToggleableState.On
            else -> androidx.compose.ui.state.ToggleableState.Indeterminate
        }
    }

    /** A meal still waiting for review only opens, deletes or is selected (it isn't counted, so it isn't copied). */
    fun menuFor(e: EntryUi, slot: MealSlot): EntryRowMenu = if (e.needsReview) {
        EntryRowMenu(onSelect = { actions.onSelect(e.id) })
    } else {
        EntryRowMenu(
            onMove = { onPick(MoveCopyRequest(listOf(e.id), copy = false, setOf(slot))) },
            onCopy = { onPick(MoveCopyRequest(listOf(e.id), copy = true, setOf(slot))) },
            onDuplicate = { actions.onDuplicate(e.id) },
            onSelect = { actions.onSelect(e.id) },
        )
    }
}

fun slotName(slot: MealSlot) = when (slot) {
    MealSlot.BREAKFAST -> R.string.slot_breakfast
    MealSlot.LUNCH -> R.string.slot_lunch
    MealSlot.DINNER -> R.string.slot_dinner
    MealSlot.SNACK -> R.string.slot_snack
    MealSlot.OTHER -> R.string.slot_other
}

/** DR-35: a soft tint behind the entry just logged; it fades in and out (a plain fade with reduce motion). */
@Composable
private fun Modifier.highlighted(on: Boolean): Modifier {
    val reduced = app.kalil.ui.theme.rememberReduceMotion()
    val color by androidx.compose.animation.animateColorAsState(
        if (on) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent,
        app.kalil.ui.theme.KalilMotion.fade(reduced),
        label = "highlight",
    )
    return background(color, app.kalil.ui.theme.KalilShapeScale.medium)
}

private fun greetingRes(part: app.kalil.core.today.DayPart) = when (part) {
    app.kalil.core.today.DayPart.MORNING -> R.string.greeting_morning
    app.kalil.core.today.DayPart.AFTERNOON -> R.string.greeting_afternoon
    app.kalil.core.today.DayPart.EVENING -> R.string.greeting_evening
    app.kalil.core.today.DayPart.NIGHT -> R.string.greeting_night
}

private fun hhmm(min: Int) = "%02d:%02d".format(min / MINUTES_PER_HOUR, min % MINUTES_PER_HOUR)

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

/**
 * FT-21 / FT2-15: a moved meal's day, short and in his language ("Nov 8" / "8 בנוב׳") — never an ambiguous "8.11"
 * (the snackbar names the meal and, for another day, its date).
 */
internal fun movedDay(day: String, locale: java.util.Locale): String = runCatching {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMM")
    LocalDate.parse(day).format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale))
}.getOrDefault(day)

/** ux-flows §1.7: "mark day complete" — tells the weekly target update this day is fully logged (T074). */
@Composable
private fun DayFooter(state: TodayUiState, onCloseDay: () -> Unit, onReopen: () -> Unit) {
    // 008 FR-E04, FR-E09: the switch became a door — open → „לסגור את היום“ (the sheet); closed → its state + reopen.
    androidx.compose.foundation.layout.Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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

private const val WATER_STEP_ML = 250

/** FT2-04: from this font scale the meal-move answers stack. */
private const val LARGE_FONT = 1.5f

/** T405: the suggested name for "Save as meal" (the items' names joined) is cut here; he can edit it. */
private const val SAVED_NAME_CHARS = 60
private val BENTO_GAP = 12.dp
private const val PERCENT = 100
private val PAST_DAY_FOOD = setOf(
    CaptureMethod.CLAUDE,
    CaptureMethod.PASTE,
    CaptureMethod.FAVORITE,
    CaptureMethod.BARCODE,
    CaptureMethod.MANUAL,
    CaptureMethod.SNACK,
)

/** T408 (L9): on an earlier day these ways log straight onto that day (the others open manual entry for it). */
private val PAST_DAY_ON_DAY = setOf(
    CaptureMethod.CLAUDE,
    CaptureMethod.PASTE,
    CaptureMethod.FAVORITE,
    CaptureMethod.BARCODE,
)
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
        else -> R.string.coach_capture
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
