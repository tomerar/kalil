package app.kalil.closeday

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.SkippedSlots
import app.kalil.core.habits.DefaultSchedule
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.AiStatus
import app.kalil.core.model.FoodSource
import app.kalil.core.model.ItemOrigin
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.GateDecision
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.ReminderConfigEntity
import app.kalil.data.repo.DayStatusRepository
import app.kalil.data.repo.LogRequest
import app.kalil.data.repo.NewItem
import app.kalil.data.repo.SnapRequest
import app.kalil.day.CloseDaySource
import app.kalil.food.LibraryRepository
import app.kalil.lifemode.LifeModeRepository
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.CloseDayPlanner
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.qa.FakeAlarms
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
 * T549 (FR-E10, FR-E11, A-6, A-9, SC-E5): the evening check on fake clocks, through the AlarmCoordinator and the gate.
 * TestDb: Sat 2026-11-07 13:00 Bangkok; default windows (breakfast 08:00–09:30, lunch 12:30–14:00, snack 16:30–17:30,
 * dinner 19:00–20:30; the dinner reminder would ring 21:15); defaults: close-day on at 21:00, quiet 22:30–07:00.
 */
@RunWith(AndroidJUnit4::class)
class F41CloseDayNotificationTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val days by lazy { DayStatusRepository(t.db.dayStatusDao(), t.dayClock) }
    private val library by lazy { LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock) }
    private val source by lazy { CloseDaySource(t.db, food, t.dayClock) }
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val today = "2026-11-07"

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

    private fun coordinator() = AlarmCoordinator.local(ctx, t.db, t.dayClock)

    /** The app's two food planners on one coordinator (as Hilt wires them). */
    private fun planners(c: AlarmCoordinator = coordinator()): Pair<CloseDayPlanner, ReminderScheduler> {
        val meals = ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }
        return CloseDayPlanner(ctx, t.db, reminders, t.dayClock, source, food, days, library, c) to meals
    }

    private fun planner() = planners().first

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    private fun goTo(h: Int, m: Int = 0) = t.advance(at(7, h, m) - t.clock.millis())

    private suspend fun eat(slot: MealSlot, kcal: Double = 500.0, day: String? = null) = food.log(
        LogRequest(
            FoodSource.MANUAL,
            listOf(NewItem("Meal", 300.0, kcal, 20.0, 50.0, 10.0, ItemOrigin.MANUAL)),
            slot,
            day = day,
        ),
    ).entryId

    private fun question(): Notification? = nm.getNotification(CloseDayPlanner.ID)

    private fun answer(): Notification? = nm.getNotification(CloseDayPlanner.ANSWER_ID)

    private fun titles(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    private fun undoIntent(n: Notification): Intent = shadowOf(n.actions.single().actionIntent).savedIntent

    private suspend fun state() = t.db.dayStatusDao().byDay(today)

    private suspend fun skipped() = SkippedSlots.decode(state()?.skippedSlots.orEmpty())

    private suspend fun live(day: String = today) = food.observeDay(day).first()

    @Test
    fun `F41_G1 21-00 lunch and dinner open - the question, its three actions, the sheet's close takes it away`() =
        runTest {
            eat(MealSlot.BREAKFAST)
            goTo(21)
            val c = coordinator()
            val (p, _) = planners(c)
            assertThat(p.show()).isTrue()
            val n = question()!!
            assertThat(n.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Close the day?")
            assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("Missing: Lunch, Dinner")
            assertThat(titles(n)).containsExactly("Close the day", "Didn't eat more", "Later").inOrder()
            // The tap opens Today's sheet for this logical day (FR-E04).
            val open = shadowOf(n.contentIntent).savedIntent
            assertThat(open.action).isEqualTo(CloseDayPlanner.ACTION_OPEN)
            assertThat(open.getStringExtra(CloseDayPlanner.EXTRA_DAY)).isEqualTo(today)
            // The sheet closes the day (its one writer) → the re-check takes the question away.
            days.setState(today, DayStateKind.PARTIAL)
            c.recompute()
            assertThat(question()).isNull()
        }

    @Test
    fun `F41_G2 only dinner open - known, About regular, Didn't eat - skip in 1 tap with Undo for 10 min`() = runTest {
        eat(MealSlot.DINNER, 520.0, day = "2026-11-06")
        eat(MealSlot.BREAKFAST)
        eat(MealSlot.LUNCH)
        goTo(21)
        val p = planner()
        p.show()
        assertThat(titles(question()!!)).containsExactly("Same as yesterday · 520", "About: regular", "I didn't eat")
            .inOrder()
        p.skip(MealSlot.DINNER) // „לא אכלתי“: one tap
        assertThat(skipped()).containsExactly(MealSlot.DINNER)
        assertThat(question()).isNull()
        val a = answer()!!
        assertThat(a.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Marked: didn't eat Dinner")
        assertThat(a.timeoutAfter).isEqualTo(ReminderScheduler.UNDO_ANSWER_TIMEOUT_MS)
        assertThat(titles(a)).containsExactly("Undo")
        p.undo(undoIntent(a))
        assertThat(skipped()).isEmpty()
        assertThat(answer()).isNull()
    }

    @Test
    fun `F41_G2 B7 known meal and About regular - once per firing, Undo by ids`() = runTest {
        eat(MealSlot.DINNER, 520.0, day = "2026-11-06")
        eat(MealSlot.BREAKFAST)
        eat(MealSlot.LUNCH)
        goTo(21)
        val p = planner()
        p.known(MealSlot.DINNER, "firing-1")
        p.known(MealSlot.DINNER, "firing-1") // a double tap / a redelivered broadcast
        val copies = live().filter { it.entry.mealSlot == MealSlot.DINNER }
        assertThat(copies).hasSize(1)
        assertThat(copies.single().items.sumOf { it.kcal }).isEqualTo(520.0)
        p.undo(undoIntent(answer()!!))
        assertThat(live().none { it.entry.mealSlot == MealSlot.DINNER }).isTrue()

        p.regular(MealSlot.DINNER, "firing-2")
        p.regular(MealSlot.DINNER, "firing-2")
        val estimate = live().single { it.entry.mealSlot == MealSlot.DINNER }
        assertThat(estimate.entry.source).isEqualTo(FoodSource.ESTIMATE)
        assertThat(estimate.items.single().name).isEqualTo("Dinner · regular (estimate)")
        assertThat(answer()!!.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Logged: Dinner · Regular")
        p.undo(undoIntent(answer()!!))
        assertThat(live().none { it.entry.mealSlot == MealSlot.DINNER }).isTrue()
    }

    @Test
    fun `F41_G4 D8-02 A-2 Same as yesterday from the notification - a 21-30 lunch lands at 13-15, before a cut-off`() =
        runTest {
            food.log(
                LogRequest(
                    FoodSource.MANUAL,
                    listOf(NewItem("Meal", 300.0, 520.0, 20.0, 50.0, 10.0, ItemOrigin.MANUAL)),
                    MealSlot.LUNCH,
                    eatenAt = at(6, 21, 30),
                ),
            )
            eat(MealSlot.BREAKFAST)
            eat(MealSlot.DINNER)
            goTo(21)
            val p = planner()
            p.known(MealSlot.LUNCH, "firing-1")
            val copy = live().single { it.entry.mealSlot == MealSlot.LUNCH }
            assertThat(copy.entry.copiedFromId).isNotNull()
            assertThat(copy.entry.loggedAt).isEqualTo(at(7, 13, 15))
            assertThat(copy.entry.loggedAt).isLessThan(at(7, 20)) // a 20:00 cut-off fast is not broken
        }

    @Test
    fun `F41_B1 nothing open and no photos at 21-00 - nothing posted`() = runTest {
        listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER).forEach { eat(it) }
        goTo(21)
        assertThat(planner().show()).isFalse()
        assertThat(question()).isNull()
    }

    @Test
    fun `F41_B2 the day was closed at 20-40 - nothing at 21-00`() = runTest {
        goTo(20, 40)
        days.setState(today, DayStateKind.PARTIAL)
        goTo(21)
        assertThat(planner().show()).isFalse()
    }

    @Test
    fun `F41_B3 Sick rests from it, Travel still gets it`() = runTest {
        val modes = LifeModeRepository(t.db, t.dayClock)
        modes.set(LifeMode.SICK)
        goTo(21)
        val p = planner()
        assertThat(p.show()).isFalse()
        modes.set(LifeMode.TRAVEL)
        assertThat(p.show()).isTrue()
    }

    @Test
    fun `F41_M1 SC-E5 close-day on - the dinner reminder is not armed, off - it is again`() = runTest {
        goTo(19)
        val (_, meals) = planners()
        meals.rescheduleAll()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(8, 10, 15)) // tomorrow's breakfast, not 21:15
        assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 21))
        val setting = reminders.all().single { it.type == ReminderType.CLOSE_DAY }
        reminders.save(setting.copy(enabled = false))
        meals.rescheduleAll()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(7, 21, 15))
        assertThat(FakeAlarms.keys()).doesNotContainKey("CLOSE_DAY")
    }

    @Test
    fun `F41_M2 an evening from 19-00 to quiet hours with defaults - exactly one food notification`() = runTest {
        goTo(19)
        val c = coordinator()
        planners(c)
        c.recompute()
        // Walk the evening: each armed food alarm that comes before 22:30 goes off.
        var posts = 0
        while (true) {
            val next = FakeAlarms.keys().filterKeys { it == "MEAL" || it == "CLOSE_DAY" }
                .filterValues { it < at(7, 22, 30) }.minByOrNull { it.value } ?: break
            t.advance(next.value - t.clock.millis())
            c.onAlarm(next.key)
            posts = nm.allNotifications.count { it.channelId == ReminderScheduler.CHANNEL_MEALS }
        }
        assertThat(posts).isEqualTo(1)
        assertThat(question()).isNotNull()
    }

    @Test
    fun `F41_M3 Didn't eat more - both open meals skipped, the photo stays pending, no state, Undo restores both`() =
        runTest {
            eat(MealSlot.BREAKFAST)
            food.snap(SnapRequest("snap-1", "photos/p.jpg", MealSlot.SNACK))
            goTo(21)
            val p = planner()
            p.show()
            assertThat(titles(question()!!)).containsExactly("Close the day", "Didn't eat more", "Later").inOrder()
            p.skip(null)
            assertThat(skipped()).containsExactly(MealSlot.LUNCH, MealSlot.DINNER)
            assertThat(state()!!.state).isNull()
            assertThat(live().single { it.entry.id == "snap-1" }.entry.aiStatus).isEqualTo(AiStatus.PENDING)
            p.undo(undoIntent(answer()!!))
            assertThat(skipped()).isEmpty()
        }

    @Test
    fun `F41_E1 close-day at 23-00 with quiet hours from 22-30 rings at 22-00`() = runTest {
        val setting = reminders.all().single { it.type == ReminderType.CLOSE_DAY }
        reminders.save(setting.copy(schedule = ReminderSchedule.Daily(23 * 60)))
        val c = coordinator()
        planners(c)
        c.recompute()
        assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 22))
    }

    @Test
    fun `F41_E6 R1 a 1-6 upgrade with his own quiet hours 20-30 to 06-30 and no CLOSE_DAY row - rings at 20-00`() =
        runTest {
            val now = t.clock.millis()
            listOf(ReminderType.WATER, ReminderType.MEAL, ReminderType.WEIGH_IN).forEach { type ->
                t.db.reminderConfigDao().upsert(
                    ReminderConfigEntity(
                        "r-${type.name}",
                        now,
                        now,
                        null,
                        type,
                        true,
                        ReminderRepository.encode(ReminderRepository.default(type).schedule),
                        20 * 60 + 30,
                        6 * 60 + 30,
                    ),
                )
            }
            val closeDay = reminders.all().single { it.type == ReminderType.CLOSE_DAY }
            assertThat(closeDay.quiet).isEqualTo(reminders.quietHours())
            assertThat(reminders.closeDayMinute()).isEqualTo(20 * 60)
            val c = coordinator()
            planners(c)
            c.recompute()
            assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 20))
            // At 20:00 the gate posts it (not dropped inside his real quiet hours).
            goTo(20)
            assertThat(planner().show()).isTrue()
        }

    @Test
    fun `F41_E2 F11_M1 A-6 close-day posted at 21-00 - the weekly summary due 21-05 waits until 21-30`() = runTest {
        goTo(21)
        val c = coordinator()
        val p = planners(c).first
        assertThat(p.show()).isTrue()
        goTo(21, 5)
        assertThat(c.decide(NotificationKind.WEEKLY_SUMMARY)).isEqualTo(GateDecision.HoldUntil(at(7, 21, 30)))
        // 20:45, before close-day rang: the summary waits for it (minute + 1).
        t.advance(at(8, 20, 45) - t.clock.millis())
        assertThat(c.decide(NotificationKind.WEEKLY_SUMMARY)).isEqualTo(GateDecision.HoldUntil(at(8, 21, 1)))
    }

    @Test
    fun `F41_I2 a reboot at 20-50 re-arms 21-00`() = runTest {
        goTo(20, 50)
        val before = coordinator()
        planners(before)
        before.recompute()
        assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 21))
        val alarms = ctx.getSystemService(android.app.AlarmManager::class.java)
        shadowOf(alarms).scheduledAlarms.toList().forEach { a -> a.operation?.let { alarms.cancel(it) } }
        assertThat(FakeAlarms.keys()).doesNotContainKey("CLOSE_DAY")
        // After the reboot: a new coordinator and planners from saved state only.
        val c = coordinator()
        planners(c)
        c.recompute()
        assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 21))
    }

    @Test
    fun `F41_R2 Later - back at 21-30 on the same logical day`() = runTest {
        goTo(21)
        val c = coordinator()
        val p = planners(c).first
        p.show()
        p.later()
        assertThat(question()).isNull()
        assertThat(FakeAlarms.keys().filterKeys { it.startsWith("CLOSE_DAY") }.values).contains(at(7, 21, 30))
        assertThat(c.ledger.read().nudges(AlarmChannel.CLOSE_DAY)).containsExactly(at(7, 21))
    }

    @Test
    fun `F47_M2 the close-day question and a daily dose at 21_00 - both post, neither absorbs the other`() = runTest {
        eat(MealSlot.BREAKFAST)
        val c = coordinator()
        val (p, _) = planners(c)
        val med = app.kalil.med.MedicationRepository(t.db, t.dayClock)
        app.kalil.med.testModuleState(ctx, t).setEnabled(true)
        med.markIntroSeen()
        med.saveMedication(
            app.kalil.med.MedDraft(
                "Example pill",
                app.kalil.core.med.MedForm.PILL,
                app.kalil.core.med.MedSchedule.DAILY,
                null,
                21 * 60,
                "as prescribed",
            ),
        )
        app.kalil.notify.MedAlarmPlanner(ctx, t.db, t.dayClock, app.kalil.data.testLocal(), c)
        c.recompute()
        assertThat(FakeAlarms.keys()["CLOSE_DAY"]).isEqualTo(at(7, 21))
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(7, 21))
        goTo(21)
        c.fireNow(AlarmChannel.CLOSE_DAY)
        c.fireNow(AlarmChannel.MED_DOSE)
        assertThat(question()).isNotNull()
        assertThat(question()!!.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            .isEqualTo("Missing: Lunch, Dinner") // the close-day rules unchanged by the dose
        assertThat(nm.getNotification(app.kalil.notify.MedAlarmPlanner.doseId(0))).isNotNull()
        assertThat(p).isNotNull()
    }

    @Test
    @Suppress("MaxLineLength", "ktlint:standard:max-line-length") // the name is cited verbatim in ops/qa/bugs.md
    fun `F41_B4 BUG-182 FR-L52 a foreign or malformed close-day intent opens no sheet - only Kalil's own day is kept`() =
        runTest {
            eat(MealSlot.BREAKFAST)
            goTo(21)
            assertThat(planner().show()).isTrue()
            // Kalil's own tap keeps its logical day.
            val own = shadowOf(question()!!.contentIntent).savedIntent
            assertThat(CloseDayPlanner.requestedDay(ctx, own)).isEqualTo(today)
            // `am start -a app.kalil.CLOSE_DAY --es day x` (and a well-formed day from another app): no day, no sheet.
            val foreign = Intent(CloseDayPlanner.ACTION_OPEN).putExtra(CloseDayPlanner.EXTRA_DAY, "x")
            assertThat(CloseDayPlanner.requestedDay(ctx, foreign)).isNull()
            assertThat(CloseDayPlanner.requestedDay(ctx, Intent(foreign).putExtra(CloseDayPlanner.EXTRA_DAY, today)))
                .isNull()
            // Even a stamped intent whose day is not a date, and a bad saved state, read as no day.
            val stampedBad = app.kalil.diagnostics.InternalIntents.stamp(ctx, Intent(foreign))
            assertThat(CloseDayPlanner.requestedDay(ctx, stampedBad)).isNull()
            assertThat(CloseDayPlanner.validDay("x")).isNull()
            assertThat(CloseDayPlanner.validDay(null)).isNull()
            assertThat(CloseDayPlanner.validDay(today)).isEqualTo(today)
        }
}
