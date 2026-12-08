package app.kalil.screenshot

import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.habits.FastState
import app.kalil.ui.today.LocalMedHero
import app.kalil.ui.today.MedHero
import app.kalil.ui.today.TodaySamples
import app.kalil.ui.today.TodayScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 014 T672 (FR-V20, ux §1 States): the Today states the 1.9.3 goldens did not show — an active fast (the fasting hero
 * in the fasting container, the Food part under it), the medication module's protein line and chips inside the hero
 * (no header bubble, A-1) and another day (the date in the header, no next step, the tiles without actions, A-21) —
 * light/dark, he/en, 100/200 %.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TodayStatesScreenshotTest {
    @Test
    fun `F78_E2 an active fast - the fasting hero`() = captureMatrix("today_fasting") {
        TodayScreen(
            TodaySamples.lunchtime.copy(fasting = FastState.Fasting(opensInMin = 190, fastedMin = 790)),
            {},
            movement = MovementSamples.week,
        )
    }

    @Test
    fun `A-1 the medication module - the protein line and chips in the hero, no header bubble`() =
        captureMatrix("today_med") {
            val gap = app.kalil.core.med.ProteinGapResult(
                45,
                listOf(app.kalil.core.med.ProteinFood("y", "Yogurt", 20.0, 150.0, 4, false, false)),
            )
            CompositionLocalProvider(LocalMedHero provides MedHero(firstMeal = true, gap = gap, onChip = {})) {
                TodayScreen(TodaySamples.lunchtime, {}, movement = MovementSamples.week)
            }
        }

    @Test
    fun `A-21 another day - the date, no next step, no tile actions`() = captureMatrix("today_past") {
        TodayScreen(TodaySamples.lunchtime.copy(dayOffset = 1), {}, movement = MovementSamples.week)
    }

    /** O-1 (BUG-173): an earlier closed day, four meals — the buttons under the words at 100 %, 360 and 411 dp. */
    @Test
    fun `O-1 an earlier closed day at 411 dp - the buttons under the words`() =
        captureMatrix("today_past_closed", ONE_HUNDRED) {
            TodayScreen(app.kalil.ui.today.O1WordsBesideButtonTest.closedPastDay, {})
        }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `O-1 an earlier closed day at 360 dp - the buttons under the words`() =
        captureMatrix("today_past_closed_360", ONE_HUNDRED) {
            TodayScreen(app.kalil.ui.today.O1WordsBesideButtonTest.closedPastDay, {})
        }
}

/** light/dark × en/he at 100 % (O-1: the squeeze happened at 100 %; 200 % already stacks). */
private val ONE_HUNDRED = MATRIX.filter { it.fontScale == 1f }
