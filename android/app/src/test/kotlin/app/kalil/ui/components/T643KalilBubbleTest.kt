package app.kalil.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T643 (013 FR-B04, plan §2, A-21, A-29, A-35, SC-B2): the bubble component. Every kind resolves to its exported
 * picture; sizes are 40/72/160 dp; it is decorative unless given a description. The frame clock (SC-B2) is tested in
 * [F72BubbleFramesTest].
 */
@RunWith(AndroidJUnit4::class)
class T643KalilBubbleTest {
    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `T643 every kind resolves to its exported drawable - plan 2 as amended by A-21 and A-29`() {
        val expected = mapOf(
            BubbleKind.WELCOME to "bubble_welcome",
            BubbleKind.MORNING to "bubble_morning",
            BubbleKind.NICE_JOB to "bubble_nice_job",
            BubbleKind.NUDGE to "bubble_nudge",
            BubbleKind.OOPS to "bubble_oops",
            BubbleKind.THINKING to "bubble_thinking",
            BubbleKind.CLOSED to "bubble_closed",
            BubbleKind.GLOW to "bubble_glow",
            BubbleKind.SAFE to "bubble_safe",
            BubbleKind.SLEEPY to "bubble_sleepy",
            BubbleKind.FOOD to "bubble_food",
            BubbleKind.WATER to "bubble_water",
            BubbleKind.WEIGHT to "bubble_weight",
            BubbleKind.MOVEMENT to "bubble_movement",
            BubbleKind.PROGRESS to "bubble_progress",
            BubbleKind.FASTING to "bubble_fasting",
            BubbleKind.PHOTO to "bubble_photo",
            BubbleKind.BACKUP to "bubble_backup",
            BubbleKind.WATCH to "bubble_watch",
            BubbleKind.CRAVING to "bubble_craving",
            BubbleKind.SICK_DAY to "bubble_sick_day",
            BubbleKind.BREAK to "bubble_sleepy",
            BubbleKind.SETTINGS to "bubble_settings",
        )
        assertThat(BubbleKind.entries.toSet()).isEqualTo(expected.keys)
        assertThat(BubbleKind.entries.map { it.name }).doesNotContain("REMINDERS") // A-29: not placed, not exported
        BubbleKind.entries.forEach { kind ->
            assertWithMessage("$kind").that(ctx.resources.getResourceEntryName(kind.drawable)).isEqualTo(expected[kind])
            assertWithMessage("$kind loads").that(ContextCompat.getDrawable(ctx, kind.drawable)).isNotNull()
        }
    }

    @Test
    fun `T643 sizes are 40, 72 and 160 dp`() {
        compose.setContent {
            KalilTheme {
                Column {
                    BubbleSize.entries.forEach { KalilBubble(BubbleKind.FOOD, it, Modifier.testTag(it.name)) }
                }
            }
        }
        mapOf(BubbleSize.SMALL to 40.dp, BubbleSize.MEDIUM to 72.dp, BubbleSize.LARGE to 160.dp).forEach { (s, dp) ->
            compose.onNodeWithTag(s.name).assertWidthIsEqualTo(dp).assertHeightIsEqualTo(dp)
        }
    }

    @Test
    fun `T643 decorative by default - TalkBack skips it - and a description is read only when given`() {
        compose.setContent {
            KalilTheme {
                Column {
                    KalilBubble(BubbleKind.WELCOME, BubbleSize.MEDIUM, Modifier.testTag("plain"))
                    KalilBubble(BubbleKind.SAFE, BubbleSize.MEDIUM, contentDescription = "Your data is safe")
                }
            }
        }
        val plain = compose.onNodeWithTag("plain").fetchSemanticsNode().config
        assertThat(plain.contains(SemanticsProperties.ContentDescription)).isFalse()
        compose.onNodeWithContentDescription("Your data is safe").assertExists()
    }

    @Test
    fun `T643 A-35 EmptyState shows an optional LARGE bubble, decorative`() {
        compose.setContent {
            KalilTheme {
                Column {
                    EmptyState(
                        "Nothing yet",
                        "Weigh-ins show here.",
                        Modifier.testTag("with"),
                        bubble = BubbleKind.WEIGHT,
                    )
                }
            }
        }
        compose.onNodeWithTag("with").assertExists()
        val described = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)
        assertThat(compose.onAllNodes(described, useUnmergedTree = true).fetchSemanticsNodes()).isEmpty()
        compose.onNodeWithText("Nothing yet").assertExists()
    }
}
