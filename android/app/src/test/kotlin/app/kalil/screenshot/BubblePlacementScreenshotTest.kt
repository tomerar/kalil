package app.kalil.screenshot

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.layout.LifeMode
import app.kalil.ui.claudemeal.ClaudeFoodStepContent
import app.kalil.ui.onboarding.DaySetupScreen
import app.kalil.ui.onboarding.DaySetupUiState
import app.kalil.ui.progress.ProgressSamples
import app.kalil.ui.progress.ProgressScreen
import app.kalil.ui.progress.ProgressTab
import app.kalil.ui.settings.SettingsPlace
import app.kalil.ui.settings.SettingsTopBar
import app.kalil.ui.settings.placeBubble
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 013 T645 (FR-B05, placement-map.md): the placed screens that had no golden — onboarding's Day and Photo steps and
 * Today's calm hero across the whole matrix; the empty states, sheets, recovery and Settings place titles light/dark
 * × en/he at 100 % (the SC-B3 test walks all of them at 200 % too). Screens that already had goldens (Welcome, Water,
 * Movement, the Claude problem, the photo sheet, corrupt data, the empty feed) were re-recorded where they are.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class BubblePlacementScreenshotTest {
    private val normal = MATRIX.filter { it.fontScale == 1f }

    @Test
    fun `A-4 onboarding Your day - MORNING`() = captureMatrix("onboarding_day") {
        DaySetupScreen(DaySetupUiState(), {}, {}, { _, _, _ -> }, {}, {}, {}, bubble = true)
    }

    @Test
    fun `A-4 onboarding last step - NICE_JOB`() = captureMatrix("onboarding_photo") { ClaudeFoodStepContent({}, {}) }

    @Test
    fun `A-21 Today in Sick - the calm hero's SICK_DAY`() = captureMatrix("today_sick") {
        TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.SICK), {})
    }

    @Test
    fun `A-21 Today in Break - BREAK`() = captureMatrix("today_break", normal) {
        TodayScreen(TodaySamples.lunchtime.copy(lifeMode = LifeMode.BREAK), {})
    }

    @Test
    fun `A-3 E6 Weight with no weigh-ins - WEIGHT`() = captureMatrix("area_weight_empty", normal) {
        app.kalil.ui.areas.WeightAreaScreen(
            ProgressSamples.sample.copy(trend = emptyList(), latestTrendKg = null),
            emptyList(),
            onBack = {},
            onOpenChanges = {},
            onWeigh = {},
            onEdit = { _, _ -> },
            onDelete = {},
        )
    }

    @Test
    fun `A-3 E2 Progress with no weights - PROGRESS`() = captureMatrix("progress_empty", normal) {
        ProgressScreen(ProgressSamples.sample.copy(trend = emptyList(), loading = false), {}, {})
    }

    @Test
    fun `A-3 E3 Progress insights in the first week - PROGRESS`() = captureMatrix("progress_insights_empty", normal) {
        ProgressScreen(ProgressSamples.sample, {}, {}, initialTab = ProgressTab.INSIGHTS)
    }

    @Test
    fun `A-3 E7 a Food day with nothing logged - FOOD`() = captureMatrix("food_empty_day", normal) {
        app.kalil.ui.food.FoodDayScreen(TodaySamples.emptyDay)
    }

    @Test
    fun `A-3 A-20 Settings place titles - BACKUP, FASTING, WATCH`() = captureMatrix("settings_place_titles", normal) {
        Column {
            listOf(
                SettingsPlace.BACKUP to "Backup",
                SettingsPlace.MY_DAY to "My day",
                SettingsPlace.WORKOUTS to "Workouts",
                SettingsPlace.GOAL to "My goal",
            ).forEach { (place, title) -> SettingsTopBar(title, {}, placeBubble(place)) }
        }
    }

    @Test
    fun `A-16 close-day sheet, all logged - CLOSED`() = captureMatrix("close_day_all_logged", normal) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            app.kalil.ui.closeday.CloseDayContent(
                app.kalil.day.CloseDayData(
                    day = "2026-11-07",
                    today = true,
                    yesterday = false,
                    reading = app.kalil.core.day.DayReading(
                        app.kalil.core.day.DayKind.OPEN,
                        null,
                        emptyList(),
                        emptySet(),
                        emptyList(),
                    ),
                    open = emptyList(),
                    pending = emptyList(),
                    hasEntries = true,
                    windowSlots = setOf(app.kalil.core.model.MealSlot.LUNCH),
                ),
                confirmFasted = false,
                actions = app.kalil.ui.closeday.CloseDayActions(),
            )
        }
    }

    @Test
    fun `A-17 craving wait with the coach row - CRAVING`() = captureMatrix("craving_wait", normal) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            app.kalil.ui.today.SnackContent(
                remainingKcal = 420,
                snacks = emptyList(),
                onLog = {},
                onWater = {},
                onLogOther = {},
                onDismiss = {},
                waitEndsAt = Long.MAX_VALUE / 2, // a wait far ahead: the countdown shows its full 10:00
                onAskCoach = {},
            )
        }
    }

    @Test
    fun `row 48 corrupt data after a failed restore - OOPS`() = captureMatrix("corrupt_restore_failed", normal) {
        app.kalil.ui.corrupt.CorruptDataScreen(
            app.kalil.ui.corrupt.CorruptUiState(canRestore = true, canShare = true, restoreFailed = true),
            onEvent = {},
        )
    }

    @Test
    fun `A-18 E1 the Claude feed, connected and empty - THINKING`() = captureMatrix(
        "claude_feed_empty_synced",
        normal,
    ) {
        app.kalil.ui.claude.ClaudeFeedScreen(
            app.kalil.ui.claude.ClaudeFeedUiState(nextRun = "15:00", syncConfigured = true),
            app.kalil.ui.claude.FeedActions(),
        )
    }

    @Test
    fun `row 49 newer data - SAFE`() = captureMatrix("newer_data", normal) { app.kalil.ui.NewerDataScreen() }
}
