package app.kalil.ui.today

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.screenshot.MovementSamples
import app.kalil.ui.components.KalilScaffold
import app.kalil.ui.navigation.TopLevelDestination
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * BUG-185 (acceptance #11, F78 first-time): on a long Today at 360 dp the walk's step 1 brings Today's Food part on
 * screen before it points at it (the whole part, above the frame's bottom stack), and it is the only „1 of 3“ card —
 * the first-Today tip under it waits while the walk shows.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h640dp-xxhdpi")
class BUG185WalkStepOneTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val walk = WalkState()
    private var minAnchorPx = 0f

    /** A long Today: the backup banner, the first-Today tip and „מה זז“ above the hero. */
    private fun show() = compose.setContent {
        minAnchorPx = with(LocalDensity.current) { 48.dp.toPx() } // „+ הוסף“ alone is 48 dp tall
        KalilTheme {
            KalilScaffold(selected = TopLevelDestination.TODAY, onSelect = {}, walk = walk) { padding ->
                Box(Modifier.padding(padding)) {
                    TodayScreen(
                        TodaySamples.lunchtime.copy(coachMark = 0, backupBroken = true),
                        {},
                        movement = MovementSamples.week,
                        whatMoved = { WhatMovedCard(onDone = {}, onShowMe = { walk.start() }) },
                    )
                }
            }
        }
    }

    @Test
    fun `BUG-185 step 1 brings the whole Food part on screen, above the bottom stack`() {
        show()
        compose.runOnIdle { walk.start() }
        compose.waitForIdle()
        val food = compose.runOnIdle { walk.anchors[WalkAnchor.FOOD_PART] }
        val pill = compose.runOnIdle { walk.anchors.getValue(WalkAnchor.NAV_PILL) }
        assertWithMessage("the Food part's anchor").that(food).isNotNull()
        assertThat(food!!.top).isAtLeast(0f)
        assertThat(food.bottom).isAtMost(pill.top)
        assertThat(food.height).isAtLeast(minAnchorPx)
    }

    @Test
    fun `BUG-185 one walk card - the first-Today tip waits while the walk shows`() {
        // Today under a walk, without the frame's overlay (which hides the frame from semantics): the tip's own card.
        compose.setContent {
            KalilTheme {
                androidx.compose.runtime.CompositionLocalProvider(LocalWalk provides walk) {
                    TodayScreen(TodaySamples.lunchtime.copy(coachMark = 0), {}, movement = MovementSamples.week)
                }
            }
        }
        val tip = compose.activity.getString(R.string.coach_ring)
        assertThat(compose.onAllNodes(hasText(tip)).fetchSemanticsNodes()).hasSize(1)
        compose.runOnIdle { walk.start() }
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasText(tip)).fetchSemanticsNodes()).isEmpty()
        compose.runOnIdle { walk.end() }
        compose.waitForIdle()
        assertThat(compose.onAllNodes(hasText(tip)).fetchSemanticsNodes()).hasSize(1)
    }

    /** The card keeps out of the status bar: a short screen, the anchor low, the card pushed up to the top. */
    @Test
    @Config(qualifiers = "w360dp-h360dp-xxhdpi")
    fun `BUG-185 the walk card stays below the status bar`() {
        var view: android.view.View? = null
        compose.runOnUiThread {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false)
        }
        compose.setContent {
            view = androidx.compose.ui.platform.LocalView.current
            KalilTheme {
                KalilScaffold(selected = TopLevelDestination.TODAY, onSelect = {}, walk = walk) { padding ->
                    androidx.compose.foundation.layout.Column(
                        Modifier.padding(padding).fillMaxSize(),
                    ) {
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        Box(Modifier.height(140.dp).fillMaxWidth().then(walkAnchor(WalkAnchor.FOOD_PART)))
                    }
                }
            }
        }
        compose.waitForIdle()
        val status = (STATUS_DP * compose.density.density).toInt()
        val insets = androidx.core.view.WindowInsetsCompat.Builder()
            .setInsets(
                androidx.core.view.WindowInsetsCompat.Type.statusBars(),
                androidx.core.graphics.Insets.of(0, status, 0, 0),
            )
            .build()
        compose.runOnUiThread { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(checkNotNull(view), insets) }
        compose.runOnIdle { walk.start() }
        compose.waitForIdle()
        val card = compose.onNode(androidx.compose.ui.test.hasTestTag(WALK_CARD_TAG)).fetchSemanticsNode().boundsInRoot
        assertThat(card.top).isAtLeast(status.toFloat())
    }

    private companion object {
        const val STATUS_DP = 40
    }
}
