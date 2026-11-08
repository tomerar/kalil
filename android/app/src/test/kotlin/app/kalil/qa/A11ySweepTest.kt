package app.kalil.qa

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * T091 a11y pass: on every main screen (LTR and RTL), each tappable thing has a name TalkBack can
 * read and a touch target of at least 48 dp (design-system §Accessibility).
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2400dp") // tall, so long screens compose fully
class A11ySweepTest {
    @get:Rule val compose = createComposeRule()

    private var rtl by androidx.compose.runtime.mutableStateOf(false)

    private fun sweep(name: String) {
        compose.waitForIdle()
        val minPx = with(compose.density) { 48.dp.toPx() } - 1f
        val clickable = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick),
        ).fetchSemanticsNodes()
        for (node in clickable.filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }) { // on screen
            val label = label(node)
            assertWithMessage("$name: a tappable element has no name (bounds ${node.boundsInRoot}) ${node.config}")
                .that(label.isNotBlank()).isTrue()
            val touch = node.touchBoundsInRoot
            assertWithMessage("$name: \"$label\" touch target ${touch.width}×${touch.height}px < 48dp")
                .that(touch.width >= minPx && touch.height >= minPx).isTrue()
        }
    }

    /** What TalkBack reads: own description/text, or merged children's. */
    private fun label(node: SemanticsNode): String {
        val own = listOfNotNull(
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
            node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text },
            node.config.getOrNull(SemanticsProperties.EditableText)?.text,
        ).joinToString(" ")
        return own.ifBlank { node.children.joinToString(" ") { label(it) } }
    }

    private fun both(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                KalilTheme { Box { content() } }
            }
        }
        sweep("$name/ltr")
        rtl = true
        sweep("$name/rtl")
    }

    @Test fun today() = both("today") {
        app.kalil.ui.today.TodayScreen(app.kalil.ui.today.TodaySamples.lunchtime, {
        }, movement = app.kalil.screenshot.MovementSamples.week)
    }

    @Test fun progress() = both("progress") {
        app.kalil.ui.progress.ProgressScreen(
            app.kalil.ui.progress.ProgressSamples.sample,
            {},
            {},
            movement = app.kalil.screenshot.MovementSamples.week,
        )
    }

    @Test fun claudeFeed() = both("claude") {
        app.kalil.ui.claude.ClaudeFeedScreen(app.kalil.ui.claude.FeedSamples.full, app.kalil.ui.claude.FeedActions())
    }

    @Test fun coach() = both("coach") {
        app.kalil.ui.coach.CoachScreen(app.kalil.ui.coach.CoachSamples.chat, {}, onSend = {})
    }

    @Test fun movementSettings() = both("settings_movement") {
        app.kalil.ui.settings.MovementSettingsContent(
            app.kalil.screenshot.MovementSamples.settings,
            stepsAvailable = true,
            actions = app.kalil.ui.settings.MovementSettingsActions(),
        )
    }

    @Test fun habitSettings() = both("settings_habits") {
        app.kalil.ui.settings.HabitSettingsContent(
            emptyList(),
            app.kalil.core.habits.FastingPlan(app.kalil.core.model.FastingMode.INTERMITTENT, 12 * 60, 20 * 60),
            {},
            onPlan = { _, _ -> },
        )
    }
}
