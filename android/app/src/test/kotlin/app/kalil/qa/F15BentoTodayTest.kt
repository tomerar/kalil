package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.core.layout.Hero
import app.kalil.core.today.NextAction
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import app.kalil.ui.today.todayLayoutOf
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** F15 (002 US-D3): fixed anchors, empty states, no re-layout while visible. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F15BentoTodayTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `F15_G2 the water anchor has the same bounds with a ring, a fast, a spotlight or nothing to do`() {
        var s by mutableStateOf(TodaySamples.lunchtime)
        compose.setContent { KalilTheme { TodayScreen(s, {}, movement = MovementSamples.week) } }

        fun water(): Rect {
            compose.waitForIdle()
            return compose.onAllNodesWithText("Drinks").onFirst().fetchSemanticsNode().boundsInRoot
        }
        val ring = water()
        s = TodaySamples.lunchtime.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
        assertThat(water()).isEqualTo(ring)
        s = TodaySamples.lunchtime.copy(nextAction = NextAction.None)
        assertThat(water()).isEqualTo(ring)
    }

    @Test
    fun `F15_B1 no weight yet and no Health Connect - tiles show empty values and a way to turn steps on`() {
        compose.setContent {
            KalilTheme {
                TodayScreen(TodaySamples.lunchtime.copy(weightKg = null), {
                }, movement = MovementSamples.week.copy(stepsOn = false))
            }
        }
        compose.onAllNodesWithText("—", substring = true).onFirst().assertExists() // inside its bidi isolate (U-D-17)
        compose.onNodeWithText("Connect steps from your phone").assertExists() // U-D-13
    }

    @Test
    fun `F15_M1 a fast starts while Today is visible - the frozen layout doesn't move until resume`() {
        val frozen = todayLayoutOf(TodaySamples.lunchtime, MovementSamples.week, 13 * 60, 1f)
        assertThat(frozen.hero).isEqualTo(Hero.RING)
        var s by mutableStateOf(TodaySamples.lunchtime)
        compose.setContent { KalilTheme { TodayScreen(s, {}, movement = MovementSamples.week, layout = frozen) } }
        val before = compose.onAllNodesWithText("Drinks").onFirst().fetchSemanticsNode().boundsInRoot
        s = s.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
        compose.waitForIdle()
        assertThat(compose.onAllNodesWithText("Drinks").onFirst().fetchSemanticsNode().boundsInRoot).isEqualTo(before)
        // On resume the policy would pick the fasting hero.
        assertThat(todayLayoutOf(s, MovementSamples.week, 13 * 60, 1f).hero).isEqualTo(Hero.FASTING)
    }
}
