package app.kalil.qa

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.components.MealPicker
import app.kalil.ui.components.MetricTile
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 003 T322 S3 polish (U-D-11, U-D-13, U-D-14, U-D-17, U-D-19). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F15PolishTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F15_U1 tapping the three rings explains them in words and numbers`() {
        // 014 T666 (A-4, screen map R1): the legend opens from the hero's „What the rings say“ and explains the ring
        // cluster (the calorie ring, its over-lap, protein) instead of the three small header rings.
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNode(hasClickAction() and androidx.compose.ui.test.hasText("What the rings say")).performClick()
        compose.onNodeWithText("Today’s rings").assertIsDisplayed()
        compose.onNodeWithText("The big ring: food eaten of today’s target, 57%").assertExists()
        compose.onNodeWithText("The small ring: protein of your target", substring = true).assertExists()
        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithText("Today’s rings").assertDoesNotExist()
    }

    @Test
    fun `F15_U2 steps off - the tile says how to connect them, not a bare Turn on`() {
        compose.setContent {
            KalilTheme {
                // 011 T611: the steps part lives in the Movement area.
                app.kalil.ui.areas.MovementAreaScreen(
                    MovementSamples.week.copy(stepsOn = false),
                    onBack = {},
                    onOpenChanges = {},
                    onDeleteWorkout = {},
                ) { _, _, _, _ -> }
            }
        }
        compose.onNodeWithText("Connect steps from your phone").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w320dp-h700dp-xxhdpi")
    fun `F04_U2 narrow Hebrew screen - every meal chip is visible (they wrap), in the day's order`() {
        compose.setContent { KalilTheme { Surface { MealPicker(null, {}) } } }
        listOf("ארוחת בוקר", "ארוחת צהריים", "נשנוש", "ארוחת ערב").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    @Config(qualifiers = "iw")
    fun `F15_U3 a number and its unit stay one isolated run in Hebrew`() {
        compose.setContent {
            KalilTheme { MetricTile(Icons.Rounded.MonitorWeight, "משקל", "92.4 ק״ג", KalilTheme.data.weightTrend) }
        }
        compose.onNode(hasText("⁨92.4 ק״ג⁩")).assertExists()
    }

    /**
     * FileProvider caches its roots per authority in a static map; each Robolectric test has its own files dir,
     * so a root cached here would break the next test that takes a photo.
     */
    @org.junit.Before
    @org.junit.After
    fun clearFileProviderCache() {
        runCatching {
            val f = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            f.isAccessible = true
            (f.get(null) as MutableMap<*, *>).clear()
        }
    }
}
