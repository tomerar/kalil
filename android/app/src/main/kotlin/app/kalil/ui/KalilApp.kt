package app.kalil.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.kalil.core.model.MealSlot
import app.kalil.core.onboarding.OnboardingPath
import app.kalil.core.onboarding.OnboardingProgress
import app.kalil.core.onboarding.OnboardingStep
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.BarcodeRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.add.ManualEntryRoute
import app.kalil.ui.add.ReviewProposalRoute
import app.kalil.ui.claude.ClaudeFeedRoute
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.AreaNavScope
import app.kalil.ui.navigation.BarcodeDest
import app.kalil.ui.navigation.ClaudeMealDest
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.ManualEntryDest
import app.kalil.ui.navigation.MyFoodEditDest
import app.kalil.ui.navigation.MyFoodsDest
import app.kalil.ui.navigation.OnboardingDayRoute
import app.kalil.ui.navigation.OnboardingFolderRoute
import app.kalil.ui.navigation.OnboardingRemindersRoute
import app.kalil.ui.navigation.OnboardingRestoreRoute
import app.kalil.ui.navigation.OnboardingSetupRoute
import app.kalil.ui.navigation.ProgressRoute
import app.kalil.ui.navigation.ProvideNavScope
import app.kalil.ui.navigation.ReviewDest
import app.kalil.ui.navigation.SettingsRoute
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.onboarding.BackupFolderRoute
import app.kalil.ui.onboarding.RemindersStepRoute
import app.kalil.ui.onboarding.RestoreRoute
import app.kalil.ui.onboarding.SetupRoute
import app.kalil.ui.onboarding.route
import app.kalil.ui.progress.ProgressRoute
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.today.TodayRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun KalilApp(
    startInOnboarding: Boolean = false,
    navController: NavHostController = rememberNavController(),
    /** Incremented when a Claude notification was tapped → show the feed. */
    openFeedRequest: Int = 0,
    /** E-07: a weekly notification was tapped → Progress. */
    openProgressRequest: Int = 0,
    /** 016 FR-MA03: a module notification was tapped (counter, target) → Today › More › the area. */
    openMedRequest: Pair<Int, app.kalil.ui.navigation.MedTarget> = 0 to app.kalil.ui.navigation.MedTarget.AREA,
    /** "📷 Snap" from a meal reminder (counter) → the Claude app, where food is recognised (D-52). */
    snapRequest: Pair<Int, MealSlot?> = 0 to null,
    /** 008 FR-E20: the launcher shortcut „צלם ארוחה“ (counter) → Today, the camera, the meal by the clock. */
    snapNowRequest: Int = 0,
    /** 008 FR-E04: the evening check (counter, logical day) → Today with the close-day sheet. */
    closeDayRequest: Pair<Int, String?> = 0 to null,
    /** Share → Kalil with a Claude answer (counter; the text waits in ClaudeMealInbox) → "Meal from Claude". */
    claudeMealRequest: Int = 0,
    weightRequest: Int = 0,
    /** A notification asked for a Settings section (counter, section). */
    settingsRequest: Pair<Int, app.kalil.ui.navigation.SettingsSection?> = 0 to null,
    /** SM-F-01: the saved onboarding step to resume at (with [startInOnboarding]); null = Welcome. */
    onboardingResume: OnboardingProgress? = null,
) {
    // Re-audit A-01: "in onboarding" is where he is now, not how this activity started — after the last step,
    // notification taps (camera, fix-it, weight) must work without restarting the app.
    val entryNow by navController.currentBackStackEntryAsState()
    val inOnboarding = entryNow?.destination?.let { d -> ONBOARDING_ROUTES.any { d.hasRoute(it) } } ?: startInOnboarding
    androidx.compose.runtime.LaunchedEffect(settingsRequest.first, inOnboarding) {
        if (settingsRequest.first > 0 && !inOnboarding) {
            navController.navigate(SettingsRoute(settingsRequest.second?.name)) { launchSingleTop = true }
        }
    }
    androidx.compose.runtime.LaunchedEffect(openProgressRequest, inOnboarding) {
        if (openProgressRequest > 0 && !inOnboarding) {
            navController.navigate(ProgressRoute) {
                popUpToToday(save = true)
                launchSingleTop = true
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(openMedRequest.first, inOnboarding) {
        if (openMedRequest.first > 0 && !inOnboarding) navController.openMed(openMedRequest.second)
    }
    androidx.compose.runtime.LaunchedEffect(openFeedRequest, inOnboarding) {
        if (openFeedRequest > 0 && !inOnboarding) {
            navController.openClaude() // 011 T612 (ux §10): More › Claude
        }
    }
    // F1-09: these counters survive a recreate (MainActivity saves them), so each opens Today once per new value.
    // Already on Today: no navigate — launchSingleTop would replace Today's entry and drop what the tap just opened.
    val toToday: () -> Unit = {
        if (navController.currentDestination?.hasRoute(TodayRoute::class) != true) {
            navController.navigate(TodayRoute) {
                popUpToToday()
                launchSingleTop = true
            }
        }
    }
    OnNewRequest(snapNowRequest, !inOnboarding, toToday)
    OnNewRequest(closeDayRequest.first, !inOnboarding, toToday)
    OnNewRequest(weightRequest, !inOnboarding, toToday)
    val claudeFood: app.kalil.ui.claudemeal.ClaudeFoodViewModel = hiltViewModel()
    val claudeVisible by claudeFood.claudeConnected.collectAsStateWithLifecycle()
    val moreVm: app.kalil.ui.more.MoreViewModel = hiltViewModel()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val appSnackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    // D-52: food is recognised in the Claude app. The first time, the 3 steps; then Claude opens at once (T353).
    val context = androidx.compose.ui.platform.LocalContext.current
    val guideSeen by claudeFood.guideSeen.collectAsStateWithLifecycle()
    val projectSetUp by claudeFood.projectSetUp.collectAsStateWithLifecycle()
    val claudeClip: app.kalil.ui.claudemeal.ClaudeClipboardViewModel = hiltViewModel()
    var showGuide by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var importFirst by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<app.kalil.ui.claudemeal.ClaudeClipboardViewModel.Offer?>(null)
    }
    // V2-02: no focus within SNAP_FOCUS_MS — the clipboard can't be read, so Kalil asks instead of guessing.
    var askUnsure by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val cantOpen = stringResource(app.kalil.R.string.claude_guide_open_failed)
    val snapHint = stringResource(app.kalil.R.string.claude_snap_hint)
    val copyFailed = stringResource(app.kalil.R.string.claude_copy_failed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val launchClaude = app.kalil.claude.LocalOpenClaude.current
    val copyInstructions = app.kalil.ui.claudemeal.LocalCopyInstructions.current
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    val snapJobs = androidx.compose.runtime.remember { SnapJobs() }
    // T460b (D-60): copy the bundled instructions, say where to paste them (a snackbar, no own toast), open Claude.
    // V1-10: remembered — it is provided through a static CompositionLocal, so a new lambda would redraw everything.
    val copyAndOpen: (android.content.Context) -> Unit = androidx.compose.runtime.remember(
        scope,
        launchClaude,
        copyInstructions,
        snapHint,
        copyFailed,
        cantOpen,
    ) {
        { ctx ->
            // V1-12: a second press while the paste hint shows doesn't open Claude twice.
            if (snapJobs.opening?.isActive != true) {
                val copied = copyInstructions(ctx)
                snapJobs.opening = scope.launch {
                    // The paste hint — or, nothing to paste, that the copy failed (V1-03, never the hint). V2-05: the
                    // same short pause either way, so he reads it before Claude opens over Kalil; the hint is gone by
                    // the time he is back, so it never covers Today's + button. P-01: one branch.
                    launch { appSnackbar.showSnackbar(if (copied) snapHint else copyFailed, withDismissAction = true) }
                    kotlinx.coroutines.delay(SNAP_HINT_MS)
                    if (!launchClaude(ctx)) {
                        scope.launch {
                            appSnackbar.currentSnackbarData?.dismiss()
                            appSnackbar.showSnackbar(cantOpen, withDismissAction = true)
                        }
                    }
                }
            }
        }
    }
    // T460c: once the Project has the instructions, Snap only opens Claude.
    val snapNow: () -> Unit = {
        if (projectSetUp != true) {
            copyAndOpen(context)
        } else if (!launchClaude(context)) {
            scope.launch { appSnackbar.showSnackbar(cantOpen, withDismissAction = true) }
        }
    }
    // 005 T472 (A-4, A-11): the photo handoff experiment — the source sheet, the camera/picker, the preview.
    val handoffOn by claudeFood.handoffEnabled.collectAsStateWithLifecycle()
    // 007 T526 (FR-M17): „הדבק“'s highlight, recomputed by the "+" sheet and Add food when they are shown.
    val pasteOn by claudeFood.pasteHighlighted.collectAsStateWithLifecycle()
    val pasteHint = androidx.compose.runtime.remember(pasteOn) {
        app.kalil.ui.components.PasteHintState(pasteOn) { claudeFood.refreshPasteHint() }
    }
    val askWorked by claudeFood.askWorked.collectAsStateWithLifecycle()
    val handoff = app.kalil.ui.claudemeal.rememberSnapHandoffState()
    // The 1.4.1 route (D-60): the clipboard-pending check, the focus wait, the guide — unchanged (A-11, A-12).
    val classicSnap: () -> Unit = {
        snapJobs.finding = scope.launch {
            // V1-12: open-only (Project set up, guide seen) copies nothing, so there is nothing to ask about.
            val copies = projectSetUp != true || guideSeen != true
            // V1-01: Android lets only a focused app read the clipboard; a widget or reminder cold start
            // has no focus yet — read then, an unimported meal looked absent and was copied over.
            // V2-02: the wait is bounded; a Snap never fires much later and copies over the clipboard.
            val focused = !copies ||
                kotlinx.coroutines.withTimeoutOrNull(SNAP_FOCUS_MS) {
                    androidx.compose.runtime.snapshotFlow { windowInfo.isWindowFocused }.first { it }
                } != null
            // T460b (#13): a Claude meal he hasn't imported is on the clipboard — copying would replace it.
            val pending = if (copies && focused) claudeClip.pending() else null
            when {
                !focused -> askUnsure = true
                pending != null -> importFirst = pending
                guideSeen != true -> showGuide = true
                else -> snapNow()
            }
        }
    }
    // Every Snap (capture sheet, Add-food chip, meal reminder, widget) lands here: one tap to Claude (P10).
    val openClaude: (MealSlot?, String?) -> Unit = { slot, day ->
        // V1-12: one Snap at a time — a repeat while one is on its way (focus, the question, the hint) is ignored.
        // R3-05: so is one while a Snap question or the guide is up — never two dialogs stacked.
        // A-11: the SnapJobs guard covers the handoff sheet, the camera/picker and the preview too.
        val asking = askUnsure ||
            importFirst != null ||
            showGuide ||
            handoff.open ||
            askWorked ||
            // R1-06 (D5-01): a cold-start tap before the flag is read is ignored, never sent down the 1.4.1 route.
            handoffOn == null
        if (!snapJobs.busy() && !asking) {
            handoff.dropUndo() // R3-01, R3-03: a new Snap ends an old "Photo closed · Undo"
            claudeFood.mealHint(slot?.name, day)
            claudeFood.record(app.kalil.core.claude.LoopEventType.SNAP_TAP) // T473 (A-10): every Snap that starts
            claudeFood.sweepPhotos() // R1-07: old photos go on every Snap too, not only at process start
            if (handoffOn == true) {
                // A-15: no import came after the last send — "זה עבד?" first, then the sheet.
                snapJobs.finding = scope.launch {
                    if (claudeFood.askAtSnap()) handoff.sheetAfterAsk = true else handoff.sourceSheet = true
                }
            } else {
                classicSnap()
            }
        }
    }
    // P-02: the handoff's sheet, camera/picker, preview and "זה עבד?" live in SnapHandoffHost (SnapHandoff.kt).
    app.kalil.ui.claudemeal.SnapHandoffHost(
        state = handoff,
        claudeFood = claudeFood,
        snackbar = appSnackbar,
        hintMs = SNAP_HINT_MS,
        startOpening = { block ->
            // V1-12: the SnapJobs guard — one share at a time; leaving Kalil cancels it (R3-06, R1-01).
            (snapJobs.opening?.isActive != true).also { if (it) snapJobs.opening = scope.launch(block = block) }
        },
        classicSnap = classicSnap,
    )
    // C-12: asking Claude a question isn't food logging — no food guide in between.
    val coachClaude: () -> Unit = {
        if (!launchClaude(context)) scope.launch { appSnackbar.showSnackbar(cantOpen, withDismissAction = true) }
    }
    if (showGuide) {
        app.kalil.ui.claudemeal.ClaudeGuideDialog(
            onGo = {
                showGuide = false
                claudeFood.guideDone()
                copyAndOpen(context)
            },
            onDismiss = { showGuide = false },
        )
    }
    // V2-02: he left Kalil while a Snap waited for focus — it ends there; a later return never fires it.
    // R3-06: the same while the paste hint shows — Claude never opens from the background.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // Review 3 RX1 (BUG-104, F1-57): one watch for the app, on the controller this activity has now (a recreate brings
    // a new one): once the Add food entry it saw leaves the back stack — a pop, „סיום“, a tab switch that saves its
    // stack away — the steps that flow opened end, whether or not Add food is composed under a step.
    androidx.compose.runtime.DisposableEffect(navController) {
        var addFood: String? = null
        val watch = androidx.navigation.NavController.OnDestinationChangedListener { controller, _, _ ->
            // By destination id: the back stack as it is now (the KClass lookup reads it one change late).
            val now = controller.graph.findNode<AddFoodDest>()
                ?.let { d -> runCatching { controller.getBackStackEntry(d.id).id }.getOrNull() }
            if (addFood != null && now != addFood) app.kalil.ui.add.AddFlowSteps.left()
            addFood = now
        }
        navController.addOnDestinationChangedListener(watch)
        onDispose { navController.removeOnDestinationChangedListener(watch) }
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                snapJobs.finding?.cancel()
                snapJobs.opening?.cancel()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (askUnsure) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askUnsure = false },
            text = { Text(stringResource(app.kalil.R.string.claude_snap_clip_unsure)) },
            confirmButton = {
                androidx.compose.material3.Button(onClick = {
                    askUnsure = false
                    // A tap means Kalil has focus now: the clipboard can be read — R3-08: with the banner's check.
                    claudeClip.paste()
                    navController.openClaudeMeal()
                }) { Text(stringResource(app.kalil.R.string.claude_clip_import)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    askUnsure = false
                    if (guideSeen != true) showGuide = true else snapNow()
                }) { Text(stringResource(app.kalil.R.string.claude_snap_clip_skip)) }
            },
        )
    }
    importFirst?.let { offer ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { importFirst = null },
            text = { Text(stringResource(app.kalil.R.string.claude_clip_banner)) },
            confirmButton = {
                androidx.compose.material3.Button(onClick = {
                    importFirst = null
                    claudeClip.import(offer)
                    navController.openClaudeMeal()
                }) { Text(stringResource(app.kalil.R.string.claude_clip_import)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    importFirst = null
                    if (guideSeen != true) showGuide = true else snapNow()
                }) { Text(stringResource(app.kalil.R.string.claude_snap_clip_skip)) }
            },
        )
    }
    val pasteFromClaude: (MealSlot?, String?) -> Unit = { slot, day ->
        claudeFood.mealHint(slot?.name, day)
        claudeFood.paste()
        navController.openClaudeMeal()
    }
    // A "Snap" notification opens Claude once onboarding is over (review M10: nothing before that).
    val snapReady = guideSeen != null && projectSetUp != null && handoffOn != null
    androidx.compose.runtime.LaunchedEffect(snapRequest.first, inOnboarding, snapReady) {
        if (snapRequest.first > 0 && !inOnboarding && snapReady) openClaude(snapRequest.second, null)
    }
    // Share → Kalil (T351): the review opens over whatever he was doing; after onboarding if it's still running.
    androidx.compose.runtime.LaunchedEffect(claudeMealRequest, inOnboarding) {
        if (claudeMealRequest > 0 && !inOnboarding) navController.openClaudeMeal()
    }
    // 011 T605: the change bar, one per activity, docked above the navigation bar on every screen (not in onboarding).
    val changeBar: app.kalil.ui.changes.ChangeBarViewModel = hiltViewModel()
    // D-94 (T612a): one place asks „היום סגור. לפתוח ולהוסיף?“ for any food on a closed day (the app's own or outside).
    val dayLock: app.kalil.ui.daylock.DayLockViewModel = hiltViewModel()
    // 011 T606: the changes sheet opens over any screen (the bar's „שינויים (n)“, More › „שינויים“).
    var changesOpen by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    // 011 ux §7: 🕒 in an area pre-filters the sheet to that area and its day (null = all, today).
    var changesArea by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var changesDay by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val openChanges: (app.kalil.core.journal.Area?, String?) -> Unit = { area, day ->
        changesArea = area?.name
        changesDay = day
        changesOpen = true
    }
    // „פתח“ after "changed since" (bar and sheet): a meal opens in its editor; other rows stay where they are.
    val openChangedRow: (app.kalil.core.journal.RowKey) -> Unit = { row ->
        if (row.table == app.kalil.core.journal.JournalTables.FOOD_ENTRY) {
            changesOpen = false
            // 011 T608: a meal is edited in the Food area (FR-H22).
            navController.editInFood(row.rowId)
        } else if (row.table == app.kalil.core.journal.JournalTables.MEDICATION ||
            row.table == app.kalil.core.journal.JournalTables.MED_DOSE
        ) {
            // 016 review R-3: a medication or a dose changed since → its area (where its History and ⋮ are).
            changesOpen = false
            navController.navigate(app.kalil.ui.navigation.MedDest) { launchSingleTop = true }
        }
    }
    // 011 A-29: „בטל: …“ on the rows of the area where the bar's change happened.
    val undoAction = app.kalil.ui.changes.rememberUndoAction(changeBar)
    if (!inOnboarding) app.kalil.ui.daylock.DayLockDialogHost(dayLock)
    // F1-07: the waiting write failed after the reopen — said kindly, never a crash.
    val dayLockFailed = stringResource(app.kalil.R.string.day_locked_not_saved)
    androidx.compose.runtime.LaunchedEffect(dayLock) {
        dayLock.failed.collect { appSnackbar.showSnackbar(dayLockFailed, withDismissAction = true) }
    }
    if (changesOpen) {
        app.kalil.ui.changes.ChangesSheet(
            viewModel = hiltViewModel(),
            onDismiss = { changesOpen = false },
            onOpenRecentlyDeleted = {
                changesOpen = false
                navController.navigate(app.kalil.ui.navigation.RecentlyDeletedDest)
            },
            onOpenRow = openChangedRow,
            area = changesArea?.let { a -> app.kalil.core.journal.Area.entries.firstOrNull { it.name == a } },
            day = changesDay,
        )
    }
    // 014 T664 (A-18): on Progress and More the „+“ logs for today (the app's capture, no day).
    val frameCapture: (CaptureMethod, MealSlot?) -> Unit = { method, slot ->
        navController.capture(method, slot, openClaude, pasteFromClaude)
    }
    val frameCraving: () -> Unit = { claudeFood.record(app.kalil.core.claude.LoopEventType.CRAVING_OPEN) }
    // 014 T664 (FR-V10, FR-V11, D-105, D-109): the frame — the floating pill and the „+“ on the four tabs, the change
    // bar above them (and alone elsewhere, but not in the add flow, where the tray takes its place). The frame holds
    // the shared-transition scope, so the FAB → Review transform reaches the „+“ in the frame.
    val selectedTab = TopLevelDestination.entries.firstOrNull { destination?.hasRoute(it.route::class) == true }
    val moreUi by moreVm.ui.collectAsStateWithLifecycle()
    val bubbleClock = app.kalil.ui.components.rememberBubbleClock()
    // 014 T671 (FR-V40, D-105): the save moment — fed by the journal's new changes (the bar's own source) and held
    // while the add flow is on screen, so its hop plays once when „סיום“ returns.
    val saveMoment = androidx.compose.runtime.remember { app.kalil.ui.components.SaveMomentController() }
    androidx.compose.runtime.LaunchedEffect(changeBar, saveMoment) { changeBar.moments.collect(saveMoment::fire) }
    val inAdd = destination?.hasRoute(AddFoodDest::class) == true
    // 016 A-1: medication changes reach the bar only inside the medication area.
    val inMedArea = destination?.hasRoute(app.kalil.ui.navigation.MedDest::class) == true ||
        destination?.hasRoute(app.kalil.ui.navigation.MedToolsDest::class) == true
    androidx.compose.runtime.SideEffect { changeBar.medAreaShown(inMedArea) }
    androidx.compose.runtime.LaunchedEffect(inAdd) { saveMoment.holdForAdd(inAdd) }
    app.kalil.ui.components.KalilScaffold(
        bubbleClock = bubbleClock,
        saveMoment = saveMoment,
        selected = selectedTab,
        onSelect = { top ->
            navController.navigate(top.route) {
                popUpToToday(save = true)
                launchSingleTop = true
                restoreState = true
            }
        },
        moreUnread = claudeVisible && moreUi.claudeUnread,
        snackbarHost = { androidx.compose.material3.SnackbarHost(appSnackbar) },
        // 011 T609: the add flow has its own tray (line 2 = its last change); the bar waits until it ends.
        changeBar = if (!inOnboarding && destination?.hasRoute(AddFoodDest::class) != true) {
            {
                app.kalil.ui.changes.ChangeBarHost(
                    changeBar,
                    // 016 A-1: in the medication area the bar's „שינויים“ lists the area's changes (its 🕒).
                    onOpenChanges = {
                        openChanges(if (inMedArea) app.kalil.core.journal.Area.MED else null, null)
                    },
                    onOpenRow = openChangedRow,
                    floating = app.kalil.ui.components.LocalChangeBarFloats.current,
                )
            }
        } else {
            null
        },
    ) { padding ->
        val reduced = app.kalil.ui.theme.rememberReduceMotion()
        // 003 U-O-17: "Step X of Y" follows the way he took through onboarding (fresh, restored, existing).
        var path by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(onboardingResume?.path ?: OnboardingPath.FRESH)
        }
        // T443: each step is saved as it is reached; "done" only when he leaves the last one (SM-F-01).
        val progress: app.kalil.ui.onboarding.OnboardingProgressViewModel = hiltViewModel()
        val onboardingScope = androidx.compose.runtime.rememberCoroutineScope()

        @Composable
        fun Reached(step: OnboardingStep) = androidx.compose.runtime.LaunchedEffect(Unit) {
            progress.reached(path, step)
        }
        run {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.claudemeal.LocalCopyAndOpenClaude provides copyAndOpen,
                app.kalil.ui.components.LocalPasteHint provides pasteHint,
                app.kalil.ui.changes.LocalUndoAction provides undoAction,
                app.kalil.ui.daylock.LocalDayLockHost provides dayLock,
                // 014 T683: each tab's entrance plays once per session (memory and instance state only).
                app.kalil.ui.components.LocalEntrance provides androidx.compose.runtime.saveable.rememberSaveable(
                    saver = app.kalil.ui.components.EntranceLedger.Saver,
                ) { app.kalil.ui.components.EntranceLedger() },
            ) {
                NavHost(
                    navController = navController,
                    startDestination = if (startInOnboarding) OnboardingRestoreRoute else TodayRoute,
                    modifier = Modifier.navHostFrame(padding),
                    // 014 T683 (FR-V50): a tile → its area grows the tile (the shared element) and fades the area
                    // in; back (and predictive back) shrinks it to the tile; everything else fades through.
                    enterTransition = { with(app.kalil.ui.navigation.KalilNavTransitions) { navEnter(reduced) } },
                    exitTransition = { app.kalil.ui.navigation.KalilNavTransitions.exit(reduced) },
                    popEnterTransition = {
                        with(app.kalil.ui.navigation.KalilNavTransitions) { navPopEnter(reduced) }
                    },
                    popExitTransition = { app.kalil.ui.navigation.KalilNavTransitions.exit(reduced) },
                    // BUG-144: predictive back seeks the same pop transitions (never Navigation's 70 % scale).
                    predictivePopEnterTransition = {
                        with(app.kalil.ui.navigation.KalilNavTransitions) { navPopEnter(reduced) }
                    },
                    predictivePopExitTransition = {
                        with(app.kalil.ui.navigation.KalilNavTransitions) { navPredictivePopExit(reduced) }
                    },
                ) {
                    composable<TodayRoute> { home ->
                        ProvideNavScope {
                            androidx.compose.foundation.layout.Column {
                                app.kalil.ui.claudemeal.ClaudeClipboardBanner(onImport = {
                                    navController.openClaudeMeal()
                                })
                                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                                    TodayRoute(
                                        weightRequest = weightRequest,
                                        snapNowRequest = snapNowRequest.takeIf { !inOnboarding } ?: 0,
                                        closeDayRequest = closeDayRequest.takeIf { !inOnboarding } ?: (0 to null),
                                        onOpenCoach = { coachClaude() }, // T355: the coach is Claude, in the Claude app
                                        onCravingOpen = {
                                            // T473 (A-10 rule 7, P-03): on his tap only
                                            claudeFood.record(app.kalil.core.claude.LoopEventType.CRAVING_OPEN)
                                        },
                                        onOpenStory = { story ->
                                            home.ifFront {
                                                navController.navigate(app.kalil.ui.navigation.StoryDest(story))
                                            }
                                        },
                                        onAddToDay = {
                                            day,
                                            slot,
                                            ->
                                            navController.navigate(ManualEntryDest(slot = slot?.name, day = day))
                                        },
                                        onOpenSettings = { home.ifFront { navController.navigate(SettingsRoute()) } },
                                        onOpenRecentlyDeleted = {
                                            home.ifFront {
                                                navController.navigate(app.kalil.ui.navigation.RecentlyDeletedDest)
                                            }
                                        },
                                        onOpenMyFoods = { home.ifFront { navController.navigate(MyFoodsDest()) } },
                                        onOpenSafetyCheck = {
                                            home.ifFront {
                                                navController.navigate(app.kalil.ui.navigation.SafetyCheckDest)
                                            }
                                        },
                                        onHowCalculated = {
                                            home.ifFront {
                                                navController.openCalc(app.kalil.ui.about.CalcSection.CALORIES)
                                            }
                                        },
                                        onOpenSection = { s ->
                                            home.ifFront { navController.navigate(SettingsRoute(s.name)) }
                                        },
                                        // 014 T672 (D-110, A-15): the ring → the Calories full view at the target.
                                        onOpenTarget = {
                                            home.ifFront {
                                                navController.navigate(
                                                    app.kalil.ui.navigation.ChartFullDest(
                                                        app.kalil.core.chart.ChartTopic.CALORIES.name,
                                                        app.kalil.core.chart.ChartRange.MONTH.name,
                                                        app.kalil.ui.navigation.ChartFullDest.TARGET,
                                                    ),
                                                ) { launchSingleTop = true }
                                            }
                                        },
                                        onCapture = { method, slot ->
                                            navController.capture(method, slot, openClaude, pasteFromClaude)
                                        },
                                        // T408 (L9): on an earlier day, Claude, paste, barcode and the add sheet
                                        // log onto that day.
                                        onCaptureOnDay = { method, slot, day ->
                                            navController.capture(method, slot, openClaude, pasteFromClaude, day)
                                        },
                                        // DR-28: the Claude note / NUDGE → the Claude feed (a top-level tab).
                                        // 011 T612: Claude is no longer a tab — it opens over Today, Back returns.
                                        onOpenClaude = {
                                            navController.navigate(ClaudeRoute) { launchSingleTop = true }
                                        },
                                        onOpenReview = { id -> navController.navigate(ReviewDest(id)) },
                                        // 011 T611 (ux §2.2): the area cards open their areas.
                                        onOpenFood = { home.ifFront { navController.openFood() } },
                                        // F1-26 (H4-4): a second quick tap during the transition opens nothing.
                                        onOpenWaterArea = {
                                            home.ifFront { navController.navigate(app.kalil.ui.navigation.WaterDest) }
                                        },
                                        onOpenWeight = {
                                            home.ifFront { navController.navigate(app.kalil.ui.navigation.WeightDest) }
                                        },
                                        onOpenMovement = {
                                            home.ifFront {
                                                navController.navigate(app.kalil.ui.navigation.MovementDest)
                                            }
                                        },
                                        // 014 T691 (D-110): the fasting tile → the fasting area.
                                        onOpenFasting = {
                                            home.ifFront {
                                                navController.navigate(app.kalil.ui.navigation.FastingDest)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    composable<AddFoodDest> { entry ->
                        val day = entry.toRoute<AddFoodDest>().day // T408: the sheet's other ways keep the day
                        // 011 T609 (FR-H30): a log stays here; „סיום“ / Back leave to where the flow started.
                        // F1-32 (H3-8): a second „סיום“ / Back in the same frame leaves nothing more (never Food too).
                        val leave = {
                            if (navController.currentBackStackEntry?.id == entry.id) navController.backToOrigin()
                        }
                        // 014 T674 (A-37, BUG-089): „צלם לאחר כך“ in Add — the D-71 capture through today's state
                        // (the activity-scoped view model the frame FAB uses); today's flow only.
                        val todayVm = frameTodayViewModel()
                        val snapLater = app.kalil.ui.closeday.rememberSnapNow(todayVm::snapNow)
                        AddFoodRoute(
                            onSnapLater = if (day == null) {
                                { slot -> snapLater.launch(slot ?: MealSlot.OTHER) }
                            } else {
                                null
                            },
                            onBack = leave,
                            onLogged = {},
                            onDone = leave,
                            // 012 T630 (FR-W63): back in Food, the rows just added are tinted for 2 s.
                            onFinish = { ids ->
                                if (navController.currentBackStackEntry?.id == entry.id) navController.finishAdd(ids)
                            },
                            onMethod = { method, slot ->
                                navController.capture(method, slot, openClaude, pasteFromClaude, day, fromAdd = true)
                            },
                            onMyFoods = { slot -> navController.navigate(MyFoodsDest(slot = slot?.name, day = day)) },
                            // 007 FR-M05 / A-14: „לא מצאת…“ → manual entry with the name (or the kcal) and the meal.
                            onManual = { slot, name, kcal ->
                                navController.navigate(
                                    ManualEntryDest(slot = slot?.name, day = day, name = name, kcal = kcal),
                                )
                            },
                        )
                    }
                    composable<MyFoodsDest> {
                        app.kalil.ui.library.MyFoodsRoute(
                            onBack = { navController.popBackStack() },
                            onLogged = { navController.backToAdd() },
                            onEdit = { id, kind, copy -> navController.navigate(MyFoodEditDest(id, kind.name, copy)) },
                        )
                    }
                    composable<MyFoodEditDest> {
                        app.kalil.ui.library.MyFoodEditRoute(
                            onBack = { navController.popBackStack() },
                            // T413: a food from the label is logged too → Today shows its Undo.
                            onSaved = { logged ->
                                if (logged) {
                                    navController.backToAdd()
                                } else {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable<ReviewDest> { entry ->
                        val entryId = entry.toRoute<ReviewDest>().entryId
                        ProvideNavScope {
                            ReviewProposalRoute(
                                onDone = { navController.backToAdd() },
                                onBack = { navController.backToAdd() },
                                // T403 / 011 FR-H22: "Enter manually" edits this meal in Food's edit sheet.
                                onManual = { navController.editInFood(entryId) },
                            )
                        }
                    }
                    composable<BarcodeDest> { entry ->
                        val slot = entry.toRoute<BarcodeDest>().slot
                        val barcodeDay = entry.toRoute<BarcodeDest>().day
                        BarcodeRoute(
                            onDone = { navController.backToAdd() },
                            onBack = { navController.popBackStack() },
                            // T413 (G30): a miss → the My food form with the barcode only; Save logs it.
                            onCreateFromLabel = { code ->
                                navController.navigate(MyFoodEditDest(barcode = code, slot = slot, day = barcodeDay))
                            },
                            // 007 FR-M25 / A-2: manual entry carries the barcode; Claude only gets the meal and day.
                            onManual = { code ->
                                navController.navigate(ManualEntryDest(slot = slot, day = barcodeDay, barcode = code))
                            },
                            onSnapLabel = {
                                openClaude(slot?.let { s -> MealSlot.entries.firstOrNull { it.name == s } }, barcodeDay)
                            },
                        )
                    }
                    composable<ClaudeMealDest> {
                        ProvideNavScope {
                            app.kalil.ui.claudemeal.ClaudeMealRoute(
                                // FR-H33: a Claude meal is one step — back to where the flow started, not always Today
                                onDone = { navController.backToOrigin() },
                                onBack = {
                                    if (!navController.popBackStack()) navController.navigate(TodayRoute)
                                },
                                // 007 A-23 (FR-M06): the same meal and day, not a blank form.
                                onManual = { slot, day ->
                                    navController.navigate(ManualEntryDest(slot = slot?.name, day = day)) {
                                        popUpTo<ClaudeMealDest> { inclusive = true }
                                    }
                                },
                                // D4-03 / 011 FR-H22: "Open it" edits the meal it was added as, in Food's sheet.
                                onOpenMeal = { entryId -> navController.editInFood(entryId) },
                            )
                        }
                    }
                    composable<ManualEntryDest> {
                        ProvideNavScope {
                            ManualEntryRoute(
                                onDone = { navController.backToAdd() },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.FoodRoute> { foodEntry ->
                        val editRequest by foodEntry.savedStateHandle.getStateFlow<String?>(EDIT_REQUEST, null)
                            .collectAsStateWithLifecycle()
                        val highlightRequest by foodEntry.savedStateHandle
                            .getStateFlow<ArrayList<String>?>(HIGHLIGHT_REQUEST, null)
                            .collectAsStateWithLifecycle()
                        ProvideNavScope {
                            app.kalil.ui.food.FoodDayRoute(
                                onCapture = { method, slot ->
                                    navController.capture(method, slot, openClaude, pasteFromClaude)
                                },
                                onCaptureOnDay = { method, slot, day ->
                                    navController.capture(method, slot, openClaude, pasteFromClaude, day)
                                },
                                onAddToDay = { day, slot ->
                                    navController.navigate(ManualEntryDest(slot = slot?.name, day = day))
                                },
                                onOpenReview = { id -> navController.navigate(ReviewDest(id)) },
                                onOpenChanges = { day -> openChanges(app.kalil.core.journal.Area.FOOD, day) },
                                onOpenCoach = { coachClaude() },
                                onCravingOpen = {
                                    claudeFood.record(app.kalil.core.claude.LoopEventType.CRAVING_OPEN)
                                },
                                editRequest = editRequest,
                                onEditRequestHandled = { foodEntry.savedStateHandle[EDIT_REQUEST] = null },
                                highlightRequest = highlightRequest,
                                onHighlightHandled = { foodEntry.savedStateHandle[HIGHLIGHT_REQUEST] = null },
                            )
                        }
                    }
                    // 011 T610: the areas; 🕒 opens „שינויים“ pre-filtered to the area.
                    composable<app.kalil.ui.navigation.WaterDest> { areaEntry ->
                        AreaNavScope(navController, areaEntry) {
                            app.kalil.ui.areas.WaterAreaRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { day -> openChanges(app.kalil.core.journal.Area.WATER, day) },
                                onOpenChart = { navController.navigate(it) { launchSingleTop = true } },
                                chartVm = hiltViewModel(),
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.WeightDest> { areaEntry ->
                        AreaNavScope(navController, areaEntry) {
                            app.kalil.ui.areas.WeightAreaRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { openChanges(app.kalil.core.journal.Area.WEIGHT, null) },
                                onOpenChart = { navController.navigate(it) { launchSingleTop = true } },
                                onOpenMethod = { navController.openCalc(app.kalil.ui.about.CalcSection.PACE) },
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.MovementDest> { areaEntry ->
                        AreaNavScope(navController, areaEntry) {
                            app.kalil.ui.areas.MovementAreaRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { openChanges(app.kalil.core.journal.Area.MOVEMENT, null) },
                                // 014 T677: the steps chart and its ⤢ full view.
                                onOpenChart = { navController.navigate(it) { launchSingleTop = true } },
                                chartVm = hiltViewModel(),
                                microVm = hiltViewModel(key = "micro"),
                                onOpenSteps = {
                                    navController.navigate(
                                        SettingsRoute(app.kalil.ui.navigation.SettingsSection.STEPS.name),
                                    )
                                },
                            )
                        }
                    }
                    // 014 T691 (D-110, A-5): the fasting area; „הגדרות צום“ → Settings › My day.
                    composable<app.kalil.ui.navigation.FastingDest> { areaEntry ->
                        AreaNavScope(navController, areaEntry) {
                            val todayVm = frameTodayViewModel()
                            val today by todayVm.state.collectAsStateWithLifecycle()
                            app.kalil.ui.fasting.FastingAreaRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { openChanges(null, null) },
                                onOpenSettings = {
                                    navController.navigate(
                                        SettingsRoute(app.kalil.ui.navigation.SettingsSection.MY_DAY.name),
                                    )
                                },
                                lifted = today.dayOffset == 0 && today.fastLiftedToday,
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.MedDest> { areaEntry ->
                        AreaNavScope(navController, areaEntry) {
                            app.kalil.ui.areas.MedAreaRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { openChanges(app.kalil.core.journal.Area.MED, null) },
                                onOpenTrend = { navController.openCalc(app.kalil.ui.about.CalcSection.TREND) },
                                onOpenTools = {
                                    navController.navigate(app.kalil.ui.navigation.MedToolsDest()) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenHistory = {
                                    navController.navigate(
                                        app.kalil.ui.navigation.MedToolsDest(app.kalil.ui.med.area.MED_TOOLS_HISTORY),
                                    ) { launchSingleTop = true }
                                },
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.MedToolsDest> { entry ->
                        ProvideNavScope {
                            app.kalil.ui.med.area.MedToolsRoute(
                                onBack = { navController.popBackStack() },
                                onOpenChanges = { openChanges(app.kalil.core.journal.Area.MED, null) },
                                target = entry.toRoute<app.kalil.ui.navigation.MedToolsDest>().target,
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.MoreRoute> {
                        // 011 T612 (ux §8): each row opens its place; areas return here with Back.
                        // 014 T683 (FR-V50): its area tiles grow into their areas ([AreaScope]).
                        ProvideNavScope {
                            androidx.compose.runtime.CompositionLocalProvider(
                                app.kalil.ui.navigation.LocalAreaFromMore provides true,
                            ) {
                                app.kalil.ui.more.MoreRoute(claudeVisible = claudeVisible, onOpen = { item, fastingOn ->
                                    navController.openMoreItem(item, fastingOn) { openChanges(null, null) }
                                })
                            }
                        }
                        TodayFab(TopLevelDestination.MORE, frameCapture, frameCraving, coachClaude)
                    }
                    composable<ProgressRoute> {
                        ProvideNavScope {
                            ProgressRoute(
                                onOpenStory = { navController.navigate(app.kalil.ui.navigation.StoryDest(it)) },
                                onOpenWeighIns = { navController.navigate(app.kalil.ui.navigation.WeightDest) },
                                onOpenChart = { navController.navigate(it) { launchSingleTop = true } },
                                onOpenWorkouts = { navController.navigate(app.kalil.ui.navigation.MovementDest) },
                                onOpenMethod = { navController.openCalc(app.kalil.ui.about.CalcSection.PACE) },
                            )
                            TodayFab(TopLevelDestination.PROGRESS, frameCapture, frameCraving, coachClaude)
                        }
                    }
                    // 014 T670 (plan §3.4): the full view enters from the end side, spatial default;
                    // reduce motion → fade.
                    composable<app.kalil.ui.navigation.ChartFullDest>(
                        enterTransition = {
                            with(app.kalil.ui.navigation.KalilNavTransitions) { fullViewEnter(reduced) }
                        },
                        popExitTransition = {
                            with(app.kalil.ui.navigation.KalilNavTransitions) { fullViewPopExit(reduced) }
                        },
                    ) { entry ->
                        val dest = entry.toRoute<app.kalil.ui.navigation.ChartFullDest>()
                        val topic = app.kalil.core.chart.ChartTopic.entries.firstOrNull { it.name == dest.topic }
                        val range = app.kalil.core.chart.ChartRange.entries.firstOrNull { it.name == dest.range }
                        val actions = app.kalil.ui.progress.ChartFullActions(
                            onBack = { navController.popBackStack() },
                            onOpenFood = { navController.openFood() },
                            onOpenWater = { navController.openWaterFromFull() },
                            onHowCalculated = { navController.openCalc(app.kalil.ui.about.CalcSection.WEEKLY) },
                        )
                        // 014 T672 (A-15): the ring → target shared element lands on „איך נקבע היעד“.
                        ProvideNavScope {
                            app.kalil.ui.progress.ChartFullRoute(
                                topic = topic ?: app.kalil.core.chart.ChartTopic.WEIGHT,
                                initialRange = range ?: app.kalil.core.chart.ChartRange.MONTH,
                                section = dest.section,
                                actions = actions,
                            )
                        }
                    }
                    composable<app.kalil.ui.navigation.StoryDest> { entry ->
                        app.kalil.ui.story.StoryRoute(
                            id = entry.toRoute<app.kalil.ui.navigation.StoryDest>().id,
                            onClose = { navController.popBackStack() },
                        )
                    }
                    composable<ClaudeRoute> {
                        ClaudeFeedRoute(
                            onOpenCoach = { coachClaude() }, // T355
                            onSetUp = {
                                navController.navigate(
                                    SettingsRoute(app.kalil.ui.navigation.SettingsSection.CLAUDE.name),
                                )
                            },
                        )
                    }
                    composable<SettingsRoute> { entry ->
                        val section = entry.toRoute<SettingsRoute>().section
                            ?.let { s -> app.kalil.ui.navigation.SettingsSection.entries.firstOrNull { it.name == s } }
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            section = section,
                            onPasteFromClaude = { pasteFromClaude(null, null) },
                            onOpenRecentlyDeleted = {
                                navController.navigate(app.kalil.ui.navigation.RecentlyDeletedDest)
                            },
                            onOpenMyFoods = { navController.navigate(MyFoodsDest()) },
                            onOpenChanges = { openChanges(null, null) },
                            onOpenSafetyCheck = { navController.navigate(app.kalil.ui.navigation.SafetyCheckDest) },
                            onOpenHowCalculated = { navController.openCalc(app.kalil.ui.about.CalcSection.CALORIES) },
                            // 016 FR-MA04: the medication area on top of Settings (Back returns here).
                            onOpenMedication = {
                                navController.navigate(app.kalil.ui.navigation.MedDest) { launchSingleTop = true }
                            },
                        )
                    }
                    // 013 FR-I01/I02: „על קליל“ — three pages; the links open page 2 at their section.
                    composable<app.kalil.ui.navigation.AboutDest> { entry ->
                        val dest = entry.toRoute<app.kalil.ui.navigation.AboutDest>()
                        app.kalil.ui.about.AboutRoute(
                            page = app.kalil.ui.about.AboutPage.entries.firstOrNull { it.name == dest.page }
                                ?: app.kalil.ui.about.AboutPage.WHAT,
                            section = app.kalil.ui.about.CalcSection.entries.firstOrNull { it.name == dest.section },
                            actions = app.kalil.ui.about.AboutActions(
                                onBack = { navController.popBackStack() },
                                onOpenPage = { navController.navigate(app.kalil.ui.navigation.AboutDest(it.name)) },
                            ),
                        )
                    }
                    composable<app.kalil.ui.navigation.SafetyCheckDest> {
                        app.kalil.ui.safety.SafetyCheckRoute(
                            onDone = { navController.popBackStack() },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<app.kalil.ui.navigation.RecentlyDeletedDest> {
                        app.kalil.ui.deleted.RecentlyDeletedRoute(onBack = { navController.popBackStack() })
                    }
                    composable<OnboardingRestoreRoute> { entry ->
                        val folderToRestore by entry.savedStateHandle.getStateFlow<String?>(RESTORE_FOLDER, null)
                            .collectAsStateWithLifecycle()
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.WELCOME, path) {
                            RestoreRoute(
                                folderToRestore = folderToRestore,
                                onFolderTaken = { entry.savedStateHandle[RESTORE_FOLDER] = null },
                                onDone = {
                                    path = OnboardingPath.RESTORED
                                    navController.navigate(OnboardingRemindersRoute)
                                },
                                onStartFresh = {
                                    path = OnboardingPath.FRESH
                                    navController.navigate(OnboardingFolderRoute)
                                },
                            )
                        }
                    }
                    composable<OnboardingFolderRoute> {
                        Reached(OnboardingStep.FOLDER)
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.FOLDER, path) {
                            BackupFolderRoute(
                                onContinue = { navController.navigate(OnboardingSetupRoute) },
                                onAlreadySetUp = {
                                    path = OnboardingPath.EXISTING
                                    navController.navigate(OnboardingRemindersRoute)
                                },
                                onRestoreFolder = { uri ->
                                    runCatching {
                                        navController.getBackStackEntry<OnboardingRestoreRoute>()
                                            .savedStateHandle[RESTORE_FOLDER] = uri
                                    }
                                    navController.popBackStack<OnboardingRestoreRoute>(inclusive = false)
                                },
                            )
                        }
                    }
                    composable<OnboardingSetupRoute> {
                        Reached(OnboardingStep.PROFILE)
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.PROFILE, path) {
                            SetupRoute(onDone = {
                                navController.navigate(app.kalil.ui.navigation.OnboardingSafetyRoute)
                            })
                        }
                    }
                    // 013 FR-C03 (A-5): the safety step, in the profile step's frame (no stored step of its own).
                    composable<app.kalil.ui.navigation.OnboardingSafetyRoute> {
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.PROFILE, path) {
                            app.kalil.ui.safety.SafetyCheckRoute(onDone = {
                                navController.navigate(OnboardingDayRoute)
                            })
                        }
                    }
                    composable<OnboardingDayRoute> {
                        Reached(OnboardingStep.DAY)
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.DAY, path) {
                            app.kalil.ui.onboarding.DaySetupRoute(onDone = {
                                navController.navigate(OnboardingRemindersRoute)
                            })
                        }
                    }
                    composable<OnboardingRemindersRoute> {
                        Reached(OnboardingStep.REMINDERS)
                        app.kalil.ui.onboarding.OnboardingFrame(
                            OnboardingStep.REMINDERS,
                            path,
                        ) {
                            RemindersStepRoute(onDone = {
                                navController.navigate(app.kalil.ui.navigation.OnboardingPhotoRoute)
                            })
                        }
                    }
                    composable<app.kalil.ui.navigation.OnboardingPhotoRoute> {
                        Reached(OnboardingStep.PHOTO)
                        app.kalil.ui.onboarding.OnboardingFrame(OnboardingStep.PHOTO, path) {
                            app.kalil.ui.claudemeal.ClaudeFoodStep(onDone = {
                                onboardingScope.launch {
                                    progress.finish()
                                    navController.enterMain()
                                }
                            })
                        }
                    }
                }
                // SM-F-01: a swiped-away onboarding opens where he was, with the earlier steps behind it for Back.
                var resumed by androidx.compose.runtime.saveable.rememberSaveable {
                    androidx.compose.runtime.mutableStateOf(false)
                }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    val at = onboardingResume?.takeIf { startInOnboarding && !resumed }
                    resumed = true
                    at?.let { app.kalil.ui.onboarding.resumeStack(it) }?.forEach { navController.navigate(it.route()) }
                }
            }
        }
    }
}

/**
 * 014 T664 (FR-V11, D-109, A-18): the „+“ of Progress and More — it captures for today, through today's state (an
 * activity-scoped [app.kalil.ui.today.TodayViewModel]), so a closed today asks first (D-94); the craving sheet and the
 * break-fast question are Food's ([app.kalil.ui.food.rememberFoodCapture]). Water, weight and a workout open their
 * areas.
 */
@Composable
private fun TodayFab(
    tab: TopLevelDestination,
    onCapture: (CaptureMethod, MealSlot?) -> Unit,
    onCravingOpen: () -> Unit,
    onOpenCoach: () -> Unit,
) {
    val vm = frameTodayViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val today = app.kalil.ui.food.todayState(state)
    val food = app.kalil.ui.food.rememberFoodCapture(vm, onCapture, onCravingOpen, onOpenCoach)
    val capture = app.kalil.ui.food.rememberDayCapture(
        today,
        food.capture,
        { method, slot, _ -> food.capture(method, slot) },
        { _, slot -> food.capture(CaptureMethod.MANUAL, slot) },
        onToday = {},
        onOpenWater = { onCapture(CaptureMethod.WATER, null) },
    )
    app.kalil.ui.components.FrameFab(tab, capture.takeIf { !state.loading })
}

/**
 * The frame's activity-scoped [app.kalil.ui.today.TodayViewModel] (the „+“ of Progress and More, Fasting, Add's
 * snap-later): always today — BUG-175, never the day Today/Food shows ([app.kalil.ui.today.SelectedDay]).
 */
@Composable
private fun frameTodayViewModel(): app.kalil.ui.today.TodayViewModel =
    hiltViewModel<app.kalil.ui.today.TodayViewModel>(
        viewModelStoreOwner = androidx.activity.compose.LocalActivity.current as androidx.lifecycle.ViewModelStoreOwner,
        key = "frame_fab",
    ).also { it.pinToToday() }

/** A new answer always gets a fresh review: one already open is replaced (the newest block wins, T351). */
private fun NavHostController.openClaudeMeal() = navigate(ClaudeMealDest) {
    popUpTo<ClaudeMealDest> { inclusive = true }
}

/** 011 T612 (ux §10): OPEN_FEED → the More tab, then Claude on top of it (Back returns to More). */
private fun NavHostController.openClaude() {
    navigate(app.kalil.ui.navigation.MoreRoute) {
        popUpToToday(save = true)
        launchSingleTop = true
        restoreState = true
    }
    navigate(ClaudeRoute) { launchSingleTop = true }
}

/**
 * 016 FR-MA03 (plan §5.4): the back stack Today › More › the area (› Tools for a TOOLS_TASKS / TOOLS_SUMMARY target,
 * T734a).
 */
private fun NavHostController.openMed(target: app.kalil.ui.navigation.MedTarget) {
    navigate(app.kalil.ui.navigation.MoreRoute) {
        popUpToToday(save = true)
        launchSingleTop = true
    }
    navigate(app.kalil.ui.navigation.MedDest) { launchSingleTop = true }
    if (target != app.kalil.ui.navigation.MedTarget.AREA) {
        if (target == app.kalil.ui.navigation.MedTarget.TOOLS_SUMMARY) {
            app.kalil.ui.med.MedSummaryRequest.pending.value = true
        }
        navigate(app.kalil.ui.navigation.MedToolsDest(target.name)) { launchSingleTop = true }
    }
}

/** 013 FR-I02: a „איך זה מחושב?“ link opens „איך קליל מחשב“ at [section]; Back returns to the link's screen. */
private fun NavHostController.openCalc(section: app.kalil.ui.about.CalcSection) =
    navigate(app.kalil.ui.navigation.AboutDest(app.kalil.ui.about.AboutPage.CALC.name, section.name)) {
        launchSingleTop = true
    }

/** 011 T612 (ux §8): a More row opens its place on top of More. */
private fun NavHostController.openMoreItem(
    item: app.kalil.ui.more.MoreItem,
    fastingOn: Boolean,
    openChanges: () -> Unit,
) {
    val section = app.kalil.ui.navigation.SettingsSection.MY_DAY.name // „צום“: fasting is under „היום שלי“
    when (item) {
        app.kalil.ui.more.MoreItem.CLAUDE -> navigate(ClaudeRoute) { launchSingleTop = true }
        app.kalil.ui.more.MoreItem.WATER -> navigate(app.kalil.ui.navigation.WaterDest)
        app.kalil.ui.more.MoreItem.WEIGHT -> navigate(app.kalil.ui.navigation.WeightDest)
        app.kalil.ui.more.MoreItem.MOVEMENT -> navigate(app.kalil.ui.navigation.MovementDest)
        app.kalil.ui.more.MoreItem.MED -> navigate(app.kalil.ui.navigation.MedDest)
        // A-8: on → the fasting area; off → Settings › My day (1.9.3).
        app.kalil.ui.more.MoreItem.FASTING ->
            if (fastingOn) navigate(app.kalil.ui.navigation.FastingDest) else navigate(SettingsRoute(section))
        app.kalil.ui.more.MoreItem.CHANGES -> openChanges()
        app.kalil.ui.more.MoreItem.DELETED -> navigate(app.kalil.ui.navigation.RecentlyDeletedDest)
        app.kalil.ui.more.MoreItem.MY_FOODS -> navigate(MyFoodsDest())
        // 014 A-25: the backup row (and its „גבה עכשיו“) does what Today's BackupBanner does: Settings › Backup.
        app.kalil.ui.more.MoreItem.SETTINGS, app.kalil.ui.more.MoreItem.BACKUP ->
            navigate(SettingsRoute(app.kalil.ui.more.settingsSection(item)))
        app.kalil.ui.more.MoreItem.ABOUT -> navigate(app.kalil.ui.navigation.AboutDest())
        // A-25: „צומות קודמים“ opens its sheet over More (MoreScreen holds it); nothing to navigate.
        app.kalil.ui.more.MoreItem.PAST_FASTS -> Unit
    }
}

/**
 * F1-26 (H4-4): a tap opens a screen only while this one is in front (RESUMED) — a second quick tap, landing while
 * the first screen slides in, opens nothing (never the same screen twice on the stack).
 */
private inline fun androidx.navigation.NavBackStackEntry.ifFront(open: () -> Unit) {
    if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) open()
}

/** The Food tab (011 T608), as a tab switch keeps each tab's stack. */
private fun NavHostController.openFood() = navigate(app.kalil.ui.navigation.FoodRoute) {
    popUpToToday(save = true)
    launchSingleTop = true
    restoreState = true
}

/** BUG-190: a Water full-view row goes back to the Water area under it, never a second Water screen. */
private fun NavHostController.openWaterFromFull() {
    if (!popBackStack<app.kalil.ui.navigation.WaterDest>(inclusive = false)) navigate(app.kalil.ui.navigation.WaterDest)
}

/** 011 FR-H22 / T611: a meal is edited in Food's sheet — Review „הזן ידנית“, Claude „פתח“, a „שינויים“ row. */
private fun NavHostController.editInFood(entryId: String) {
    // Food under this screen (Review / Claude opened from it): back to it; else the Food tab.
    if (!popBackStack<app.kalil.ui.navigation.FoodRoute>(inclusive = false)) openFood()
    runCatching { getBackStackEntry<app.kalil.ui.navigation.FoodRoute>() }.getOrNull()
        ?.savedStateHandle?.set(EDIT_REQUEST, entryId)
}

/**
 * 011 T609 (FR-H32): leaves the add flow to where it started — Food when the flow began there, else Today (a share
 * with nothing under it lands on Today).
 */
internal fun NavHostController.backToOrigin() {
    if (popBackStack<app.kalil.ui.navigation.FoodRoute>(inclusive = false)) return
    if (popBackStack<TodayRoute>(inclusive = false)) return
    navigate(TodayRoute) { popUpTo(graph.id) { inclusive = true } }
}

/** 012 T630 (FR-W63): „סיום“ leaves to the origin; when that is Food, it tints the flow's [ids] for 2 s. */
internal fun NavHostController.finishAdd(ids: Set<String>) {
    backToOrigin()
    currentBackStackEntry?.takeIf { it.destination.hasRoute(app.kalil.ui.navigation.FoodRoute::class) }
        ?.savedStateHandle?.set(HIGHLIGHT_REQUEST, ArrayList(ids))
}

/** 011 T609: an item saved on a step of the flow (manual, barcode, My foods, review) returns to Add food's tray. */
internal fun NavHostController.backToAdd() {
    if (!popBackStack<AddFoodDest>(inclusive = false)) backToOrigin()
}

/**
 * F1-11: the tabs' root. Today is the bottom of the stack on every start — also right after onboarding, whose graph
 * still starts at the onboarding route (not on the stack then, so popping up to the graph's start did nothing and
 * the tabs stacked).
 */
private fun androidx.navigation.NavOptionsBuilder.popUpToToday(save: Boolean = false) =
    popUpTo<TodayRoute> { saveState = save }

/** Leaves onboarding for Today, clearing the onboarding back stack. */
private fun NavHostController.enterMain() = navigate(TodayRoute) {
    popUpTo(graph.id) { inclusive = true }
}

/** Where each logging method goes (D-52: photos and descriptions go to Claude). */
private fun NavHostController.capture(
    method: CaptureMethod,
    slot: MealSlot?,
    openClaude: (MealSlot?, String?) -> Unit,
    pasteFromClaude: (MealSlot?, String?) -> Unit,
    /** T408 (L9): an earlier day from Today's ‹ day › — every way of logging lands on it; null = now. */
    day: String? = null,
    /** 011 T609: asked from Add food itself (its result returns there). */
    fromAdd: Boolean = false,
) {
    when (method) {
        CaptureMethod.CLAUDE -> openClaude(slot, day)
        CaptureMethod.PASTE -> pasteFromClaude(slot, day)
        CaptureMethod.MANUAL -> navigate(ManualEntryDest(slot = slot?.name, day = day))
        CaptureMethod.BARCODE -> {
            // 011 ux §13.2: a scan from the "+" sheet opens Add food underneath, so it lands in the tray.
            if (!fromAdd) navigate(AddFoodDest(slot = slot?.name, day = day))
            navigate(BarcodeDest(slot = slot?.name, day = day))
        }
        // 011 T611: from Food's "+" sheet, water, weight and a workout open their areas (home has no FAB).
        CaptureMethod.WATER -> navigate(app.kalil.ui.navigation.WaterDest)
        CaptureMethod.WEIGHT -> navigate(app.kalil.ui.navigation.WeightDest)
        CaptureMethod.WORKOUT -> navigate(app.kalil.ui.navigation.MovementDest)
        else -> navigate(AddFoodDest(slot = slot?.name, day = day))
    }
}

/** The backup-folder step hands a folder with a backup back to the restore step (re-audit R-06). */
private const val RESTORE_FOLDER = "restore_folder"

private val ONBOARDING_ROUTES = listOf(
    OnboardingRestoreRoute::class,
    OnboardingFolderRoute::class,
    OnboardingSetupRoute::class,
    app.kalil.ui.navigation.OnboardingSafetyRoute::class,
    OnboardingDayRoute::class,
    OnboardingRemindersRoute::class,
    app.kalil.ui.navigation.OnboardingPhotoRoute::class,
)

/** T403: Review › "Enter manually" asks Food (011 T611; Today in 1.8) to open its edit sheet for that meal. */
private const val EDIT_REQUEST = "edit_request"

/** 012 T630 (FR-W63): Add food's „סיום“ hands Food the entries the flow added, to tint them for 2 s. */
internal const val HIGHLIGHT_REQUEST = "highlight_request"

/** T460b: how long the paste hint shows before Claude opens over it. */
private const val SNAP_HINT_MS = 1_500L

/** V2-02: how long a Snap waits for window focus before it asks instead of reading the clipboard. */
private const val SNAP_FOCUS_MS = 3_000L

/** V1-12: the Snap on its way — [finding] focus and the clipboard question, then [opening] Claude after the hint. */
private class SnapJobs {
    var finding: kotlinx.coroutines.Job? = null
    var opening: kotlinx.coroutines.Job? = null

    fun busy() = finding?.isActive == true || opening?.isActive == true
}

/** F1-09: runs [action] once for each new [request] counter value; the last handled one is saved (recreate-safe). */
@Composable
private fun OnNewRequest(request: Int, enabled: Boolean, action: () -> Unit) {
    var handled by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(request, enabled) {
        if (enabled && request > handled) {
            handled = request
            action()
        }
    }
}

/**
 * Review R-3 (edge-to-edge): the root Scaffold's padding frames the NavHost and is **consumed**, so a destination's own
 * Scaffold / TopAppBar / `imePadding` never adds the status bar, the navigation bar or the bottom bar a second time.
 */
fun Modifier.navHostFrame(padding: androidx.compose.foundation.layout.PaddingValues): Modifier =
    padding(padding).consumeWindowInsets(padding)
