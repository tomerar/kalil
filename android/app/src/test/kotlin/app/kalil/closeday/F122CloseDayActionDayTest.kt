package app.kalil.closeday

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.SkippedSlots
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.day.CloseDaySource
import app.kalil.food.LibraryRepository
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.CloseDayPlanner
import app.kalil.notify.ReminderRepository
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * F1-22 (H2-7, H5-4): the evening check is about the day it was posted for. Its actions tapped after the day start
 * (04:00) still act on that day — never on the new day he hasn't eaten in yet.
 */
@RunWith(AndroidJUnit4::class)
class F122CloseDayActionDayTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val days by lazy { DayStatusRepository(t.db.dayStatusDao(), t.dayClock) }
    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }
    private val source by lazy { CloseDaySource(t.db, food, t.dayClock) }
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val bangkok = ZoneId.of("Asia/Bangkok")

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val now = t.clock.millis()
        kotlinx.coroutines.runBlocking {
            t.db.mealWindowDao().upsertAll(
                DefaultSchedule.mealWindows.map {
                    MealWindowEntity(it.slot.name, now, now, null, it.slot.name, it.slot, it.startMin, it.endMin)
                },
            )
        }
    }

    private fun planner(): CloseDayPlanner {
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        return CloseDayPlanner(ctx, t.db, reminders, t.dayClock, source, food, days, library, c)
    }

    private fun goTo(day: Int, h: Int) =
        t.advance(LocalDateTime.of(2026, 11, day, h, 0).atZone(bangkok).toInstant().toEpochMilli() - t.clock.millis())

    private suspend fun eat(slot: MealSlot, kcal: Double, day: String) = food.log(
        LogRequest(
            FoodSource.MANUAL,
            listOf(NewItem("Meal", 300.0, kcal, 20.0, 50.0, 10.0, ItemOrigin.MANUAL)),
            slot,
            day = day,
        ),
    )

    private fun action(title: String): Intent = shadowOf(
        nm.getNotification(CloseDayPlanner.ID)!!.actions.single { it.title.toString() == title }.actionIntent,
    ).savedIntent

    private suspend fun skipped(day: String) =
        SkippedSlots.decode(t.db.dayStatusDao().byDay(day)?.skippedSlots.orEmpty())

    @Test
    fun `F1-22 I didn't eat tapped after 04-00 marks the evening's day, not the new one`() = runTest {
        eat(MealSlot.BREAKFAST, 400.0, "2026-11-07")
        eat(MealSlot.LUNCH, 600.0, "2026-11-07")
        goTo(7, 21)
        val p = planner()
        assertThat(p.show()).isTrue()
        val didntEat = action("I didn't eat")
        goTo(8, 6) // the next morning, before he opens the phone's notifications
        p.handle(didntEat)
        assertThat(skipped("2026-11-07")).containsExactly(MealSlot.DINNER)
        assertThat(skipped("2026-11-08")).isEmpty()
    }

    @Test
    fun `F1-22 About regular tapped after 04-00 logs the estimate on the evening's day`() = runTest {
        eat(MealSlot.BREAKFAST, 400.0, "2026-11-07")
        eat(MealSlot.LUNCH, 600.0, "2026-11-07")
        goTo(7, 21)
        val p = planner()
        p.show()
        val regular = action("About: regular")
        goTo(8, 6)
        p.handle(regular)
        assertThat(food.observeDay("2026-11-08").first()).isEmpty()
        assertThat(food.observeDay("2026-11-07").first().map { it.entry.mealSlot }).contains(MealSlot.DINNER)
    }
}
