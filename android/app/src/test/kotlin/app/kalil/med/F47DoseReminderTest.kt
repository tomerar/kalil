package app.kalil.med

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.layout.LifeMode
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.testLocal
import app.kalil.lifemode.LifeModeRepository
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.MedActions
import app.kalil.notify.MedAlarmPlanner
import app.kalil.qa.FakeAlarms
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 009 T563 (FR-RX14…RX17, RX61; A-3, A-4; SC-RX6): dose and task reminders on a fake clock through the coordinator and
 * the gate. TestDb: Sat 2026-11-07 13:00 Bangkok; quiet 22:30–07:00 (defaults). Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class F47DoseReminderTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val local = testLocal()
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private lateinit var c: AlarmCoordinator
    private lateinit var planner: MedAlarmPlanner

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        planner = MedAlarmPlanner(ctx, t.db, t.dayClock, local, c)
        kotlinx.coroutines.runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            repo.markIntroSeen()
        }
    }

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    private fun goTo(day: Int, h: Int, m: Int = 0) = t.advance(at(day, h, m) - t.clock.millis())

    private suspend fun weekly(name: String = "Example injection", time: Int = 18 * 60, weekday: Int = 4) =
        (
            repo.saveMedication(MedDraft(name, MedForm.INJECTION, MedSchedule.WEEKLY, weekday, time, "as prescribed"))
                as MedSave.Saved
        ).id

    private suspend fun daily(name: String = "Example pill", time: Int = 8 * 60) =
        (
            repo.saveMedication(MedDraft(name, MedForm.PILL, MedSchedule.DAILY, null, time, "as prescribed"))
                as MedSave.Saved
        ).id

    private fun dose(slot: Int = 0): Notification? = nm.getNotification(MedAlarmPlanner.doseId(slot))

    /** R3: a task's notification is (its own tag, the task id) — never shared with another task. */
    private fun task(
        id: String,
    ): Notification? = nm.getNotification(MedAlarmPlanner.taskTag(id), MedAlarmPlanner.TASK_ID)

    private fun act(n: Notification, i: Int) =
        kotlinx.coroutines.runBlocking {
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[i].actionIntent).savedIntent)
        }

    private fun clearAll() = ctx.getSystemService(NotificationManager::class.java).cancelAll()

    private fun title(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun actions(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    private suspend fun fire(channel: AlarmChannel) = c.fireNow(channel)

    @Test
    fun `F47_G1 F47_R1 a weekly dose - armed, posts private with Taken and Later, the site, Undo`() =
        runTest {
            weekly()
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18)) // Thursday 18:00
            goTo(12, 18)
            fire(AlarmChannel.MED_DOSE)
            val n = dose()!!
            assertThat(title(n)).contains("Time for your medication")
            assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).contains("as prescribed")
            assertThat(actions(n)).containsExactly("Taken", "Later").inOrder()
            assertThat(n.visibility).isEqualTo(Notification.VISIBILITY_PRIVATE)
            assertThat(n.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
                .isEqualTo("Reminder from Kalil")
            assertThat(n.channelId).isEqualTo(ModuleState.CHANNEL)
            // Taken from the notification: one row, the suggested site, „Saved · 18:00 · Abdomen right“ with Undo.
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[0].actionIntent).savedIntent)
            val row = repo.doses().single()
            assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
            assertThat(row.site).isEqualTo(app.kalil.core.med.InjectionSite.ABDOMEN_R)
            val answer = nm.getNotification(MedAlarmPlanner.answerId(0))!!
            assertThat(title(answer)).contains("Saved · 18:00 · Abdomen right")
            assertThat(dose()).isNull()
            // A second „Taken“ (an old notification) is refused — never a double log (R52).
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[0].actionIntent).savedIntent)
            assertThat(repo.doses()).hasSize(1)
            assertThat(title(nm.getNotification(MedAlarmPlanner.answerId(0))!!)).contains("Already marked at 18:00")
            // Nothing after „Taken“: no follow-up armed for this due.
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isNotEqualTo(at(12, 20))
            // Undo by row id: the row is gone, the follow-up is back.
            MedActions(ctx, t.db, t.dayClock, c, local)
                .handle(shadowOf(answer.actions.orEmpty().first().actionIntent).savedIntent)
            assertThat(repo.doses()).isEmpty()
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(12, 20)) // F47_R1: the follow-up re-planned
        }

    @Test
    fun `F47_M1 the dose rings in Sick, Travel and Break (NC-7 a)`() = runTest {
        weekly()
        for (mode in listOf(LifeMode.SICK, LifeMode.TRAVEL, LifeMode.BREAK)) {
            LifeModeRepository(t.db, t.dayClock).set(mode)
            ctx.getSystemService(NotificationManager::class.java).cancelAll()
            goTo(12, 18)
            c.recompute()
            fire(AlarmChannel.MED_DOSE)
            assertThat(dose()).isNotNull()
        }
    }

    @Test
    fun `A-4 a 23_00 dose rings inside quiet hours, the 01_00 follow-up does not, never a third`() = runTest {
        weekly(time = 23 * 60)
        c.recompute()
        goTo(12, 23)
        fire(AlarmChannel.MED_DOSE)
        assertThat(dose()).isNotNull()
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(13, 1))
        goTo(13, 1)
        fire(AlarmChannel.MED_FOLLOW_UP)
        assertThat(dose()).isNull() // the card covers it; never wakes him for a question
    }

    @Test
    fun `F47_B2 one follow-up 2 h later with Taken and Not now, then nothing more for that due`() = runTest {
        weekly()
        c.recompute()
        goTo(12, 18)
        fire(AlarmChannel.MED_DOSE)
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(12, 20))
        goTo(12, 20)
        fire(AlarmChannel.MED_FOLLOW_UP)
        val n = dose()!!
        assertThat(title(n)).isEqualTo("Not marked yet — did you take ⁨Example injection⁩?")
        assertThat(actions(n)).containsExactly("Taken", "Not now").inOrder()
        c.recompute()
        // The next follow-up is next week's, never a third for this due.
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(19, 20))
    }

    @Test
    fun `A-3 two medications due at the same minute - two posts, each with its own id`() = runTest {
        weekly(time = 8 * 60, weekday = 7) // Sunday 08:00
        daily(time = 8 * 60)
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 8))
        goTo(8, 8)
        fire(AlarmChannel.MED_DOSE)
        assertThat(dose(0)).isNotNull()
        assertThat(dose(1)).isNotNull()
    }

    @Test
    fun `F47_R2 Later - 30 minutes, at most 3 times`() = runTest {
        daily(time = 9 * 60)
        c.recompute()
        goTo(8, 9)
        fire(AlarmChannel.MED_DOSE)
        repeat(3) { i ->
            val n = dose()!!
            assertThat(actions(n)).contains("Later")
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[1].actionIntent).savedIntent)
            assertThat(dose()).isNull()
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(t.clock.millis() + 30 * 60_000L)
            t.advance(30 * 60_000L)
            fire(AlarmChannel.MED_DOSE)
            com.google.common.truth.Truth.assertWithMessage("later #${i + 1}").that(dose()).isNotNull()
        }
        assertThat(actions(dose()!!)).containsExactly("Taken") // a fourth Later is not offered
    }

    @Test
    fun `F46_B1 module off - nothing armed, nothing posted`() = runTest {
        weekly()
        testModuleState(ctx, t).setEnabled(false)
        c.recompute()
        assertThat(FakeAlarms.keys().keys.filter { it.startsWith("MED_") }).isEmpty()
        goTo(12, 18)
        planner.fire(AlarmChannel.MED_DOSE, app.kalil.notify.FireContext(at(12, 18), at(12, 18)))
        assertThat(dose()).isNull()
    }

    @Test
    fun `A-2 an answer from the card, another device or a restore takes the reminder away`() = runTest {
        weekly()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18))
        repo.answer(repo.medications().single().id, LocalDate.parse("2026-11-12"), at(12, 18), DoseStatus.SKIPPED)
        goTo(12, 18)
        fire(AlarmChannel.MED_DOSE) // the alarm armed before the answer still goes off: re-checked, nothing posts
        assertThat(dose()).isNull()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(19, 18)) // next week's
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(19, 20))
    }

    @Test
    fun `F51_B2 F51_R1 a task reminder at 06_00 rings at 07_00, Done with Undo, not again for a passed time`() =
        runTest {
            val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10")
                .copy(remindDaysBefore = 0, remindAtMin = 6 * 60, repeatMonths = 3)
            repo.saveTask(task)
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_TASK"]).isEqualTo(at(10, 7))
            goTo(10, 7)
            fire(AlarmChannel.MED_TASK)
            val n = task(task.id)!!
            assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("Blood test · today")
            assertThat(actions(n)).containsExactly("Done", "Tomorrow").inOrder()
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[0].actionIntent).savedIntent)
            val tasks = repo.tasks()
            assertThat(tasks.single { it.id == task.id }.doneAt).isNotNull()
            assertThat(tasks.single { it.id != task.id }.dueDay).isEqualTo("2027-02-10") // the repeat
            val undo = task(task.id)!!
            MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(undo.actions[0].actionIntent).savedIntent)
            assertThat(repo.tasks().map { it.id }).containsExactly(task.id) // Undo removes both changes
            assertThat(repo.tasks().single().doneAt).isNull()
            // F51_R1: open again, but its reminder time has passed — nothing re-posted.
            ctx.getSystemService(NotificationManager::class.java).cancelAll()
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_TASK"]).isNull() // nothing re-armed for 07:00
            t.advance(5 * 60_000L)
            fire(AlarmChannel.MED_TASK) // any later firing finds nothing due
            assertThat(task(task.id)).isNull()
        }

    @Test
    fun `F52_D2 a follow-up reminder offers Prepare a summary, which opens the summary`() =
        runTest {
            val task = repo.newTask(
                MedTaskKind.FOLLOW_UP,
                "2026-11-10",
            ).copy(remindDaysBefore = 1, remindAtMin = 9 * 60)
            repo.saveTask(task)
            c.recompute()
            goTo(9, 9)
            fire(AlarmChannel.MED_TASK)
            val n = task(task.id)!!
            assertThat(actions(n)).containsExactly("Done", "Tomorrow", "Prepare a summary").inOrder()
            val open = shadowOf(n.actions[2].actionIntent).savedIntent
            assertThat(open.getBooleanExtra(app.kalil.ui.navigation.SettingsLinks.EXTRA_MED_SUMMARY, false)).isTrue()
            assertThat(repo.settings()!!.summaryOffers.split(',')).contains("task:${task.id}") // D9-05: recorded
            val blood = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10").copy(
                remindDaysBefore = 1,
                remindAtMin =
                    9 * 60,
            )
            repo.saveTask(blood)
            c.recompute()
            fire(AlarmChannel.MED_TASK)
            assertThat(
                actions(task(blood.id)!!),
            ).doesNotContain("Prepare a summary")
        }

    /** A reboot: every alarm is gone; the database and the ledger stay (F28's pattern). */
    private fun reboot() {
        val am = ctx.getSystemService(android.app.AlarmManager::class.java)
        shadowOf(am).scheduledAlarms.mapNotNull { it.operation }.forEach { am.cancel(it) }
    }

    @Test
    fun `F47_I1 a reboot at 17_50 re-arms 18_00, phone off over the dose - one catch-up, never two`() = runTest {
        weekly()
        c.recompute()
        goTo(12, 17, 50)
        reboot()
        val after = AlarmCoordinator.local(ctx, t.db, t.dayClock) // the new process (an update does the same)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, after)
        after.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18))
        // Off 17:55–19:00: the 18:00 dose is caught up once on boot.
        goTo(12, 17, 55)
        reboot()
        goTo(12, 19)
        val booted = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, booted)
        booted.recompute()
        val due = FakeAlarms.keys().filterValues { it <= t.clock.millis() }.keys.filter { it.startsWith("MED_") }
        due.forEach { booted.onAlarm(it) }
        assertThat(dose()).isNotNull()
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        booted.recompute()
        FakeAlarms.keys().filterValues { it <= t.clock.millis() }.keys.filter { it.startsWith("MED_DOSE") }
            .forEach { booted.onAlarm(it) }
        assertThat(dose()).isNull() // never a second post for that due
    }

    @Test
    fun `F51_B1 a task done before its reminder - nothing armed, nothing posts`() = runTest {
        val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        repo.saveTask(task)
        repo.setDone(task.id, true)
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_TASK"]).isNull()
        goTo(10, 9)
        fire(AlarmChannel.MED_TASK)
        assertThat(task(task.id)).isNull()
    }

    @Test
    fun `F51_E2 F51_I1 Sick mode keeps the task reminder, and a reboot re-arms it`() = runTest {
        val task = repo.newTask(MedTaskKind.RENEWAL, "2026-11-10").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        repo.saveTask(task)
        LifeModeRepository(t.db, t.dayClock).set(LifeMode.SICK)
        c.recompute()
        reboot()
        assertThat(FakeAlarms.keys()["MED_TASK"]).isNull()
        val after = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, after)
        after.recompute()
        assertThat(FakeAlarms.keys()["MED_TASK"]).isEqualTo(at(10, 9))
        goTo(10, 9)
        after.fireNow(AlarmChannel.MED_TASK)
        assertThat(task(task.id)).isNotNull()
    }

    @Test
    fun `R1 a Later that comes due with another medication's dose - both are posted (A-3)`() = runTest {
        daily("Sample tablet", time = 7 * 60 + 30) // slot 0
        daily("Example pill", time = 8 * 60) // slot 1
        c.recompute()
        goTo(8, 7, 30)
        fire(AlarmChannel.MED_DOSE)
        t.advance(10_000L)
        act(dose(0)!!, 1) // „Later“ at 07:30:10 → due 08:00:10
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 8))
        goTo(8, 8)
        t.advance(20_000L) // the 08:00 alarm is delivered late, after the Later came due
        clearAll()
        fire(AlarmChannel.MED_DOSE)
        assertThat(dose(0)).isNotNull() // the Later
        assertThat(dose(1)).isNotNull() // and the dose the alarm was armed for — never lost
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(9, 7, 30))
    }

    @Test
    fun `R4 no follow-up while a Later is pending past it (FR-RX15)`() = runTest {
        daily(time = 8 * 60)
        c.recompute()
        goTo(8, 8)
        fire(AlarmChannel.MED_DOSE)
        goTo(8, 9, 45)
        act(dose()!!, 1) // „Later“ → 10:15, past the 10:00 follow-up
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isNotEqualTo(at(8, 10))
        clearAll()
        goTo(8, 10)
        planner.fire(AlarmChannel.MED_FOLLOW_UP, app.kalil.notify.FireContext(at(8, 10), at(8, 10)))
        assertThat(dose()).isNull() // an old armed follow-up finds the Later and stays quiet
        goTo(8, 10, 15)
        fire(AlarmChannel.MED_DOSE)
        assertThat(title(dose()!!)).contains("Time for your medication") // the Later he asked for
    }

    @Test
    fun `A-3 08_00 and 20_00 - both arm in turn`() = runTest {
        daily("Sample tablet", time = 8 * 60)
        daily("Example pill", time = 20 * 60)
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(7, 20)) // 13:00 now: tonight's first
        goTo(7, 20)
        fire(AlarmChannel.MED_DOSE)
        assertThat(dose(1)).isNotNull()
        assertThat(dose(0)).isNull()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 8))
        clearAll()
        goTo(8, 8)
        fire(AlarmChannel.MED_DOSE)
        assertThat(dose(0)).isNotNull()
        assertThat(dose(1)).isNull()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 20))
    }

    @Test
    fun `A-3 a task at 09_00 after a missed 08_00 dose - the dose still catches up`() = runTest {
        daily(time = 8 * 60)
        repo.saveTask(
            repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-08").copy(remindDaysBefore = 0, remindAtMin = 9 * 60),
        )
        c.recompute()
        goTo(8, 7, 55)
        reboot() // off over both
        goTo(8, 9, 30)
        val booted = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, booted)
        booted.recompute()
        FakeAlarms.keys().filterValues { it <= t.clock.millis() }.keys.filter { it.startsWith("MED_") }
            .forEach { booted.onAlarm(it) }
        assertThat(dose()).isNotNull()
        assertThat(nm.allNotifications.map { it.extras.getCharSequence(Notification.EXTRA_TEXT).toString() })
            .contains("Blood test · today")
    }

    @Test
    fun `F54_R1 A-2 a dose answered in one zone - after a zone change no reminder for that due`() = runTest {
        weekly() // Thursday 18:00
        c.recompute()
        goTo(12, 18)
        fire(AlarmChannel.MED_DOSE)
        act(dose()!!, 0) // Taken (Bangkok)
        clearAll()
        t.moveTo(ZoneId.of("Europe/London")) // 11:00 Thursday in London: 18:00 London is still ahead
        c.recompute()
        val london = ZoneId.of("Europe/London")
        val next = LocalDateTime.of(2026, 11, 19, 18, 0).atZone(london).toInstant().toEpochMilli()
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(next) // next Thursday, never this one again
        t.advance(LocalDateTime.of(2026, 11, 12, 18, 0).atZone(london).toInstant().toEpochMilli() - t.clock.millis())
        planner.fire(AlarmChannel.MED_DOSE, app.kalil.notify.FireContext(t.clock.millis(), t.clock.millis()))
        assertThat(dose()).isNull()
    }

    @Test
    fun `R2 Tomorrow tapped in quiet hours rings at quiet end, never dropped`() = runTest {
        val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-09").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        repo.saveTask(task)
        c.recompute()
        goTo(9, 9)
        fire(AlarmChannel.MED_TASK)
        val n = task(task.id)!!
        goTo(9, 23, 10) // he sees it late, inside quiet hours (22:30–07:00)
        act(n, 1) // „Tomorrow“ → tomorrow 23:10 is quiet → 07:00 the morning after
        assertThat(task(task.id)).isNull()
        assertThat(FakeAlarms.keys()["MED_TASK"]).isEqualTo(at(11, 7))
        goTo(11, 7)
        fire(AlarmChannel.MED_TASK)
        assertThat(task(task.id)).isNotNull()
    }

    @Test
    fun `D9-10 a task reminder delivered late inside quiet hours is held to quiet end, never lost`() = runTest {
        val task = repo.newTask(MedTaskKind.RENEWAL, "2026-11-09").copy(remindDaysBefore = 0, remindAtMin = 22 * 60)
        repo.saveTask(task)
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_TASK"]).isEqualTo(at(9, 22))
        goTo(9, 22, 40) // Doze: the 22:00 alarm arrives inside quiet hours
        fire(AlarmChannel.MED_TASK)
        assertThat(task(task.id)).isNull() // never rings at night
        assertThat(FakeAlarms.keys()["MED_TASK"]).isEqualTo(at(10, 7))
        goTo(10, 7)
        fire(AlarmChannel.MED_TASK)
        assertThat(task(task.id)).isNotNull()
    }

    @Test
    fun `R3 two tasks in the same old id bucket - two notifications, Done acts on its own task`() = runTest {
        fun bucket(id: String) = Math.floorMod(id.hashCode(), 16) to Math.abs(id.hashCode() % 40)
        val first = "task-0"
        val second = generateSequence(1) { it + 1 }.map { "task-$it" }.first { bucket(it) == bucket(first) }
        listOf(first, second).forEach { id ->
            repo.saveTask(
                repo.newTask(MedTaskKind.FOLLOW_UP, "2026-11-10").copy(
                    id = id,
                    remindDaysBefore = 0,
                    remindAtMin =
                        9 * 60,
                ),
            )
        }
        c.recompute()
        goTo(10, 9)
        fire(AlarmChannel.MED_TASK)
        val a = task(first)!!
        val b = task(second)!!
        act(a, 0) // „Done“ on the first
        val tasks = repo.tasks().associateBy { it.id }
        assertThat(tasks.getValue(first).doneAt).isNotNull()
        assertThat(tasks.getValue(second).doneAt).isNull()
        act(b, 0)
        assertThat(repo.tasks().single { it.id == second }.doneAt).isNotNull()
    }

    @Test
    fun `D9-08 Prepare a summary only on the reminder the day before the visit`() = runTest {
        val onDay = repo.newTask(MedTaskKind.FOLLOW_UP, "2026-11-10").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        val early = repo.newTask(MedTaskKind.DIETITIAN, "2026-11-13").copy(remindDaysBefore = 3, remindAtMin = 9 * 60)
        repo.saveTask(onDay)
        repo.saveTask(early)
        c.recompute()
        goTo(10, 9)
        fire(AlarmChannel.MED_TASK)
        assertThat(actions(task(onDay.id)!!)).containsExactly("Done", "Tomorrow").inOrder()
        assertThat(actions(task(early.id)!!)).containsExactly("Done", "Tomorrow").inOrder()
        assertThat(repo.settings()!!.summaryOffers).doesNotContain("task:")
    }

    @Test
    fun `F54_M1 T584 A-13 FR-L41 a Later at 03_40 on a 02_00 dose rings at 04_10 and answers that night's due`() =
        runTest {
            val id = daily(time = 2 * 60)
            c.recompute()
            goTo(8, 2) // Sunday 02:00 = the night of logical Saturday 7th
            fire(AlarmChannel.MED_DOSE)
            goTo(8, 3, 40)
            act(dose()!!, 1) // „Later“ → 04:10, after the 04:00 day start
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 4, 10))
            goTo(8, 4, 5)
            c.recompute() // a recompute after the day start keeps it (1.8.0 dropped it here)
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(8, 4, 10))
            goTo(8, 4, 10)
            clearAll()
            fire(AlarmChannel.MED_DOSE)
            act(dose()!!, 0) // „Taken“
            val night = app.kalil.core.med.DoseIds.scheduled(id, java.time.LocalDate.of(2026, 11, 7))
            assertThat(t.db.medDoseDao().get(night)?.status).isEqualTo(app.kalil.core.med.DoseStatus.TAKEN)
            val sunday = app.kalil.core.med.DoseIds.scheduled(id, java.time.LocalDate.of(2026, 11, 8))
            assertThat(t.db.medDoseDao().get(sunday)).isNull() // tonight's dose is still open and still rings
        }
}
