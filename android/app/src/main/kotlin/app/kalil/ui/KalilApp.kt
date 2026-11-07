package app.kalil.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.kalil.ui.add.AddFoodRoute
import app.kalil.ui.add.CaptureMethod
import app.kalil.ui.add.ManualEntryRoute
import app.kalil.ui.claude.ClaudeFeedScreen
import app.kalil.ui.diary.DiaryScreen
import app.kalil.ui.navigation.AddFoodDest
import app.kalil.ui.navigation.ClaudeRoute
import app.kalil.ui.navigation.DiaryRoute
import app.kalil.ui.navigation.ManualEntryDest
import app.kalil.ui.navigation.OnboardingFolderRoute
import app.kalil.ui.navigation.OnboardingRestoreRoute
import app.kalil.ui.navigation.OnboardingSetupRoute
import app.kalil.ui.navigation.ProgressRoute
import app.kalil.ui.navigation.SettingsRoute
import app.kalil.ui.navigation.TodayRoute
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.onboarding.BackupFolderRoute
import app.kalil.ui.onboarding.RestoreRoute
import app.kalil.ui.onboarding.SetupRoute
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.settings.SettingsScreen
import app.kalil.ui.today.TodayRoute

@Composable
fun KalilApp(
    startInOnboarding: Boolean = false,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { destination?.hasRoute(it.route::class) == true }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { top ->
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
        NavHost(
            navController = navController,
            startDestination = if (startInOnboarding) OnboardingRestoreRoute else TodayRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<TodayRoute> {
                TodayRoute(
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onCapture = { method, slot -> navController.capture(method, slot) },
                    onOpenEntry = { navController.navigate(ManualEntryDest(entryId = it)) },
                )
            }
            composable<AddFoodDest> {
                AddFoodRoute(
                    onBack = { navController.popBackStack() },
                    onLogged = { navController.popBackStack(TodayRoute, inclusive = false) },
                    onMethod = { method, slot -> navController.capture(method, slot) },
                )
            }
            composable<ManualEntryDest> {
                ManualEntryRoute(
                    onDone = { navController.popBackStack(TodayRoute, inclusive = false) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<DiaryRoute> { DiaryScreen() }
            composable<ProgressRoute> { ProgressScreen() }
            composable<ClaudeRoute> { ClaudeFeedScreen() }
            composable<SettingsRoute> { SettingsScreen(onBack = { navController.popBackStack() }) }
            composable<OnboardingRestoreRoute> {
                RestoreRoute(
                    onDone = { navController.enterMain() },
                    onStartFresh = { navController.navigate(OnboardingFolderRoute) },
                )
            }
            composable<OnboardingFolderRoute> {
                BackupFolderRoute(
                    onContinue = { navController.navigate(OnboardingSetupRoute) },
                    onAlreadySetUp = { navController.enterMain() },
                )
            }
            composable<OnboardingSetupRoute> { SetupRoute(onDone = { navController.enterMain() }) }
        }
    }
}

/** Leaves onboarding for Today, clearing the onboarding back stack. */
private fun NavHostController.enterMain() = navigate(TodayRoute) {
    popUpTo(graph.id) { inclusive = true }
}

/** Where each logging method goes. Photo, text and barcode flows join in T040–T045. */
private fun NavHostController.capture(method: CaptureMethod, slot: app.kalil.core.model.MealSlot?) {
    when (method) {
        CaptureMethod.MANUAL -> navigate(ManualEntryDest(slot = slot?.name))
        else -> navigate(AddFoodDest(slot = slot?.name))
    }
}
