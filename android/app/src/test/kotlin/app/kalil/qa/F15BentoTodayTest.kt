package app.kalil.qa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.core.layout.Hero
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
    fun `F15_G2 the Water card keeps its bounds when the hero switches between ring and fast`() {
        var s by mutableStateOf(TodaySamples.lunchtime)
        compose.setContent { KalilTheme { TodayScreen(s, {}, movement = MovementSamples.week) } }

        fun water(): Rect {
            compose.waitForIdle()
            // 011 T611: the water anchor is home's Water card
            return compose.onNode(hasContentDescription("Water, ", substring = true)).fetchSemanticsNode().boundsInRoot
        }
        val ring = water()
        s = TodaySamples.lunchtime.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
        assertThat(water()).isEqualTo(ring)
        // 011 T611 (A-14): the next step above is content-sized (a due meal has two buttons), so its own change may
        // move the cards; the hero's change (ring ↔ fast) still never does.
    }

    @Test
    fun `F15_B1 no weight yet and no Health Connect - the cards say so plainly`() {
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    TodaySamples.lunchtime.copy(weightKg = null, weightTrendKg = null, weightTrendWeek = null),
                    {},
                    movement = MovementSamples.week.copy(stepsOn = false, walk = null),
                )
            }
        }
        // 011 T611: the summaries speak (the steps' „חבר צעדים“ moved to the Movement area, U-D-13).
        compose.onNode(hasContentDescription("Weight, Not weighed in today", substring = true)).assertExists()
        compose.onNode(hasContentDescription("Movement, No walking logged this week", substring = true)).assertExists()
    }

    @Test
    fun `F15_M1 a fast starts while Today is visible - the frozen layout doesn't move until resume`() {
        val frozen = todayLayoutOf(TodaySamples.lunchtime, MovementSamples.week, 13 * 60, 1f)
        assertThat(frozen.hero).isEqualTo(Hero.RING)
        var s by mutableStateOf(TodaySamples.lunchtime)
        compose.setContent { KalilTheme { TodayScreen(s, {}, movement = MovementSamples.week, layout = frozen) } }
        val before = compose.onNode(
            hasContentDescription("Water, ", substring = true),
        ).fetchSemanticsNode().boundsInRoot
        s = s.copy(fasting = FastState.Fasting(opensInMin = 120, fastedMin = 840))
        compose.waitForIdle()
        assertThat(
            compose.onNode(hasContentDescription("Water, ", substring = true)).fetchSemanticsNode().boundsInRoot,
        ).isEqualTo(before)
        // On resume the policy would pick the fasting hero.
        assertThat(todayLayoutOf(s, MovementSamples.week, 13 * 60, 1f).hero).isEqualTo(Hero.FASTING)
    }
}
