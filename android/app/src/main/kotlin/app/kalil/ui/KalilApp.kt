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
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.BarcodeRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.add.ManualEntryRoute
import app.kalil.ui.add.PhotoCaptureLauncher
import app.kalil.ui.add.PhotoCaptureViewModel
import app.kalil.ui.add.ReviewProposalRoute
import app.kalil.ui.add.TextEntryScreen
import app.kalil.ui.add.rememberPhotoCapture
import app.kalil.ui.claude.ClaudeFeedRoute
import app.kalil.ui.diary.DiaryScreen
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.BarcodeDest
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.CoachDest
import app.kalil.ui.navigation.DiaryRoute
import app.kalil.ui.navigation.ManualEntryDest
import app.kalil.ui.navigation.OnboardingDayRoute
import app.kalil.ui.navigation.OnboardingFolderRoute
import app.kalil.ui.navigation.OnboardingRemindersRoute
import app.kalil.ui.navigation.OnboardingRestoreRoute
import app.kalil.ui.navigation.OnboardingSetupRoute
import app.kalil.ui.navigation.ProgressRoute
import app.kalil.ui.navigation.ProvideNavScope
import app.kalil.ui.navigation.ReviewDest
import app.kalil.ui.navigation.SettingsRoute
import app.kalil.ui.navigation.TextEntryDest
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.onboarding.BackupFolderRoute
import app.kalil.ui.onboarding.RemindersStepRoute
import app.kalil.ui.onboarding.RestoreRoute
import app.kalil.ui.onboarding.SetupRoute
import app.kalil.ui.progress.ProgressRoute
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.today.TodayRoute

