package app.kalil.qa

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.chart.ChartRange
import app.kalil.core.chart.ChartTopic
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * T091 a11y pass, extended by 014 T684 to every redesigned screen: on each one (LTR and RTL, at 100 % and 200 % text)
 * - each tappable thing has a name TalkBack can read and a touch target of at least 48 dp (design-system §Accessibility);
 * - the screen has a heading (TalkBack's heading navigation);
 * - at 200 % no visible text is cut (clipped without an ellipsis) and no word is broken across two lines (T684:
 *   „My medicatio / n“, „End / s“).
 * [A11ySweepHebrewTest] runs the same screens in Hebrew.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real text measurement, so a cut or a broken word is real
@Config(qualifiers = "w411dp-h2400dp") // tall, so long screens compose fully
open class A11ySweepTest {
    @get:Rule val compose = createComposeRule()

    private var rtl by mutableStateOf(false)
    private var fontScale by mutableFloatStateOf(1f)

    /** The directions a screen is swept in: both for English (RTL catches mirroring bugs), RTL only for Hebrew. */
    private companion object {
        const val SETTLE_MS = 3_000L
    }

    protected open val directions: List<Boolean> = listOf(false, true)

    private fun sweep(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SETTLE_MS) // a layout change (stacked header, 200 %) animates its size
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
        val headings = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertWithMessage("$name: no heading for TalkBack's heading navigation").that(headings).isNotEmpty()
        if (fontScale > 1f) texts(name)
    }

    /** T684: at large text, no visible text is clipped without an ellipsis and no word breaks across lines. */
    private fun texts(name: String) {
        val nodes = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        for (node in nodes.filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }) {
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.firstOrNull() ?: continue
            val text = layout.layoutInput.text.text
            if (text.isBlank() || node.config.getOrNull(SemanticsProperties.EditableText) != null) continue
            val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
            val cut = layout.multiParagraph.didExceedMaxLines ||
                widest > layout.size.width + 1f ||
                layout.multiParagraph.height > layout.size.height + 1f
            assertWithMessage("$name: \"$text\" is cut at ${fontScale}× text (bounds ${node.boundsInRoot})")
                .that(cut && !ellipsized).isFalse()
            for (line in 0 until layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                if (end <= 0 || end >= text.length) continue
                val broken = text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
                assertWithMessage("$name: \"$text\" breaks a word across lines at ${fontScale}× text")
                    .that(broken).isFalse()
            }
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

    /** Sweeps [content] in every direction at 100 % text, then at 200 % (T684). */
    private fun both(name: String, content: @Composable () -> Unit) {
        rtl = directions.first()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides Density(density.density, fontScale),
            ) {
                KalilTheme { Box { content() } }
            }
        }
        for (scale in listOf(1f, 2f)) {
            fontScale = scale
            for (dir in directions) {
                rtl = dir
                sweep("$name/${if (dir) "rtl" else "ltr"}/${(scale * 100).toInt()}%")
            }
        }
    }

    @Test fun today() = both("today") {
        app.kalil.ui.today.TodayScreen(app.kalil.ui.today.TodaySamples.lunchtime, {
        }, movement = app.kalil.screenshot.MovementSamples.week)
    }

    /** T684: the fasting split hero (the timer beside the kcal ring), the redesigned hero most likely to clip. */
    @Test fun todayFasting() = both("today_fasting") {
        app.kalil.ui.today.TodayScreen(
            app.kalil.ui.today.TodaySamples.lunchtime.copy(
                fasting = app.kalil.core.habits.FastState.Fasting(opensInMin = 190, fastedMin = 790),
            ),
            {},
            movement = app.kalil.screenshot.MovementSamples.week,
        )
    }

    @Test fun progress() = both("progress") {
        app.kalil.ui.progress.ProgressScreen(
            app.kalil.ui.progress.ProgressSamples.sample,
            {},
            {},
        )
    }

    @Test fun claudeFeed() = both("claude") {
        app.kalil.ui.claude.ClaudeFeedScreen(app.kalil.ui.claude.FeedSamples.full, app.kalil.ui.claude.FeedActions())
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

    // 014 T684: the redesigned screens.

    @Test fun food() = both("food") { app.kalil.ui.food.FoodDayScreen(app.kalil.ui.today.TodaySamples.lunchtime) }

    @Test fun addFood() = both("add") {
        app.kalil.ui.add.AddFoodScreen(app.kalil.ui.add.AddFoodUiState(), {}, {}, {}, {}) { _, _ -> }
    }

    @Test fun water() = both("area_water") {
        app.kalil.ui.areas.WaterAreaScreen(app.kalil.ui.today.TodaySamples.drinks, app.kalil.ui.today.DrinksActions())
    }

    @Test fun weight() = both("area_weight") {
        app.kalil.ui.areas.WeightAreaScreen(
            app.kalil.ui.progress.ProgressSamples.sample.copy(startKg = 94.0, goalShare = 0.2),
            listOf(app.kalil.data.entity.WeightEntryEntity("w1", 0, 0, logicalDay = "2026-11-07", kg = 91.4)),
            onBack = {},
            onOpenChanges = {},
            onWeigh = {},
            onEdit = { _, _ -> },
            onDelete = {},
        )
    }

    @Test fun movement() = both("area_movement") {
        app.kalil.ui.areas.MovementAreaScreen(app.kalil.screenshot.MovementSamples.area, {}, {}, {}) { _, _, _, _ -> }
    }

    @Test fun fasting() = both("area_fasting") {
        app.kalil.ui.fasting.FastingAreaScreen(
            app.kalil.ui.fasting.FastingSamples.fasting,
            app.kalil.ui.fasting.FastingAreaActions(),
        )
    }

    @Test fun more() = both("more") {
        app.kalil.ui.more.MoreScreen(
            app.kalil.ui.more.MoreUi(claude = true, claudeUnread = true, med = true, fasting = true),
            app.kalil.core.backup.BackupLine.Never,
        ) {}
    }

    @Test fun chartFull() = both("chart_full") {
        val today = java.time.LocalDate.of(2026, 12, 7)
        val days = (0 until 40).associate { back ->
            val day = today.minusDays(back.toLong())
            day to app.kalil.core.chart.DayInput.calories(
                app.kalil.core.history.DayTotals(day, 1600 + (back * 137) % 800, 3, 3, false),
                1950.0,
            )
        }
        app.kalil.ui.progress.ChartFullScreen(
            ChartTopic.CALORIES,
            ChartRange.MONTH,
            null,
            app.kalil.ui.progress.ChartFullData(loading = false, today = today, days = days),
            app.kalil.ui.progress.ProgressSamples.sample,
            emptyList(),
            app.kalil.ui.progress.ChartFullActions(),
        )
    }

    /** The frame: the floating nav (icon-only tabs at large text still have names) and the „+“. */
    @Test fun frame() = both("frame") {
        app.kalil.ui.components.KalilScaffold(
            selected = app.kalil.ui.navigation.TopLevelDestination.TODAY,
            onSelect = {},
        ) { padding ->
            Box(Modifier.padding(padding)) {
                app.kalil.ui.today.TodayScreen(app.kalil.ui.today.TodaySamples.lunchtime, {})
            }
        }
    }

    @Test fun walk() = both("walk") {
        val walk = androidx.compose.runtime.remember { app.kalil.ui.today.WalkState().apply { start() } }
        app.kalil.ui.components.KalilScaffold(
            selected = app.kalil.ui.navigation.TopLevelDestination.TODAY,
            onSelect = {},
            walk = walk,
        ) { padding ->
            Box(Modifier.padding(padding)) {
                app.kalil.ui.today.TodayScreen(app.kalil.ui.today.TodaySamples.lunchtime, {})
            }
        }
    }
}

/** 014 T684: the same sweep in Hebrew (RTL), where the longer words and the bidi runs wrap differently. */
@Config(qualifiers = "iw-w411dp-h2400dp")
class A11ySweepHebrewTest : A11ySweepTest() {
    override val directions: List<Boolean> = listOf(true)
}
