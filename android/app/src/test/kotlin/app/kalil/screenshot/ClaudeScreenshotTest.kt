package app.kalil.screenshot

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.claude.ClaudeUpdate
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import app.kalil.ui.add.ReviewSamples
import app.kalil.ui.claude.ClaudeFeedScreen
import app.kalil.ui.claude.ClaudeFeedUiState
import app.kalil.ui.claude.ClaudeFeedViewModel
import app.kalil.ui.claude.FeedActions
import app.kalil.ui.claude.FeedDay
import app.kalil.ui.claude.FeedSamples
import app.kalil.ui.claudemeal.ClaudeMealActions
import app.kalil.ui.claudemeal.ClaudeMealScreen
import app.kalil.ui.claudemeal.ClaudeMealUiState
import app.kalil.ui.claudemeal.ClaudeUpdateUi
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/** T056 feed + T059: every outbox fixture type rendered through the real parse → card mapping. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ClaudeScreenshotTest {
    @Test
    fun feed() = captureMatrix("claude_feed") { ClaudeFeedScreen(FeedSamples.full, FeedActions()) }

    @Test
    fun feedFromFixtures() = captureMatrix("claude_feed_fixtures", MATRIX.filter { it.fontScale == 1f && !it.dark }) {
        val items = OutboxImporterTest.FIXTURES.mapNotNull { OutboxImporter.parse(OutboxImporterTest.fixture(it), 0L) }
            .map { ClaudeFeedViewModel.toItem(it, ZoneId.of("Asia/Bangkok")) }
        val (pinned, rest) = items.partition { it.proposal != null }
        ClaudeFeedScreen(
            ClaudeFeedUiState(
                pinned = pinned,
                days = listOf(FeedDay(LocalDate.of(2026, 11, 7), rest)),
                nextRun = "15:00",
                syncConfigured = true,
                today = LocalDate.of(2026, 11, 7),
            ),
            FeedActions(),
        )
    }

    @Test
    fun feedEmpty() = captureMatrix("claude_feed_empty", MATRIX.filter { it.fontScale == 1f }) {
        ClaudeFeedScreen(ClaudeFeedUiState(nextRun = "15:00"), FeedActions())
    }

    /** T417 F05 G5/B7 (T420b, G10, G13): a correction of an imported meal — the diff, the choice and "לקשר?". */
    @Test
    fun claudeMealUpdate() = captureMatrix("claude_meal_update") {
        ClaudeMealScreen(
            ClaudeMealUiState(
                loading = false,
                review = ReviewSamples.proposed.let { it.copy(items = it.items.take(1)) }, // one item: a stable layout
                eatenAtMinute = 13 * 60 + 10,
                // FT2-11: with the meal it updates (slot, day, time) — the line the owner reads first.
                update = ClaudeUpdateUi(
                    "e1",
                    0L,
                    820,
                    "13:10",
                    null,
                    ClaudeUpdate.Action.REPLACE,
                    slot = app.kalil.core.model.MealSlot.LUNCH,
                    day = "2026-11-07",
                ),
                drinkLinks = mapOf("coffee_milk" to "w1"),
            ),
            ClaudeMealActions(),
        )
    }

    /** T460d: no block in the answer — the question line, "copy the instructions again" and [Copy instructions]. */
    @Test
    fun claudeNoBlock() = captureMatrix("claude_no_block") {
        ClaudeMealScreen(
            ClaudeMealUiState(loading = false, problem = app.kalil.ui.claudemeal.ClaudeMealProblem.NO_BLOCK),
            ClaudeMealActions(),
        )
    }

    /** T460c/T460e: the one-time Claude Project setup. */
    @Test
    fun claudeProjectSetup() = captureMatrix("claude_project_setup") {
        app.kalil.ui.claudemeal.ClaudeProjectSetup(setUp = false, onSetUp = {}, onClose = {})
    }

    /** T460b/T460f: the steps shown in the first-time guide, Settings and onboarding (no skill check). */
    @Test
    fun claudeSteps() = captureMatrix("claude_steps", MATRIX.filter { !it.dark }) {
        app.kalil.ui.claudemeal.ClaudeSteps(androidx.compose.ui.Modifier.padding(16.dp))
    }
}
