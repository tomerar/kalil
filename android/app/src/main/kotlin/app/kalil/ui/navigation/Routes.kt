package app.kalil.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.graphics.vector.ImageVector
import app.kalil.R
import kotlinx.serialization.Serializable

/** Type-safe routes (Navigation Compose). Information architecture: ux-flows §1. */
@Serializable data object TodayRoute

@Serializable data object DiaryRoute

@Serializable data object ProgressRoute

@Serializable data object ClaudeRoute

@Serializable data object SettingsRoute

/** Coach chat (T089), opened from the Claude tab. */
@Serializable data object CoachDest

/** Onboarding (ux-flows §9): restore first, then backup folder, then setup steps. */
@Serializable data object OnboardingRestoreRoute

@Serializable data object OnboardingFolderRoute

@Serializable data object OnboardingSetupRoute

/** Notifications + battery (T065/T066), last onboarding step. */
@Serializable data object OnboardingDayRoute

@Serializable data object OnboardingRemindersRoute

/** Add Food hub; [slot] = MealSlot name or null for automatic. */
@Serializable data class AddFoodDest(val slot: String? = null)

/** Review an AI-analysed (or pending) entry. */
@Serializable data class ReviewDest(val entryId: String)

/** 002 T235: one stored Weekly Story. */
@Serializable data class StoryDest(val id: String)

/** Barcode scan + lookup. */
@Serializable data class BarcodeDest(val slot: String? = null)

/** Describe a meal in words. */
@Serializable data class TextEntryDest(val slot: String? = null)

/** Manual entry (new) or edit ([entryId] set). */
@Serializable data class ManualEntryDest(val entryId: String? = null, val slot: String? = null)

/** The 4 bottom-navigation destinations, in ux-flows §1 order. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val label: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    TODAY(TodayRoute, R.string.nav_today, Icons.Rounded.Home, Icons.Outlined.Home),
    DIARY(DiaryRoute, R.string.nav_diary, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    PROGRESS(
        ProgressRoute,
        R.string.nav_progress,
        Icons.AutoMirrored.Rounded.ShowChart,
        Icons.AutoMirrored.Outlined.ShowChart,
    ),
    CLAUDE(ClaudeRoute, R.string.nav_claude, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
}
