package app.kalil.qa

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.coach.CoachContextLoader
import app.kalil.coach.FoodKnowledge
import app.kalil.coach.WeeklyStories
import app.kalil.coach.WeeklySummary
import app.kalil.core.ai.AiRateLimiter
import app.kalil.core.coach.WeeklyStats
import app.kalil.core.story.StoryCard
import app.kalil.core.story.StoryInput
import app.kalil.core.story.WeeklyStoryBuilder
import app.kalil.data.TestDb
import app.kalil.data.repo.FoodRepository
import app.kalil.habits.HabitsRepository
import app.kalil.habits.InsightsLoader
import app.kalil.movement.MovementRepository
import app.kalil.ui.story.StoryScreen
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/** F18 (002 US-D8 #2, FR-D10): the Weekly Story — Monday, five cards, kind, manual, resumable. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class F18WeeklyStoryTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    // Monday 2026-11-09 06:30 Bangkok: the week 11-02…11-08 just ended.
    private val t = TestDb(Instant.parse("2026-11-08T23:30:00Z"))

    @After fun close() = t.close()

    private fun stories() = WeeklyStories(
        t.db,
        CoachContextLoader(
            t.db,
            FoodRepository(t.db, t.dayClock),
            HabitsRepository(t.db, t.dayClock),
            MovementRepository(t.db, t.dayClock),
            InsightsLoader(t.db, t.dayClock),
            FoodKnowledge(ctx),
            t.dayClock,
        ),
        WeeklySummary(
            t.db,
            CoachContextLoader(
                t.db,
                FoodRepository(t.db, t.dayClock),
                HabitsRepository(t.db, t.dayClock),
                MovementRepository(t.db, t.dayClock),
                InsightsLoader(t.db, t.dayClock),
                FoodKnowledge(ctx),
                t.dayClock,
            ),
            FakeAiProvider(),
            AiRateLimiter(),
            t.dayClock,
        ),
        t.dayClock,
    )

    private val good = WeeklyStats(6, 1980, 5, 120, 3, "3/3", 8400, -0.4)
    private val story = WeeklyStoryBuilder.build(StoryInput(LocalDate.of(2026, 11, 8), good, 3, 3, 0))

    @Test
    fun `F18_G1 Monday 06-30 - the week just ended becomes five stored cards, once`() = runTest {
        BackupSeed.seed(t.db)
        val row = stories().runIfDue()!!
        assertThat(row.weekStart).isEqualTo("2026-11-02")
        assertThat(WeeklyStories.parse(row)!!.cards).hasSize(5)
        assertThat(stories().runIfDue()).isNull() // stored once
        assertThat(t.db.weeklyStoryDao().all().count { it.weekStart == "2026-11-02" }).isEqualTo(1)
    }

    @Test
    fun `F18_B1 a week with under 3 logged days - the rough-week variant, kind copy, one small step`() = runTest {
        BackupSeed.seed(t.db) // one logged day that week
        val s = WeeklyStories.parse(stories().runIfDue()!!)!!
        assertThat(s.rough).isTrue()
        assertThat(s.cards.last()).isEqualTo(StoryCard.Focus(app.kalil.core.story.Focus.ONE_MEAL_A_DAY))
        compose.setContent { KalilTheme { StoryScreen(s, null, onClose = {}) } }
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("Every logged meal helps").assertIsDisplayed() // never "you missed…"
    }

    @Test
    fun `F18_M1 Claude's narrative missing - the cards are complete, it fills in when it arrives`() = runTest {
        BackupSeed.seed(t.db)
        val row = stories().runIfDue()!!
        assertThat(row.narrative).isNull()
        val msg = t.db.claudeMessageDao().all().first()
        t.db.claudeMessageDao().upsert(
            msg.copy(
                id = "story-msg",
                remoteId = "r-story",
                dedupeKey = "weekly-story-2026-11-02",
                bodyMd = "A steady week.",
            ),
        )
        stories().runIfDue()
        assertThat(t.db.weeklyStoryDao().all().single { it.weekStart == "2026-11-02" }.narrative)
            .isEqualTo("A steady week.")
    }

    @Test
    fun `F18_E2 no auto-advance - the first card stays, each card is one readable node`() {
        compose.setContent { KalilTheme { StoryScreen(story, null, onClose = {}) } }
        compose.mainClock.advanceTimeBy(30_000)
        compose.onNodeWithText("Logging was your strongest habit").assertIsDisplayed()
        compose.onNodeWithContentDescription("Card 1 of 5. Swipe to move.").assertExists()
    }

    @Test
    fun `F18_I1 process death mid-story - resumes on the same card`() {
        val restore = StateRestorationTester(compose)
        restore.setContent { KalilTheme { StoryScreen(story, null, onClose = {}) } }
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("How eating went").assertIsDisplayed()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("How eating went").assertIsDisplayed()
    }

    @Test
    fun `F18_E1 Hebrew - swiping toward the start moves forward (RTL mirrors the pager)`() {
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
            ) { KalilTheme { StoryScreen(story, null, onClose = {}) } }
        }
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithText("How eating went").assertIsDisplayed()
        assertThat(story.cards[1]).isInstanceOf(StoryCard.Calories::class.java)
    }
}
