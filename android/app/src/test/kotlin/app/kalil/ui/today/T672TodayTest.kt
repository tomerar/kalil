package app.kalil.ui.today

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.R
import app.kalil.core.brand.SaveMoments
import app.kalil.core.habits.FastState
import app.kalil.ui.components.LocalSaveMoment
import app.kalil.ui.components.NextActionCard
import app.kalil.ui.components.SaveMomentController
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 014 T672 (FR-V20, ux §1, A-2, A-4, A-15, A-19, A-21; qa-flows F78 G2, G4): Today — every 1.9.3 key in the 1.9.3
 * order with CoachMark 2's new words, the ring to the Calories full view at „איך נקבע היעד“ and the long-press to the
 * day's timeline, the next step in ink, the fasting hero in the fasting container, and the fast's own controls
 * playing the save moment's hop (A-5).
 */
@RunWith(AndroidJUnit4::class)
class T672TodayTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val lunch = TodaySamples.lunchtime

    private fun top(m: SemanticsMatcher, what: String): Float {
        val nodes = compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes()
        assertWithMessage(what).that(nodes).isNotEmpty()
        return nodes.first().boundsInRoot.top
    }

    @Composable
    private fun slot(tag: String) = BasicText(tag, Modifier.fillMaxWidth().height(48.dp).testTag(tag))

    /** A phone tall enough that every item is composed at once (LazyColumn composes what fits). */
    @Test
    @Config(qualifiers = "w411dp-h4000dp-xxhdpi")
    fun `F78_G2 FR-V20 the 1_9_3 order, safety_card included - CoachMark 2 says coach_fab (A-19)`() {
        compose.setContent {
            KalilTheme {
                TodayScreen(
                    lunch.copy(backupBroken = true, coachMark = 2),
                    {},
                    movement = app.kalil.screenshot.MovementSamples.week,
                    remindersBlocked = true,
                    sleepLine = { slot("sleep") },
                    whatMoved = { slot("moved") },
                    safetyCard = { slot("safety") },
                    medCard = { slot("med") },
                )
            }
        }
        compose.waitForIdle()
        val order = listOf(
            "header" to top(hasContentDescription(ctx.getString(R.string.cd_avatar_menu)), "⋮"),
            "backup" to top(hasText(ctx.getString(R.string.backup_banner)), "backup"),
            "sleep_line" to top(SemanticsMatcher.expectValue(TAG, "sleep"), "sleep"),
            "what_moved" to top(SemanticsMatcher.expectValue(TAG, "moved"), "moved"),
            "safety_card" to top(SemanticsMatcher.expectValue(TAG, "safety"), "safety"),
            "hero" to top(hasContentDescription("Opens Food", substring = true), "hero Food part"),
            "next" to top(SemanticsMatcher.expectValue(TAG, NEXT_STEP_TAG), "next"),
            "coach_cards" to top(hasText(ctx.getString(R.string.coach_fab)), "CoachMark 2"),
            "areas" to top(hasContentDescription("Opens Water", substring = true), "tiles"),
            "med" to top(SemanticsMatcher.expectValue(TAG, "med"), "med"),
            "status" to top(SemanticsMatcher.expectValue(TAG, STATUS_LINE_TAG), "status"),
            "footer" to top(hasText(ctx.getString(R.string.close_day_open_footer)), "footer"),
        )
        assertThat(order.map { it.second }).isInStrictOrder()
        // A-19: the old CoachMark 2 words stay „מה זז“'s (coach_1…3), not home's.
        assertThat(compose.onAllNodes(hasText(ctx.getString(R.string.coach_1))).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `F78_G4 the ring - a tap opens the target, a long-press the day's timeline - and CalcLink is under the hero`() {
        var target = 0
        compose.setContent {
            KalilTheme { TodayScreen(lunch, {}, onOpenTarget = { target++ }, onHowCalculated = {}) }
        }
        compose.waitForIdle()
        val ring = hasContentDescription("820 kilocalories left of 1,950") and hasClickAction()
        val label = compose.onNode(ring).fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertThat(label).isEqualTo(ctx.getString(R.string.full_how_target)) // „How the target is set“
        compose.onNode(ring).performClick()
        assertThat(target).isEqualTo(1) // one tap (D-110, A-15: was Progress)
        val calc = top(hasText(ctx.getString(R.string.calc_link)), "CalcLink")
        assertThat(calc).isGreaterThan(top(hasContentDescription("Opens Food", substring = true), "Food part"))
        compose.onNode(ring).performTouchInput { longClick() }
        compose.waitUntilAtLeastOneExists(hasText(ctx.getString(R.string.timeline_title)), 5_000)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `A-5 the fasting tile's Start plays the save moment's hop only - no FAB check, nothing written here`() {
        var starts = 0
        val moment = SaveMomentController()
        compose.setContent {
            CompositionLocalProvider(LocalSaveMoment provides moment) {
                KalilTheme {
                    TodayScreen(
                        lunch.copy(fasting = FastState.Eating(closesInMin = 450)),
                        {},
                        onStartFast = { starts++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNode(hasText("Start") and hasClickAction()).performScrollToNodeAndClick()
        assertThat(starts).isEqualTo(1)
        assertThat(moment.current!!.effects).isEqualTo(SaveMoments.FAST)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun `FR-V20 the next step is ink in light - the theme's primary`() = nextStepIsPrimary(dark = false)

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun `FR-V20 the next step is mint in dark - the theme's primary`() = nextStepIsPrimary(dark = true)

    private fun nextStepIsPrimary(dark: Boolean) {
        var primary = Color.Unspecified
        compose.setContent {
            KalilTheme(darkTheme = dark) {
                primary = androidx.compose.material3.MaterialTheme.colorScheme.primary
                NextActionCard("What did you have for lunch?", "Snap", {}, Modifier.testTag("card"))
            }
        }
        compose.waitForIdle()
        val img = compose.onNodeWithTag("card").captureToImage().asAndroidBitmap()
        val inset = with(compose.density) { 30.dp.toPx().toInt() }
        assertThat(img.getPixel(inset, img.height / 2)).isEqualTo(primary.toArgb())
        assertThat(primary).isEqualTo(if (dark) Color(0xFF9BE3C3) else Color(0xFF0F3B30)) // mint / ink („קליל“)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToNodeAndClick() {
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
            .performScrollToNode(hasText("Start") and hasClickAction())
        performClick()
    }

    private companion object {
        val TAG = androidx.compose.ui.semantics.SemanticsProperties.TestTag
    }
}
