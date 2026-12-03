package app.kalil.ui.today

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.reminders.MealWindow
import app.kalil.core.reminders.MoveSuggestion
import app.kalil.data.repo.NewItem
import app.kalil.habits.MealMoves
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.qa.FakeAlarms
import app.kalil.qa.FlowTest
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T418 "להזיז?" (US-L9, G14, FR-L12): his real lunch time (median of 14 days, MealTimeLearner) moves the lunch window
 * and its reminder in one tap; "keep it" isn't asked again for 14 days. Clock: Bangkok; BackupSeed lunch 12:30–14:00.
 */
@RunWith(AndroidJUnit4::class)
class T418MealMoveTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val bangkok = ZoneId.of("Asia/Bangkok")

    /** 010 FR-L30: a reminder channel that can't show is not armed — the window move is checked with them on. */
    @Before fun grant() = shadowOf(ctx).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    private fun at(day: Int, h: Int, m: Int = 0, month: Int = 11) =
        LocalDateTime.of(2026, month, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    private fun clockTo(millis: Long) = t.advance(millis - t.clock.millis())

    private fun moves(scope: CoroutineScope) = MealMoves(t.db, t.dayClock, settings(scope), habits)

    private suspend fun lunch(eatenAt: Long? = null) = food.log(
        FoodSource.MANUAL,
        listOf(NewItem("Lunch", 300.0, 500.0, 25.0, 0.0, 0.0, ItemOrigin.MANUAL)),
        MealSlot.LUNCH,
        eatenAt = eatenAt,
    )

    /** Seven lunches logged while eating, at 14:00, Oct 31 – Nov 6; now = Nov 7 15:00. */
    private suspend fun lunchesAt14() {
        BackupSeed.seed(t.db)
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) }
        clockTo(at(31, 14, month = 10))
        lunch()
        for (day in 1..6) {
            clockTo(at(day, 14))
            lunch()
        }
        clockTo(at(7, 15))
    }

    @Test
    fun `F27_G2 T418 G14 he eats lunch at 14-00 - move it moves the window and its reminder in one tap`() = runTest {
        lunchesAt14()
        val m = moves(backgroundScope)
        val s = m.suggestion()!!
        assertThat(s.slot).isEqualTo(MealSlot.LUNCH)
        assertThat(s.usualMin).isEqualTo(14 * 60)
        assertThat(s.suggested).isEqualTo(MealWindow(MealSlot.LUNCH, 14 * 60, 15 * 60 + 30))

        m.accept(s) // P10: one tap ("Move to 14:00")
        val window = t.db.mealWindowDao().all().single { it.mealSlot == MealSlot.LUNCH }
        assertThat(window.startMin to window.endMin).isEqualTo(14 * 60 to 15 * 60 + 30)
        assertThat(m.suggestion()).isNull()
        // The meal reminder follows the window: 15:30 + 45 min.
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock, c).rescheduleAll()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(7, 16, 15))
    }

    @Test
    fun `F27_R1 T418 G14 keep it - not asked about lunch again for 14 days`() = runTest {
        lunchesAt14()
        val settings = settings(backgroundScope)
        val m = MealMoves(t.db, t.dayClock, settings, habits)
        m.decline(MealSlot.LUNCH)
        assertThat(m.suggestion()).isNull()
        assertThat(t.db.mealWindowDao().all().single { it.mealSlot == MealSlot.LUNCH }.startMin).isEqualTo(12 * 60 + 30)
        settings.declineMealMove(MealSlot.LUNCH, t.clock.millis() - 15 * DAY_MS) // the "no" was 15 days ago
        assertThat(m.suggestion()?.slot).isEqualTo(MealSlot.LUNCH)
    }

    @Test
    fun `T418 B8 G14 copies and late logs teach nothing - no card from them`() = runTest {
        BackupSeed.seed(t.db)
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) }
        // Seven lunches at 14:00, each logged in the evening (more than 30 min later): not his eating time.
        for (day in 1..7) {
            clockTo(at(day, 20))
            lunch(eatenAt = at(day, 14))
        }
        assertThat(moves(backgroundScope).suggestion()).isNull()
    }

    @Test
    fun `T418 the Today card - Move to answers yes, Keep the time answers no`() {
        val lunch = MealWindow(MealSlot.LUNCH, 12 * 60 + 30, 14 * 60)
        val s = MoveSuggestion(MealSlot.LUNCH, 14 * 60, lunch, lunch.copy(startMin = 14 * 60, endMin = 15 * 60 + 30), 9)
        val answers = mutableListOf<Boolean>()
        compose.setContent { KalilTheme { MealMoveCard(s) { answers += it } } }
        compose.onNodeWithText("You usually eat lunch around", substring = true).assertExists() // FT-09
        compose.onNodeWithText("Move to", substring = true).performClick()
        compose.onNodeWithText("Keep the time").performClick()
        assertThat(answers).containsExactly(true, false).inOrder()
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60_000
    }
}
