package app.kalil.ui.food

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P5-09 (BUG-086): scrolled to the end of Food's day, its last control („Close the day“) sits fully above the FAB —
 * at 100 % and 200 % text — so the FAB never covers it. 014 T664: the FAB lives in the frame (`KalilScaffold`, D-109)
 * and the list ends at the measured bottom stack (FR-V10) — the same assertion, through the real frame.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P509FoodFabClearanceTest {
    @get:Rule val compose = createComposeRule()

    private fun lastControlClearsTheFab() {
        // 014 T664 (FR-V10, D-109): the FAB is the frame's; the list's padding is the measured bottom stack.
        compose.setContent { KalilTheme { app.kalil.ui.InFrame { FoodDayScreen(TodaySamples.lunchtime) } } }
        val list = compose.onNode(hasScrollToIndexAction())
        val rows = list.fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount
        list.performScrollToIndex(rows - 1)
        compose.waitForIdle()
        val close = compose.onNode(hasText("Close the day")).getUnclippedBoundsInRoot()
        val fab = compose.onNode(hasContentDescription("Log something")).getUnclippedBoundsInRoot()
        assertThat(close.bottom.value).isAtMost(fab.top.value)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `P5-09 the last control clears the FAB at the end of the list`() = lastControlClearsTheFab()

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `P5-09 the last control clears the FAB at 200 percent text`() = lastControlClearsTheFab()
}
