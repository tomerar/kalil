package app.kalil.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import app.kalil.ui.diary.DiaryRoute
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.BarcodeDest
import app.kalil.ui.navigation.ClaudeMealDest
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.DiaryRoute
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
    /** "📷 Snap" from a meal reminder (counter) → the Claude app, where food is recognised (D-52). */
    snapRequest: Pair<Int, MealSlot?> = 0 to null,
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
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(openFeedRequest, inOnboarding) {
        if (openFeedRequest > 0 && !inOnboarding) {
            navController.navigate(ClaudeRoute) { launchSingleTop = true }
        }
    }
    androidx.compose.runtime.LaunchedEffect(weightRequest, inOnboarding) {
        if (weightRequest > 0 && !inOnboarding) {
            navController.navigate(TodayRoute) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
    }
    val claudeFood: app.kalil.ui.claudemeal.ClaudeFoodViewModel = hiltViewModel()
    val claudeVisible by claudeFood.claudeConnected.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { destination?.hasRoute(it.route::class) == true }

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
    val handoffWorked by claudeFood.handoffWorked.collectAsStateWithLifecycle()
    val askWorked by claudeFood.askWorked.collectAsStateWithLifecycle()
    var sourceSheet by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var sheetAfterAsk by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var preview by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var previewNoClaude by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var picking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // R1-01: Send was tapped and the hint shows — the preview hides but keeps its photo until the share happened.
    var sending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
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
            sourceSheet ||
            preview != null ||
            picking ||
            askWorked ||
            // R1-06 (D5-01): a cold-start tap before the flag is read is ignored, never sent down the 1.4.1 route.
            handoffOn == null
        if (!snapJobs.busy() && !asking) {
            claudeFood.mealHint(slot?.name, day)
            claudeFood.record(app.kalil.core.claude.LoopEventType.SNAP_TAP) // T473 (A-10): every Snap that starts
            claudeFood.sweepPhotos() // R1-07: old photos go on every Snap too, not only at process start
            if (handoffOn == true) {
                // A-15: no import came after the last send — "זה עבד?" first, then the sheet.
                snapJobs.finding = scope.launch {
                    if (claudeFood.askAtSnap()) sheetAfterAsk = true else sourceSheet = true
                }
            } else {
                classicSnap()
            }
        }
    }
    val handoffHint = stringResource(app.kalil.R.string.handoff_hint)
    val photoFailed = stringResource(app.kalil.R.string.handoff_photo_failed)
    val copyLabel = stringResource(app.kalil.R.string.claude_copy)
    val handoffSend = app.kalil.ui.claudemeal.LocalHandoffSend.current
    val onPhoto: (app.kalil.food.HandoffPhoto) -> Unit = { photo ->
        picking = false
        when (photo) {
            is app.kalil.food.HandoffPhoto.Ready -> {
                previewNoClaude = false
                preview = photo.file.path
            }
            app.kalil.food.HandoffPhoto.Cancelled -> sourceSheet = true // back to Snap
            app.kalil.food.HandoffPhoto.Failed -> scope.launch {
                val r = appSnackbar.showSnackbar(photoFailed, actionLabel = copyLabel, withDismissAction = true)
                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                    classicSnap()
                }
            }
        }
    }
    val fakeSource = app.kalil.ui.claudemeal.LocalHandoffPhotoSource.current
    val photoSource = fakeSource?.invoke(claudeFood.photos, onPhoto)
        ?: app.kalil.ui.claudemeal.rememberHandoffPhotoSource(claudeFood.photos, onPhoto)
    if (sourceSheet) {
        app.kalil.ui.claudemeal.SnapSourceSheet(
            copyFirst = handoffWorked == false,
            onCamera = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.SOURCE_PICK)
                sourceSheet = false
                picking = true
                photoSource.camera()
            },
            onGallery = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.SOURCE_PICK)
                sourceSheet = false
                picking = true
                photoSource.gallery()
            },
            onCopy = {
                claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                sourceSheet = false
                classicSnap()
            },
            onDismiss = { sourceSheet = false },
        )
    }
    // The share itself, after the hint (A-9 outcomes).
    val sendPhoto: (java.io.File) -> Unit = { file ->
        val uri = app.kalil.claude.ClaudeHandoff.uriFor(context, file)
        when (handoffSend(context, uri, app.kalil.claude.ClaudeInstructions.text(context))) {
            // Sent: the file stays until the 24 h sweep — Claude may still read it (A-14).
            app.kalil.claude.ClaudeHandoff.Outcome.CLAUDE,
            app.kalil.claude.ClaudeHandoff.Outcome.CHOOSER,
            -> {
                preview = null
                claudeFood.handoffSent()
            }
            // A-9: the Play Store opened; back here the photo waits with the 1.4.1 route.
            app.kalil.claude.ClaudeHandoff.Outcome.STORE -> {
                appSnackbar.currentSnackbarData?.dismiss()
                previewNoClaude = true
            }
            app.kalil.claude.ClaudeHandoff.Outcome.NONE -> {
                appSnackbar.currentSnackbarData?.dismiss()
                preview = null
                claudeFood.photos.discard(file)
                classicSnap()
            }
        }
    }
    preview?.let { path ->
        val file = java.io.File(path)
        // Swept, or gone after a process death: back to Today, nothing sent (F30 I1).
        androidx.compose.runtime.LaunchedEffect(path) { if (!file.isFile) preview = null }
        if (file.isFile && !sending) {
            app.kalil.ui.claudemeal.HandoffPreviewDialog(
                file = file,
                notInstalled = previewNoClaude,
                onSend = {
                    if (snapJobs.opening?.isActive != true) {
                        // R1-01: the preview keeps its photo until the share really happened. Leaving Kalil during
                        // the hint cancels the share (R3-06) and the preview is there again on return.
                        sending = true
                        snapJobs.opening = scope.launch {
                            try {
                                // V2-05: the next step is said before Claude covers Kalil (the 1.4.1 hint's pause).
                                launch { appSnackbar.showSnackbar(handoffHint, withDismissAction = true) }
                                kotlinx.coroutines.delay(SNAP_HINT_MS)
                                sendPhoto(file)
                            } finally {
                                sending = false
                            }
                        }
                    }
                },
                onNotNow = {
                    claudeFood.photos.discard(file) // FR-P03: an unsent photo goes at once
                    preview = null
                },
                // R1-12 (P9): Back only closes — the photo stays until the 24 h sweep, nothing is deleted on Back.
                onBack = { preview = null },
                onCopy = {
                    claudeFood.record(app.kalil.core.claude.LoopEventType.COPY_INSTRUCTIONS)
                    claudeFood.photos.discard(file)
                    preview = null
                    classicSnap()
                },
            )
        }
    }
    if (askWorked || sheetAfterAsk) {
        val next: () -> Unit = {
            if (sheetAfterAsk) {
                sheetAfterAsk = false
                sourceSheet = true
            }
        }
        app.kalil.ui.claudemeal.HandoffWorkedDialog(
            onAnswer = {
                claudeFood.answerWorked(it)
                next()
            },
            onLater = {
                claudeFood.askLater()
                next()
            },
        )
    }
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
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(appSnackbar) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    // 003 FR-E10: the Claude tab appears once Claude is connected (hidden until set up).
                    // T416 (L9): the Diary tab is back as History's day list — at most 4 tabs with Claude.
                    val tabs = TopLevelDestination.entries.filter {
                        it != TopLevelDestination.CLAUDE || claudeVisible
                    }
                    tabs.forEach { top ->
                        val selected = destination?.hasRoute(top.route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(top.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) top.selectedIcon else top.icon, contentDescription = null) },
                            label = { Text(stringResource(top.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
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
        androidx.compose.animation.SharedTransitionLayout {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.navigation.LocalSharedTransitionScope provides this,
                app.kalil.ui.claudemeal.LocalCopyAndOpenClaude provides copyAndOpen,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = if (startInOnboarding) OnboardingRestoreRoute else TodayRoute,
                    modifier = Modifier.padding(padding),
                    enterTransition = { app.kalil.ui.navigation.KalilNavTransitions.enter(reduced) },
                    exitTransition = { app.kalil.ui.navigation.KalilNavTransitions.exit(reduced) },
                    popEnterTransition = { app.kalil.ui.navigation.KalilNavTransitions.enter(reduced) },
                    popExitTransition = { app.kalil.ui.navigation.KalilNavTransitions.exit(reduced) },
                ) {
                    composable<TodayRoute> { todayEntry ->
                        val editRequest by todayEntry.savedStateHandle.getStateFlow<String?>(EDIT_REQUEST, null)
                            .collectAsStateWithLifecycle()
                        ProvideNavScope {
                            androidx.compose.foundation.layout.Column {
                                app.kalil.ui.claudemeal.ClaudeClipboardBanner(onImport = {
                                    navController.openClaudeMeal()
                                })
                                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                                    TodayRoute(
                                        weightRequest = weightRequest,
                                        onOpenCoach = { coachClaude() }, // T355: the coach is Claude, in the Claude app
                                        onOpenStory = { navController.navigate(app.kalil.ui.navigation.StoryDest(it)) },
                                        onAddToDay = {
                                            day,
                                            slot,
                                            ->
                                            navController.navigate(ManualEntryDest(slot = slot?.name, day = day))
                                        },
                                        onOpenSettings = { navController.navigate(SettingsRoute()) },
                                        onOpenRecentlyDeleted = {
                                            navController.navigate(app.kalil.ui.navigation.RecentlyDeletedDest)
                                        },
                                        onOpenMyFoods = { navController.navigate(MyFoodsDest()) },
                                        onOpenSection = { navController.navigate(SettingsRoute(it.name)) },
                                        onOpenProgress = {
                                            navController.navigate(ProgressRoute) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState =
                                                        true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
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
                                        onOpenClaude = {
                                            navController.navigate(ClaudeRoute) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        // A logged meal opens the edit sheet inside Today (T403).
                                        onOpenEntry = { e -> navController.navigate(ReviewDest(e.id)) },
                                        editRequest = editRequest,
                                        onEditRequestHandled = { todayEntry.savedStateHandle[EDIT_REQUEST] = null },
                                    )
                                }
                            }
                        }
                    }
                    composable<AddFoodDest> { entry ->
                        val day = entry.toRoute<AddFoodDest>().day // T408: the sheet's other ways keep the day
                        AddFoodRoute(
                            onBack = { navController.popBackStack() },
                            onLogged = { navController.popBackStack(TodayRoute, inclusive = false) },
                            onMethod = { method, slot ->
                                navController.capture(method, slot, openClaude, pasteFromClaude, day)
                            },
                            onMyFoods = { slot -> navController.navigate(MyFoodsDest(slot = slot?.name)) },
                        )
                    }
                    composable<MyFoodsDest> {
                        app.kalil.ui.library.MyFoodsRoute(
                            onBack = { navController.popBackStack() },
                            onLogged = { navController.popBackStack(TodayRoute, inclusive = false) },
                            onEdit = { id, kind, copy -> navController.navigate(MyFoodEditDest(id, kind.name, copy)) },
                        )
                    }
                    composable<MyFoodEditDest> {
                        app.kalil.ui.library.MyFoodEditRoute(
                            onBack = { navController.popBackStack() },
                            // T413: a food from the label is logged too → Today shows its Undo.
                            onSaved = { logged ->
                                if (logged) {
                                    navController.popBackStack(TodayRoute, inclusive = false)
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
                                onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                                onBack = { navController.popBackStack(TodayRoute, inclusive = false) },
                                // T403: "Enter manually" edits this meal in Today's edit sheet.
                                onManual = {
                                    navController.getBackStackEntry<TodayRoute>().savedStateHandle[EDIT_REQUEST] =
                                        entryId
                                    navController.popBackStack(TodayRoute, inclusive = false)
                                },
                            )
                        }
                    }
                    composable<BarcodeDest> { entry ->
                        val slot = entry.toRoute<BarcodeDest>().slot
                        BarcodeRoute(
                            onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                            onBack = { navController.popBackStack() },
                            // T413 (G30): a miss → the My food form with the barcode only; Save logs it.
                            onCreateFromLabel = { code ->
                                navController.navigate(MyFoodEditDest(barcode = code, slot = slot))
                            },
                        )
                    }
                    composable<ClaudeMealDest> {
                        ProvideNavScope {
                            app.kalil.ui.claudemeal.ClaudeMealRoute(
                                onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                                onBack = {
                                    if (!navController.popBackStack()) navController.navigate(TodayRoute)
                                },
                                onManual = {
                                    navController.navigate(ManualEntryDest()) {
                                        popUpTo<ClaudeMealDest> { inclusive = true }
                                    }
                                },
                                // D4-03: "Open it" edits the meal it was already added as, in Today's sheet.
                                onOpenMeal = { entryId ->
                                    val today = runCatching {
                                        navController.getBackStackEntry<TodayRoute>()
                                    }.getOrNull()
                                    if (today != null) {
                                        today.savedStateHandle[EDIT_REQUEST] = entryId
                                        navController.popBackStack(TodayRoute, inclusive = false)
                                    } else { // opened from a share: Today isn't under it yet
                                        navController.navigate(TodayRoute) {
                                            popUpTo<ClaudeMealDest> { inclusive = true }
                                        }
                                        navController.currentBackStackEntry?.savedStateHandle?.set(
                                            EDIT_REQUEST,
                                            entryId,
                                        )
                                    }
                                },
                            )
                        }
                    }
                    composable<ManualEntryDest> {
                        ProvideNavScope {
                            ManualEntryRoute(
                                onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    composable<DiaryRoute> {
                        // T416: a tapped day opens on Today (SelectedDay), as the Today tab.
                        DiaryRoute(onOpenDay = {
                            navController.navigate(TodayRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        })
                    }
                    composable<ProgressRoute> {
                        ProvideNavScope {
                            ProgressRoute(onOpenStory = {
                                navController.navigate(app.kalil.ui.navigation.StoryDest(it))
                            })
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
                            SetupRoute(onDone = { navController.navigate(OnboardingDayRoute) })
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

/** A new answer always gets a fresh review: one already open is replaced (the newest block wins, T351). */
private fun NavHostController.openClaudeMeal() = navigate(ClaudeMealDest) {
    popUpTo<ClaudeMealDest> { inclusive = true }
}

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
) {
    when (method) {
        CaptureMethod.CLAUDE -> openClaude(slot, day)
        CaptureMethod.PASTE -> pasteFromClaude(slot, day)
        CaptureMethod.MANUAL -> navigate(ManualEntryDest(slot = slot?.name, day = day))
        CaptureMethod.BARCODE -> navigate(BarcodeDest(slot = slot?.name, day = day))
        else -> navigate(AddFoodDest(slot = slot?.name, day = day))
    }
}

/** The backup-folder step hands a folder with a backup back to the restore step (re-audit R-06). */
private const val RESTORE_FOLDER = "restore_folder"

private val ONBOARDING_ROUTES = listOf(
    OnboardingRestoreRoute::class,
    OnboardingFolderRoute::class,
    OnboardingSetupRoute::class,
    OnboardingDayRoute::class,
    OnboardingRemindersRoute::class,
    app.kalil.ui.navigation.OnboardingPhotoRoute::class,
)

/** T403: Review › "Enter manually" asks Today to open its edit sheet for that meal. */
private const val EDIT_REQUEST = "edit_request"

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
