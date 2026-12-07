package app.kalil.ui

import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.about.AboutPage
import app.kalil.ui.about.AboutScreen
import app.kalil.ui.about.CalcExplain
import app.kalil.ui.components.SecureWindow
import app.kalil.ui.components.SystemBarIcons
import app.kalil.ui.corrupt.CorruptDataScreen
import app.kalil.ui.corrupt.CorruptUiState
import app.kalil.ui.more.MoreScreen
import app.kalil.ui.more.MoreUi
import app.kalil.ui.onboarding.SetupScreen
import app.kalil.ui.onboarding.SetupUiState
import app.kalil.ui.safety.SAFETY_TAG
import app.kalil.ui.safety.SafetyActions
import app.kalil.ui.safety.SafetyCheckScreen
import app.kalil.ui.safety.SafetyUiState
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 013 T651 — the fresh review's edge-to-edge findings, run with real (non-zero) system-bar and keyboard insets, which
 * the Roborazzi goldens never have:
 * - R-3 (BUG-119): the NavHost frame consumes the root Scaffold's padding, so a screen with its own top bar (About,
 *   the safety check from Settings, More) moves down by the status bar once — not twice — and ends at the frame.
 * - R-4 (BUG-120): the recovery screens sit inside the system bars.
 * - R-10 (BUG-121): the setup form's last control scrolls clear of the keyboard.
 * - R-9 (BUG-122) and R-12 (BUG-123): the safety check's secure window, and bar icons that follow the app's theme.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EdgeToEdgeInsetsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var view: View? = null
    private val density get() = compose.density.density

    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent {
            view = LocalView.current
            KalilTheme { content() }
        }
        compose.waitForIdle()
    }

    /** Status bar 40 dp, navigation bar 48 dp, and the keyboard [imeDp] (0 = closed). */
    private fun bars(imeDp: Int = 0) {
        fun px(dp: Int) = (dp * density).toInt()
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px(STATUS_DP), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px(NAV_DP)))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(imeDp)))
            .setVisible(WindowInsetsCompat.Type.ime(), imeDp > 0)
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(checkNotNull(view), insets) }
        compose.waitForIdle()
    }

    /** The app's frame: the root Scaffold (no top bar, as in KalilApp) and the NavHost's modifier. */
    @Composable
    private fun InApp(content: @Composable () -> Unit) {
        Scaffold { padding -> Box(Modifier.navHostFrame(padding).fillMaxSize()) { content() } }
    }

    private fun SemanticsNodeInteraction.dp(): Rect = getBoundsInRoot().let {
        Rect(it.left.value, it.top.value, it.right.value, it.bottom.value)
    }

    private fun rootHeight() = compose.onRoot().dp().bottom

    /** [node]'s top moves down by exactly one status bar when the bars appear (twice = the R-3 doubling). */
    private fun assertOneStatusBar(what: String, node: () -> SemanticsNodeInteraction) {
        val before = node().dp().top
        bars()
        val moved = node().dp().top - before
        assertWithMessage("$what: moved by the status bar once").that(moved).isWithin(1f).of(STATUS_DP.toFloat())
    }

    @Test
    fun `BUG-119 R-3 About - the top bar moves by one status bar, the list reaches the navigation bar`() {
        show { InApp { AboutScreen(AboutPage.CALC, CalcExplain.example()) } }
        assertOneStatusBar("About") { compose.onNodeWithContentDescription("Back") }
        val list = compose.onNodeWithTag("about_calc").dp()
        // R-14: the list scrolls behind the navigation bar — it ends at the frame (the bar), not one bar higher.
        assertThat(list.bottom).isWithin(1f).of(rootHeight() - NAV_DP)
    }

    @Test
    fun `BUG-119 R-3 the safety check from Settings - one status bar on top, one navigation bar below`() {
        show { InApp { SafetyCheckScreen(SafetyUiState(), SafetyActions(), onBack = {}) } }
        assertOneStatusBar("Safety") { compose.onNodeWithContentDescription("Back") }
        assertThat(compose.onNodeWithTag(SAFETY_TAG).dp().bottom).isWithin(1f).of(rootHeight() - NAV_DP)
    }

    @Test
    fun `BUG-119 R-3 More - its title moves by one status bar`() {
        show { InApp { MoreScreen(MoreUi()) {} } }
        assertOneStatusBar("More") { compose.onNodeWithText("More") }
    }

    @Test
    fun `BUG-120 R-4 the recovery screen sits inside the bars - title moves down, last action clears the nav bar`() {
        show { CorruptDataScreen(CorruptUiState(canRestore = true), {}) }
        assertOneStatusBar("Corrupt data") { compose.onNodeWithText("We couldn't open your data") }
        val last = compose.onNodeWithText("Start fresh").performScrollTo().dp()
        assertThat(last.bottom).isAtMost(rootHeight() - NAV_DP + 0.5f)
    }

    @Test
    fun `BUG-121 R-10 the setup form - its last control scrolls clear of the keyboard`() {
        show { InApp { SetupScreen(SetupUiState()) {} } }
        bars(imeDp = IME_DP)
        compose.onNode(hasText("Continue")).performScrollTo()
        compose.waitForIdle()
        val button = compose.onNodeWithText("Continue").dp()
        assertWithMessage("Continue above the keyboard").that(button.bottom).isAtMost(rootHeight() - IME_DP + 0.5f)
    }

    @Test
    fun `BUG-122 R-9 the safety check makes the window secure while it is shown, and clears it after`() {
        val shown = mutableStateOf(true)
        show { if (shown.value) SafetyCheckScreen(SafetyUiState(), SafetyActions()) else Text("next") }
        val flags = { compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE }
        assertThat(flags()).isNotEqualTo(0)
        shown.value = false
        compose.waitForIdle()
        assertThat(flags()).isEqualTo(0)
    }

    @Test
    fun `BUG-122 R-9 a plain secure window helper clears on leave`() {
        val shown = mutableStateOf(true)
        show { if (shown.value) SecureWindow() }
        assertThat(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE).isNotEqualTo(0)
        shown.value = false
        compose.waitForIdle()
        assertThat(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE).isEqualTo(0)
    }

    @Test
    fun `BUG-123 R-12 R-7 bar icons follow the app's Light or Dark, and stay light over the blink's ink`() {
        val dark = mutableStateOf(true)
        val ink = mutableStateOf(false)
        show { SystemBarIcons(dark.value, overInk = ink.value) }
        val controller = { WindowCompat.getInsetsController(compose.activity.window, checkNotNull(view)) }
        assertThat(controller().isAppearanceLightStatusBars).isFalse() // app Dark on any system theme: light icons
        dark.value = false
        compose.waitForIdle()
        assertThat(controller().isAppearanceLightStatusBars).isTrue() // app Light: dark icons
        assertThat(controller().isAppearanceLightNavigationBars).isTrue()
        ink.value = true
        compose.waitForIdle()
        assertThat(controller().isAppearanceLightStatusBars).isFalse() // over the ink: light icons
    }

    private companion object {
        const val STATUS_DP = 40
        const val NAV_DP = 48
        const val IME_DP = 500
    }
}
