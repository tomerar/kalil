package app.kalil.screenshot

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import app.kalil.ui.today.TodaySamples
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * T210 (FR-D13): no text is hidden under a floating element (the capture FAB) on Food at rest (011 T611) —
 * en/he × 100/200 % font, on the owner's screen size.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class OcclusionTest {
    @get:Rule val compose = createComposeRule()

    private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

    private fun check(hebrew: Boolean, scale: Float) {
        RuntimeEnvironment.setQualifiers("+" + if (hebrew) "iw" else "en")
        RuntimeEnvironment.setFontScale(scale)
        // 014 T664 (D-109): the FAB is the frame's — Food in the real frame (pill, „+“, measured padding).
        compose.setContent {
            KalilTheme { app.kalil.ui.InFrame { app.kalil.ui.food.FoodDayScreen(TodaySamples.lunchtime) } }
        }
        compose.waitForIdle()
        val nodes = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().all()
        val root = nodes.first().boundsInRoot
        val label = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(app.kalil.R.string.capture_open_menu)
        val fab = nodes.first { n ->
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true
        }.boundsInRoot
        val visibleText = nodes.count {
            it.config.getOrNull(SemanticsProperties.Text) != null && it.boundsInRoot.fullyVisibleIn(root)
        }
        assertWithMessage("the check sees Today's text").that(visibleText).isAtLeast(MIN_TEXT)
        val hidden = nodes.filter { n ->
            n.config.getOrNull(SemanticsProperties.Text) != null &&
                n.boundsInRoot.fullyVisibleIn(root) &&
                n.boundsInRoot.overlaps(fab) &&
                !fab.containsRect(n.boundsInRoot)
        }.map { it.config[SemanticsProperties.Text].joinToString() }
        assertWithMessage("text under the FAB (he=$hebrew, ${scale}x)").that(hidden).isEmpty()
        RuntimeEnvironment.setFontScale(1f)
    }

    private fun Rect.fullyVisibleIn(r: Rect) = top >= r.top && bottom <= r.bottom

    private fun Rect.containsRect(o: Rect) = o.left >= left && o.right <= right && o.top >= top && o.bottom <= bottom

    private companion object {
        const val MIN_TEXT = 10
    }

    /**
     * BUG-128 (design review DS-3): on an empty day the outlined „לסגור את היום“ ran under the FAB — part of a target
     * hidden, two actions in one corner. The footer now keeps out of the FAB's lane.
     */
    private fun footerClearOfFab(hebrew: Boolean) {
        RuntimeEnvironment.setQualifiers("+" + if (hebrew) "iw" else "en")
        compose.setContent {
            KalilTheme { app.kalil.ui.InFrame { app.kalil.ui.food.FoodDayScreen(TodaySamples.emptyDay) } }
        }
        compose.waitForIdle()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val fab = compose.onNode(
            androidx.compose.ui.test.hasContentDescription(ctx.getString(app.kalil.R.string.capture_open_menu)),
        ).fetchSemanticsNode().boundsInRoot
        val footerNode = androidx.compose.ui.test.hasText(ctx.getString(app.kalil.R.string.close_day_open_footer)) and
            androidx.compose.ui.test.hasClickAction()
        // 014 T680 (FR-V41): the empty day's page makes the list longer than the screen — the footer is checked
        // where it rests, scrolled to the end of the list.
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performScrollToNode(footerNode)
        compose.waitForIdle()
        val footer = compose.onNode(footerNode).fetchSemanticsNode().boundsInRoot
        assertWithMessage(
            "„Close the day“ $footer under the FAB $fab (he=$hebrew)",
        ).that(footer.overlaps(fab)).isFalse()
    }

    @Test fun `BUG-128 DS-3 empty day - the close-day button never shares the FAB lane, en`() = footerClearOfFab(false)

    @Test fun `BUG-128 DS-3 empty day - the close-day button never shares the FAB lane, he`() = footerClearOfFab(true)

    @Test fun `F12_E2 F15_E2 Today en 100`() = check(false, 1f)

    @Test fun `F12_E2 F15_E2 Today en 200`() = check(false, 2f)

    @Test fun `F12_E2 F15_E2 Today he 100`() = check(true, 1f)

    @Test fun `F12_E2 F15_E2 Today he 200`() = check(true, 2f)
}
