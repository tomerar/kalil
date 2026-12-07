package app.kalil.ui

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 013 T644 (FR-B03, A-14): the splash is the platform's (ink, the adaptive bubble icon; no splash library) and the
 * blink is one Compose overlay: launcher cold start only, never in onboarding or under reduce-motion, ≤ 500 ms,
 * frame #1 → closed eyes → frame #1, and it never takes a touch.
 */
@RunWith(AndroidJUnit4::class)
class T644ColdStartBlinkTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `A-14 only the launcher's own start blinks - never a notification, shortcut, widget, share or link`() {
        val launcher = setOf(Intent.CATEGORY_LAUNCHER)
        assertThat(ColdStartBlink.isLauncherColdStart(Intent.ACTION_MAIN, launcher)).isTrue()
        assertThat(ColdStartBlink.isLauncherColdStart(null, null)).isFalse() // a notification's tap intent
        assertThat(ColdStartBlink.isLauncherColdStart(Intent.ACTION_MAIN, null)).isFalse()
        assertThat(ColdStartBlink.isLauncherColdStart(Intent.ACTION_SEND, null)).isFalse()
        assertThat(ColdStartBlink.isLauncherColdStart(app.kalil.ui.closeday.SnapShortcut.ACTION, null)).isFalse()
        assertThat(ColdStartBlink.isLauncherColdStart(app.kalil.widget.ACTION_LOG_WEIGHT, null)).isFalse()
        assertThat(ColdStartBlink.isLauncherColdStart(Intent.ACTION_VIEW, setOf(Intent.CATEGORY_BROWSABLE))).isFalse()
    }

    @Test
    fun `F71_I1 A-14 once per process, never in onboarding, never under reduce-motion`() {
        ColdStartBlink.resetForTest()
        assertThat(ColdStartBlink.claim()).isTrue()
        assertThat(ColdStartBlink.claim()).isFalse() // a second launcher start while the process lives: warm
        ColdStartBlink.resetForTest()
        assertThat(ColdStartBlink.shows(onboarding = false, reduceMotion = false)).isTrue()
        assertThat(ColdStartBlink.shows(onboarding = true, reduceMotion = false)).isFalse()
        assertThat(ColdStartBlink.shows(onboarding = false, reduceMotion = true)).isFalse()
    }

    @Test
    fun `F71_G4 FR-B03 frame 1, 120 ms closed eyes, frame 1, gone within 500 ms - touches reach the app`() {
        compose.mainClock.autoAdvance = false
        var taps = 0
        var done = false
        compose.setContent {
            KalilTheme {
                var blinking by remember { mutableStateOf(true) }
                Box(Modifier.fillMaxSize()) {
                    Button(onClick = { taps++ }) { Text("Under") }
                    if (blinking) {
                        ColdStartBlinkOverlay(onDone = {
                            blinking = false
                            done = true
                        })
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(ColdStartBlink.TAG_OPEN).assertExists()
        compose.onNodeWithText("Under").performClick() // the overlay has no pointer input: the tap goes through
        assertThat(taps).isEqualTo(1)
        compose.mainClock.advanceTimeBy(ColdStartBlink.FRAME_MS + 16L)
        compose.onNodeWithTag(ColdStartBlink.TAG_CLOSED).assertExists()
        compose.onNodeWithTag(ColdStartBlink.TAG_OPEN).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(ColdStartBlink.FRAME_MS.toLong())
        compose.onNodeWithTag(ColdStartBlink.TAG_OPEN).assertExists()
        compose.onNodeWithText("Under").performClick()
        assertThat(taps).isEqualTo(2)
        assertThat(ColdStartBlink.TOTAL_MS).isAtMost(500)
        compose.mainClock.advanceTimeBy(500L - 2 * ColdStartBlink.FRAME_MS - 16L)
        compose.waitForIdle()
        assertThat(done).isTrue()
        compose.onNodeWithTag(ColdStartBlink.TAG_OPEN).assertDoesNotExist()
        compose.onNodeWithTag(ColdStartBlink.TAG_CLOSED).assertDoesNotExist()
    }

    @Test
    fun `F71_G3 A-14 the Android 12+ splash takes the brand ink and needs no splash library`() {
        val v31 = File("src/main/res/values-v31/themes.xml").readText()
        assertThat(v31).contains("""<item name="android:windowSplashScreenBackground">@color/kalil_splash_background""")
        assertThat(v31).doesNotContain("windowSplashScreenAnimatedIcon") // the adaptive bubble icon is the splash icon
        assertThat(File("src/main/res/values/colors.xml").readText())
            .contains("""<color name="kalil_splash_background">#0F3B30</color>""")
        val build = File("build.gradle.kts").readText() + File("../gradle/libs.versions.toml").readText()
        assertThat(build).doesNotContain("core-splashscreen")
        // API 29–30 keep the plain window background (values/themes.xml has no splash attribute).
        assertThat(File("src/main/res/values/themes.xml").readText()).doesNotContain("SplashScreen")
    }
}
