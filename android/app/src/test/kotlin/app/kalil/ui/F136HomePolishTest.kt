package app.kalil.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodayRig
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * F1-36 (H4-9, H4-10, H4-13): home polish — (a) an open dialog survives a rotation (here the rings legend); (b) the
 * second tip names the place it speaks of (tips show in place, no arrows — 011 copy, T613) and promises nothing that
 * isn't always so; (c) History left open across 04:00 opens the day he tapped.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F136HomePolishTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val tmp = TemporaryFolder()

    private fun until(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (runCatching(check).getOrDefault(false)) return
            check(System.currentTimeMillis() < end) { "condition still false after 10000 ms: $what" }
            Thread.sleep(20)
        }
    }

    @Test
    fun `F1-36a the rings legend stays open after a rotation`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { TodayScreen(TodaySamples.lunchtime, {}) } }
        val legend = SemanticsMatcher("opens the legend") {
            it.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label == "Explain the rings"
        }
        compose.onNode(legend).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Today's three rings"), 10_000)

        restore.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Today's three rings").assertExists()
    }

    @Test
    fun `F1-36b the next-action tip names the card below and promises no always`() {
        val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        val en = res.getString(R.string.coach_next)
        val iwConfig = android.content.res.Configuration(res.configuration).apply {
            setLocale(java.util.Locale.forLanguageTag("iw"))
        }
        val iw = ApplicationProvider.getApplicationContext<android.content.Context>()
            .createConfigurationContext(iwConfig).getString(R.string.coach_next)
        assertThat(en).contains("below")
        assertThat(en.lowercase()).doesNotContain("always")
        assertThat(en).doesNotContain("This card")
        assertThat(iw).contains("למטה")
        assertThat(iw).doesNotContain("תמיד")
        assertThat(iw).doesNotContain("הכרטיס הזה")
    }

    @Test
    fun `F1-36c History left open across 04_00 opens the day he tapped, not today`() {
        val rig = TodayRig(tmp.newFolder())
        try {
            val history = rig.history
            val watch = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
            watch.launch { history.state.collect {} }
            until("History loaded") { !history.state.value.loading } // opened on Sat 7.11
            rig.t.advance(DAY_MS) // Sun 8.11, 13:00: History still on screen

            history.open(LocalDate.parse("2026-11-07"))

            until("Sat 7.11 shown on Sun 8.11 (${rig.selected.picks.value})") {
                rig.selected.shown(LocalDate.parse("2026-11-08")) == LocalDate.parse("2026-11-07")
            }
            watch.cancel()
        } finally {
            rig.close()
        }
    }

    private companion object {
        const val DAY_MS = 24 * 3_600_000L
    }
}