@Composable
fun KalilApp(
    startInOnboarding: Boolean = false,
    navController: NavHostController = rememberNavController(),
    /** Incremented when a Claude notification was tapped → show the feed. */
    openFeedRequest: Int = 0,
    /** "📷 Snap" from a meal reminder: (request counter, meal) → camera for that meal. */
    snapRequest: Pair<Int, MealSlot?> = 0 to null,
    weightRequest: Int = 0,
    /** A notification asked for a Settings section (counter, section). */
    settingsRequest: Pair<Int, app.kalil.ui.navigation.SettingsSection?> = 0 to null,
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
    val claudeVisible by hiltViewModel<app.kalil.ui.settings.PhotoReadyViewModel>().claudeConnected
        .collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { destination?.hasRoute(it.route::class) == true }

    val capture: PhotoCaptureViewModel = hiltViewModel()
    val appSnackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    // 003 U-D-19: a photo that couldn't be saved is said out loud, with "Try again" (the slot it was for).
    var photoRetry by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Pair<Int, MealSlot?>?>(null)
    }
    val camera = rememberPhotoCapture(
        onEntry = { id -> navController.navigate(ReviewDest(id)) { popUpTo(TodayRoute) } },
        viewModel = capture,
        onFailed = { slot -> photoRetry = ((photoRetry?.first ?: 0) + 1) to slot },
    )
    val photoFailed = stringResource(app.kalil.R.string.photo_save_failed)
    val tryAgain = stringResource(app.kalil.R.string.action_try_again)
    androidx.compose.runtime.LaunchedEffect(photoRetry) {
        val (_, slot) = photoRetry ?: return@LaunchedEffect
        val r = appSnackbar.showSnackbar(photoFailed, tryAgain, withDismissAction = true)
        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) camera.launch(slot)
    }
    // US-E4: no key yet → offer the 2-minute setup or logging without a photo, never a stuck spinner.
    val photoReady: app.kalil.ui.settings.PhotoReadyViewModel = hiltViewModel()
    val ready by photoReady.ready.collectAsStateWithLifecycle()
    var photoSetupFor by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val guardedCamera = androidx.compose.runtime.remember(camera, ready) {
        PhotoCaptureLauncher { slot -> if (ready == true) camera.launch(slot) else photoSetupFor = slot?.name ?: "" }
    }
    photoSetupFor?.let { slot ->
        app.kalil.ui.settings.PhotoSetupDialog(
            onSetup = {
                photoSetupFor = null
                navController.navigate(SettingsRoute(app.kalil.ui.navigation.SettingsSection.PHOTO_AI.name))
            },
            onWithoutPhoto = {
                photoSetupFor = null
                navController.navigate(ManualEntryDest(slot = slot.ifEmpty { null }))
            },
            onDismiss = { photoSetupFor = null },
        )
    }
    // A "Snap" notification on a cold start waits until we know whether the key is there (review M10).
    androidx.compose.runtime.LaunchedEffect(snapRequest.first, ready != null, inOnboarding) {
        if (snapRequest.first > 0 && !inOnboarding && ready != null) guardedCamera.launch(snapRequest.second)
    }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(appSnackbar) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    // 003 FR-E10: the Claude tab appears once Claude is connected (hidden until set up).
                    // 003: Claude once connected (FR-E10); no unfinished Diary tab — Today's ‹ day › (T318).
                    val tabs = TopLevelDestination.entries.filter {
                        it != TopLevelDestination.DIARY && (it != TopLevelDestination.CLAUDE || claudeVisible)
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
            androidx.compose.runtime.mutableStateOf(app.kalil.ui.onboarding.OnboardingPath.FRESH)
        }
        androidx.compose.animation.SharedTransitionLayout {
            androidx.compose.runtime.CompositionLocalProvider(
                app.kalil.ui.navigation.LocalSharedTransitionScope provides this,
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
                    composable<TodayRoute> {
                        ProvideNavScope {
                            TodayRoute(
                                weightRequest = weightRequest,
                                onOpenCoach = { navController.navigate(CoachDest) },
                                onOpenStory = { navController.navigate(app.kalil.ui.navigation.StoryDest(it)) },
                                onAddToDay = {
                                    day,
                                    slot,
                                    ->
                                    navController.navigate(ManualEntryDest(slot = slot?.name, day = day))
                                },
                                onOpenSettings = { navController.navigate(SettingsRoute()) },
                                onOpenSection = { navController.navigate(SettingsRoute(it.name)) },
                                onOpenProgress = {
                                    navController.navigate(ProgressRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onCapture = { method, slot ->
                                    navController.capture(method, slot, guardedCamera, ready == true) {
                                        photoSetupFor = slot?.name ?: ""
                                    }
                                },
                                onOpenEntry = { e ->
                                    navController.navigate(
                                        if (e.needsReview) ReviewDest(e.id) else ManualEntryDest(entryId = e.id),
                                    )
                                },
                            )
                        }
                    }
                    composable<AddFoodDest> {
                        AddFoodRoute(
                            onBack = { navController.popBackStack() },
                            onLogged = { navController.popBackStack(TodayRoute, inclusive = false) },
                            onMethod = { method, slot ->
                                navController.capture(
                                    method,
                                    slot,
                                    guardedCamera,
                                    ready == true,
                                ) {
                                    photoSetupFor = slot?.name ?: ""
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
                                onManual = { navController.navigate(ManualEntryDest(entryId = entryId)) },
                            )
                        }
                    }
                    composable<BarcodeDest> {
                        BarcodeRoute(onDone = {
                            navController.popBackStack(TodayRoute, inclusive = false)
                        }, onBack = { navController.popBackStack() })
                    }
                    composable<TextEntryDest> { entry ->
                        val slot = entry.toRoute<TextEntryDest>().slot?.let { s ->
                            MealSlot.entries.firstOrNull { it.name == s }
                        }
                        TextEntryScreen(slot, onBack = { navController.popBackStack() }) { text, chosen ->
                            capture.text(text, chosen) { id ->
                                navController.navigate(ReviewDest(id)) { popUpTo(TodayRoute) }
                            }
                        }
                    }
                    composable<ManualEntryDest> { entry ->
                        ProvideNavScope {
                            ManualEntryRoute(
                                onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                                onBack = { navController.popBackStack() },
                                sharedKey = entry.toRoute<ManualEntryDest>().entryId?.let {
                                    app.kalil.ui.navigation.SharedKeys.entry(it)
                                },
                            )
                        }
                    }
                    composable<DiaryRoute> { DiaryScreen() }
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
                            onOpenCoach = { navController.navigate(CoachDest) },
                            onSetUp = {
                                navController.navigate(
                                    SettingsRoute(app.kalil.ui.navigation.SettingsSection.CLAUDE.name),
                                )
                            },
                        )
                    }
                    composable<CoachDest> {
                        app.kalil.ui.coach.CoachRoute(
                            onBack = { navController.popBackStack() },
                            onSetUp = {
                                navController.navigate(
                                    SettingsRoute(app.kalil.ui.navigation.SettingsSection.PHOTO_AI.name),
                                )
                            },
                        )
                    }
                    composable<SettingsRoute> { entry ->
                        val section = entry.toRoute<SettingsRoute>().section
                            ?.let { s -> app.kalil.ui.navigation.SettingsSection.entries.firstOrNull { it.name == s } }
                        SettingsScreen(onBack = { navController.popBackStack() }, section = section)
                    }
                    composable<OnboardingRestoreRoute> { entry ->
                        val folderToRestore by entry.savedStateHandle.getStateFlow<String?>(RESTORE_FOLDER, null)
                            .collectAsStateWithLifecycle()
                        app.kalil.ui.onboarding.OnboardingFrame(app.kalil.ui.onboarding.OnboardingStep.WELCOME, path) {
                            RestoreRoute(
                                folderToRestore = folderToRestore,
                                onFolderTaken = { entry.savedStateHandle[RESTORE_FOLDER] = null },
                                onDone = {
                                    path = app.kalil.ui.onboarding.OnboardingPath.RESTORED
                                    navController.navigate(OnboardingRemindersRoute)
                                },
                                onStartFresh = {
                                    path = app.kalil.ui.onboarding.OnboardingPath.FRESH
                                    navController.navigate(OnboardingFolderRoute)
                                },
                            )
                        }
                    }
                    composable<OnboardingFolderRoute> {
                        app.kalil.ui.onboarding.OnboardingFrame(app.kalil.ui.onboarding.OnboardingStep.FOLDER, path) {
                            BackupFolderRoute(
                                onContinue = { navController.navigate(OnboardingSetupRoute) },
                                onAlreadySetUp = {
                                    path = app.kalil.ui.onboarding.OnboardingPath.EXISTING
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
                        app.kalil.ui.onboarding.OnboardingFrame(app.kalil.ui.onboarding.OnboardingStep.PROFILE, path) {
                            SetupRoute(onDone = { navController.navigate(OnboardingDayRoute) })
                        }
                    }
                    composable<OnboardingDayRoute> {
                        app.kalil.ui.onboarding.OnboardingFrame(app.kalil.ui.onboarding.OnboardingStep.DAY, path) {
                            app.kalil.ui.onboarding.DaySetupRoute(onDone = {
                                navController.navigate(OnboardingRemindersRoute)
                            })
                        }
                    }
                    composable<OnboardingRemindersRoute> {
                        app.kalil.ui.onboarding.OnboardingFrame(
                            app.kalil.ui.onboarding.OnboardingStep.REMINDERS,
                            path,
                        ) {
                            RemindersStepRoute(onDone = {
                                navController.navigate(app.kalil.ui.navigation.OnboardingPhotoRoute)
                            })
                        }
                    }
                    composable<app.kalil.ui.navigation.OnboardingPhotoRoute> {
                        app.kalil.ui.onboarding.OnboardingFrame(app.kalil.ui.onboarding.OnboardingStep.PHOTO, path) {
                            app.kalil.ui.settings.PhotoKeyStepRoute(onDone = { navController.enterMain() })
                        }
                    }
                }
            }
        }
    }
}

/** Leaves onboarding for Today, clearing the onboarding back stack. */
private fun NavHostController.enterMain() = navigate(TodayRoute) {
    popUpTo(graph.id) { inclusive = true }
}

/** Where each logging method goes. */
private fun NavHostController.capture(
    method: CaptureMethod,
    slot: MealSlot?,
    camera: PhotoCaptureLauncher,
    aiReady: Boolean = true,
    needsSetup: () -> Unit = {},
) {
    when (method) {
        CaptureMethod.CAMERA -> camera.launch(slot)
        // "Write what you ate" needs recognition too (review H2): offer the setup or manual entry first.
        CaptureMethod.TEXT -> if (aiReady) navigate(TextEntryDest(slot = slot?.name)) else needsSetup()
        CaptureMethod.MANUAL -> navigate(ManualEntryDest(slot = slot?.name))
        CaptureMethod.BARCODE -> navigate(BarcodeDest(slot = slot?.name))
        else -> navigate(AddFoodDest(slot = slot?.name))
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
