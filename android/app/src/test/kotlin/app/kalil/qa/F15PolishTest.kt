package app.kalil.qa

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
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
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.model.MealSlot
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.add.PhotoCaptureLauncher
import app.kalil.ui.add.SlotChips
import app.kalil.ui.add.rememberPhotoCapture
import app.kalil.ui.components.MetricTile
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 003 T322 S3 polish (U-D-11, U-D-13, U-D-14, U-D-17, U-D-19). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F15PolishTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val photos by lazy { app.kalil.food.PhotoStore(ctx, t.dayClock) }
    private val analysis by lazy {
        app.kalil.food.AnalysisService(
            ctx,
            food,
            photos,
            app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock),
            ai,
            app.kalil.core.ai.AiRateLimiter(),
            t.db.profileDao(),
            t.dayClock,
        )
    }

    @Test
    fun `F15_U1 tapping the three rings explains them in words and numbers`() {
        compose.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        compose.onNode(
            hasClickAction() and androidx.compose.ui.test.hasContentDescription("Daily rings", substring = true),
        )
            .performClick()
        compose.onNodeWithText("Today's three rings").assertIsDisplayed()
        compose.onNodeWithText("Water: 50%").assertExists()
        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithText("Today's three rings").assertDoesNotExist()
    }

    @Test
    fun `F15_U2 steps off - the tile says how to connect them, not a bare Turn on`() {
        compose.setContent {
            KalilTheme {
                TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week.copy(stepsOn = false))
            }
        }
        compose.onNodeWithText("Connect steps from your phone").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "iw-w320dp-h700dp-xxhdpi")
    fun `F04_U2 narrow Hebrew screen - every meal chip is visible (they wrap), in the day's order`() {
        compose.setContent { KalilTheme { Surface { SlotChips(null, {}) } } }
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

    @Test
    fun `F05_U1 the camera said saved but there is no photo - he is told, with a retry`() {
        var failedFor: MealSlot? = null
        var failures = 0
        lateinit var launcher: PhotoCaptureLauncher
        // The camera app "succeeds" without writing the file (seen on some phones).
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                dispatchResult(requestCode, true)
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        val vm = app.kalil.ui.add.PhotoCaptureViewModel(photos, analysis)
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                launcher = rememberPhotoCapture(
                    onEntry = {},
                    viewModel = vm,
                    onFailed = {
                        failures++
                        failedFor = it
                    },
                )
            }
        }
        compose.runOnIdle { launcher.launch(MealSlot.LUNCH) }
        compose.waitForIdle()
        assertThat(failures).isEqualTo(1)
        assertThat(failedFor).isEqualTo(MealSlot.LUNCH)
    }
}
