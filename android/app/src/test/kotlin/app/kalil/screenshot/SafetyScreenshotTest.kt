package app.kalil.screenshot

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.onboarding.GoalLinks
import app.kalil.ui.onboarding.SetupScreen
import app.kalil.ui.onboarding.SetupUiState
import app.kalil.ui.safety.SafetyActions
import app.kalil.ui.safety.SafetyCard
import app.kalil.ui.safety.SafetyCheckScreen
import app.kalil.ui.safety.SafetySamples
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 013 T647 (FR-C03, A-15, A-32, A-36): the safety check's three screens, the one-time home card and Settings ›
 * „היעד שלי“ with its „בדיקת בטיחות“ button — light/dark × en/he × 100/200 %. No bubble anywhere here.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SafetyScreenshotTest {
    @Test
    fun question() = captureMatrix("safety_question") { SafetyCheckScreen(SafetySamples.question, SafetyActions()) }

    @Test
    fun offers() = captureMatrix("safety_offers") { SafetyCheckScreen(SafetySamples.result, SafetyActions()) }

    @Test
    fun applied() = captureMatrix("safety_applied") { SafetyCheckScreen(SafetySamples.applied, SafetyActions()) }

    @Test
    fun homeCard() = captureMatrix("home_safety_card") {
        TodayScreen(
            TodaySamples.lunchtime,
            {},
            movement = MovementSamples.week,
            safetyCard = { SafetyCard(onOpen = {}, onDismiss = {}) },
        )
    }

    @Test
    fun goalEditing() = captureMatrix("settings_goal_safety") {
        SetupScreen(
            SetupUiState(
                step = 1,
                editing = true,
                birthYear = "1988",
                heightCm = "178",
                weightKg = "92",
                goalWeightKg = "80",
                maxPace = 0.92,
                floorKcal = 1850,
                weeksToGoal = 24,
                goalDate = java.time.LocalDate.of(2027, 4, 24),
                preview = app.kalil.core.target.TargetResult(1848, 2540, 550, 1990, app.kalil.core.target.Limit.PACE),
            ),
            GoalLinks(onHowCalculated = {}, onSafetyCheck = {}), // 013 A-15: both text buttons (T648 wired the first)
        ) {}
    }
}
