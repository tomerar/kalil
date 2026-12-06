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

    private fun stories(x: TestDb = t) = WeeklyStories(
        x.db,
        CoachContextLoader(
            x.db,
            FoodRepository(x.db, x.dayClock),
            HabitsRepository(x.db, x.dayClock),
            MovementRepository(x.db, x.dayClock),
            InsightsLoader(x.db, x.dayClock),
            FoodKnowledge(ctx),
            x.dayClock,
        ),
        WeeklySummary(
            x.db,
            CoachContextLoader(
                x.db,
                FoodRepository(x.db, x.dayClock),
                HabitsRepository(x.db, x.dayClock),
                MovementRepository(x.db, x.dayClock),
                InsightsLoader(x.db, x.dayClock),
                FoodKnowledge(ctx),
                x.dayClock,
            ),
            x.dayClock,
        ),
        x.dayClock,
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

    /**
     * F18 R1 (added 1.9.1 finish): the phone was off on Monday morning — on the next start (Tuesday) the story of the
     * week just ended is built once, five cards, never twice across starts, and waits unseen for the status line.
     */
    @Test
    fun `F18_R1 Monday missed - built once on Tuesday's start, five cards, not again on the next start`() = runTest {
        val tue = TestDb(Instant.parse("2026-11-10T03:00:00Z")) // Tue 11-10 10:00 Bangkok
        try {
            BackupSeed.seed(tue.db)
            val row = stories(tue).runIfDue()!! // the first start since Sunday
            assertThat(row.weekStart).isEqualTo("2026-11-02")
            assertThat(WeeklyStories.parse(row)!!.cards).hasSize(5)
            assertThat(stories(tue).runIfDue()).isNull() // the next start: a new object, the same stored story
            val stored = tue.db.weeklyStoryDao().all().filter { it.weekStart == "2026-11-02" }
            assertThat(stored).hasSize(1)
            assertThat(stored.single().viewedAt).isNull() // home's status line offers an unseen story
        } finally {
            tue.close()
        }
    }

    /**
     * F18 U1 (added 1.9.1 finish): the first story ever. Installed on Thursday: on Monday there is no story about the
     * part-week before he started (never "rough" about days he wasn't here). After his first full week (two days
     * logged) the first story is the kind rough-week variant, never "you missed", each card one readable node; en + he.
     */
    private fun firstStory(kind: String, position: String, rtl: Boolean = false) = runTest {
        BackupSeed.seed(t.db)
        val profile = t.db.profileDao().get()!!
        t.db.profileDao().upsert(profile.copy(createdAt = Instant.parse("2026-11-05T02:00:00Z").toEpochMilli()))
        assertThat(stories().runIfDue()).isNull() // Mon 11-09: the week he installed in is not told
        val food = FoodRepository(t.db, t.dayClock)
        listOf("2026-11-10", "2026-11-11").forEach { day ->
            t.advance(24 * 60 * 60_000L)
            food.log(
                app.kalil.data.repo.LogRequest(
                    app.kalil.core.model.FoodSource.MANUAL,
                    listOf(
                        app.kalil.data.repo.NewItem(
                            "Soup",
                            300.0,
                            400.0,
                            20.0,
                            40.0,
                            10.0,
                            app.kalil.core.model.ItemOrigin.MANUAL,
                        ),
                    ),
                    app.kalil.core.model.MealSlot.LUNCH,
                    day = day,
                ),
            )
        }
        t.advance(5 * 24 * 60 * 60_000L) // Mon 11-16 06:30
        val row = stories().runIfDue()!!
        assertThat(row.weekStart).isEqualTo("2026-11-09")
        val s = WeeklyStories.parse(row)!!
        assertThat(s.rough).isTrue()
        assertThat(s.cards).hasSize(5)
        assertThat(t.db.weeklyStoryDao().all().filter { it.deletedAt == null }.map { it.weekStart })
            .doesNotContain("2026-11-02")
        compose.setContent { KalilTheme { StoryScreen(s, null, onClose = {}) } }
        compose.onNodeWithContentDescription(position).assertExists()
        compose.onRoot().performTouchInput { if (rtl) swipeRight() else swipeLeft() } // forward (RTL mirrors it)
        compose.waitForIdle()
        compose.onNodeWithText(kind).assertIsDisplayed()
    }

    @Test
    fun `F18_U1 the first story after a short first week - the kind variant, one node a card`() =
        firstStory("Every logged meal helps", "Card 1 of 5. Swipe to move.")

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi")
    fun `F18_U1 Hebrew - the first story after a short first week`() =
        firstStory("כל ארוחה שתיעדת עוזרת", "כרטיס 1 מתוך 5. החלק כדי לעבור.", rtl = true)
}
