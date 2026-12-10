package app.kalil.med

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.med.DoseIds
import app.kalil.core.med.DoseStatus
import app.kalil.core.med.DueDose
import app.kalil.core.med.InjectionSite
import app.kalil.core.med.MedForm
import app.kalil.core.med.MedSchedule
import app.kalil.core.med.MedTaskKind
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.Snooze
import app.kalil.core.reminders.QuietHours
import app.kalil.data.testLocal
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.MedActions
import app.kalil.notify.MedAlarmPlanner
import app.kalil.notify.ReminderRepository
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
import java.util.Locale

/**
 * 016 T728 (FR-MA50…MA60, A-10, A-11, A-20, A-24…A-26; QA F92): the evening notice, the dose with „נלקח · אחר כך ·
 * לא לקחתי“ and the one follow-up, on a fake clock through the coordinator and the gate. TestDb: Sat 2026-11-07 13:00
 * Bangkok; quiet 22:30–07:00 (defaults). Invented names only.
 */
@RunWith(AndroidJUnit4::class)
class F92NotificationsTest : FlowTest() {
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val repo by lazy { MedicationRepository(t.db, t.dayClock) }
    private val local = testLocal()
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private lateinit var c: AlarmCoordinator

    @Before fun setUp() {
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        MedAlarmPlanner(ctx, t.db, t.dayClock, local, c)
        kotlinx.coroutines.runBlocking {
            testModuleState(ctx, t).setEnabled(true)
            repo.markIntroSeen()
        }
    }

    private fun at(day: Int, h: Int, m: Int = 0, zone: ZoneId = bangkok) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    private fun goTo(day: Int, h: Int, m: Int = 0) = t.advance(at(day, h, m) - t.clock.millis())

    /** Thursday 18:00 by default; the evening notice at 20:00 the day before. */
    private suspend fun weekly(
        time: Int = 18 * 60,
        weekday: Int = 4,
        eveMin: Int = 20 * 60,
        name: String = "Example injection",
    ) = (
        repo.saveMedication(
            MedDraft(
                name,
                MedForm.INJECTION,
                MedSchedule.WEEKLY,
                weekday,
                time,
                "2.5 mg",
                instructions = "as prescribed",
                eveMin = eveMin,
            ),
        ) as MedSave.Saved
    ).id

    private suspend fun daily(time: Int) = (
        repo.saveMedication(MedDraft("Example pill", MedForm.PILL, MedSchedule.DAILY, null, time, "1 tablet"))
            as MedSave.Saved
    ).id

    private fun dose(slot: Int = 0): Notification? = nm.getNotification(MedAlarmPlanner.doseId(slot))

    private fun eve(slot: Int = 0): Notification? = nm.getNotification(MedAlarmPlanner.eveId(slot))

    private fun answer(slot: Int = 0): Notification? = nm.getNotification(MedAlarmPlanner.answerId(slot))

    private fun title(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun text(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

    private fun big(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

    private fun actions(n: Notification) = n.actions.orEmpty().map { it.title.toString() }

    private fun act(n: Notification, i: Int) = kotlinx.coroutines.runBlocking {
        MedActions(ctx, t.db, t.dayClock, c, local).handle(shadowOf(n.actions[i].actionIntent).savedIntent)
    }

    private fun localOnly(n: Notification) = n.flags and Notification.FLAG_LOCAL_ONLY != 0

    /** FR-MA06 / D-79: the isolates around names are not part of what the test reads. */
    private fun plain(s: String) = s.filterNot { it == '⁨' || it == '⁩' }

    @Test
    fun `F92_G1 F92_E3 the evening notice - Wed 20_00, quiet channel, no buttons, the site, local only`() = runTest {
        weekly()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_EVE"]).isEqualTo(at(11, 20))
        assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18))
        goTo(11, 20)
        c.fireNow(AlarmChannel.MED_EVE)
        val n = eve()!!
        assertThat(n.channelId).isEqualTo(MedAlarmPlanner.QUIET_CHANNEL)
        assertThat(plain(title(n))).isEqualTo("Tomorrow: Example injection 2.5 mg · 18:00")
        assertThat(text(n)).isEqualTo("Suggested site: Abdomen right")
        assertThat(actions(n)).isEmpty()
        assertThat(n.visibility).isEqualTo(Notification.VISIBILITY_PRIVATE)
        assertThat(title(n.publicVersion)).isEqualTo("Reminder from Kalil")
        assertThat(localOnly(n)).isTrue()
        assertThat(n.timeoutAfter).isEqualTo(at(12, 18) - at(11, 20)) // gone by the dose
        val channel = ctx.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(MedAlarmPlanner.QUIET_CHANNEL)
        assertThat(channel.importance).isEqualTo(NotificationManager.IMPORTANCE_LOW)
    }

    @Test
    fun `F92_E3 the evening notice inside quiet hours posts on its silent channel`() = runTest {
        weekly(eveMin = 23 * 60) // 23:00 the day before: inside 22:30–07:00
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_EVE"]).isEqualTo(at(11, 23))
        goTo(11, 23)
        c.fireNow(AlarmChannel.MED_EVE)
        assertThat(eve()).isNotNull()
    }

    @Test
    fun `F92_G1 A-24 a 01_30 dose - the evening notice says tonight`() = runTest {
        weekly(time = 90)
        c.recompute()
        goTo(11, 20)
        c.fireNow(AlarmChannel.MED_EVE)
        assertThat(plain(title(eve()!!))).isEqualTo("Tonight: Example injection 2.5 mg · 01:30")
    }

    @Test
    fun `F92_G2 the dose - title, shot line, three actions, Taken records the site and offers Undo`() = runTest {
        weekly()
        c.recompute()
        goTo(11, 20)
        c.fireNow(AlarmChannel.MED_EVE)
        goTo(12, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        assertThat(eve()).isNull() // A-25: the dose replaces the evening notice
        val n = dose()!!
        assertThat(n.channelId).isEqualTo(ModuleState.CHANNEL)
        assertThat(plain(title(n))).isEqualTo("Example injection 2.5 mg · 18:00")
        assertThat(plain(big(n)))
            .isEqualTo("Your weekly injection · Suggested site: Abdomen right\nas prescribed")
        assertThat(actions(n)).containsExactly("Taken", "Later", "Didn't take it").inOrder()
        assertThat(localOnly(n)).isTrue()
        assertThat(n.timeoutAfter).isEqualTo(at(18, 20) - at(12, 18)) // A-25: eveAt(next)
        act(n, 0)
        val row = repo.doses().single()
        assertThat(row.status).isEqualTo(DoseStatus.TAKEN)
        assertThat(row.site).isEqualTo(InjectionSite.ABDOMEN_R)
        assertThat(row.doseText).isEqualTo("2.5 mg")
        assertThat(dose()).isNull()
        val a = answer()!!
        assertThat(plain(title(a))).isEqualTo("Recorded 18:00 · Abdomen right")
        assertThat(text(a)).isEqualTo("You can undo here or in the app")
        assertThat(actions(a)).containsExactly("Undo")
        assertThat(localOnly(a)).isTrue()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(19, 20)) // this due's follow-up is gone
    }

    @Test
    fun `F92_M1 Later writes nothing, the follow-up still comes at plus 2 h with Taken and Didn't take it`() =
        runTest {
            weekly()
            c.recompute()
            goTo(12, 18)
            c.fireNow(AlarmChannel.MED_DOSE)
            act(dose()!!, 1) // „Later“
            assertThat(repo.doses()).isEmpty()
            assertThat(dose()).isNull()
            assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(12, 20))
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(19, 18)) // no snooze: next week's
            goTo(12, 20)
            c.fireNow(AlarmChannel.MED_FOLLOW_UP)
            val n = dose()!!
            assertThat(plain(title(n))).isEqualTo("Example injection · not marked yet today")
            assertThat(big(n)).isEqualTo("This is the last reminder today.")
            assertThat(actions(n)).containsExactly("Taken", "Didn't take it").inOrder()
        }

    @Test
    fun `F92 FR-MA54 Didn't take it - SKIPPED, Recorded not taken with Undo, no follow-up`() = runTest {
        weekly()
        c.recompute()
        goTo(12, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        act(dose()!!, 2)
        val row = repo.doses().single()
        assertThat(row.status).isEqualTo(DoseStatus.SKIPPED)
        assertThat(row.site).isNull()
        assertThat(plain(title(answer()!!))).isEqualTo("Recorded: not taken")
        assertThat(actions(answer()!!)).containsExactly("Undo")
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(19, 20))
    }

    @Test
    fun `F92_R2 Undo from the answer - the dose is open again and the follow-up ahead is re-planned`() = runTest {
        weekly()
        c.recompute()
        goTo(12, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        act(dose()!!, 0)
        act(answer()!!, 0) // „Undo“
        assertThat(repo.doses()).isEmpty()
        assertThat(answer()).isNull()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(12, 20))
    }

    @Test
    fun `F92_E1 a 20_30 dose - no follow-up (22_30), and the text says it is the only reminder`() = runTest {
        daily(time = 20 * 60 + 30)
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isNull()
        goTo(7, 20, 30)
        c.fireNow(AlarmChannel.MED_DOSE)
        val n = dose()!!
        assertThat(big(n)).isEqualTo("Time for your pill\nThis is today's only reminder.")
        assertThat(actions(n)).containsExactly("Taken", "Later", "Didn't take it").inOrder()
    }

    @Test
    fun `F92_E6 A-10 due 23_00 and due 00_30 - no follow-up, with quiet hours on and off`() = runTest {
        val reminders = ReminderRepository(t.db, t.dayClock)
        for (quiet in listOf(QuietHours(22 * 60 + 30, 7 * 60), QuietHours(0, 0))) {
            reminders.saveQuietHours(quiet)
            for (time in listOf(23 * 60, 30)) {
                val id = weekly(time = time, name = "Example $time ${quiet.startMin}")
                c.recompute()
                assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isNull()
                repo.endMedication(id)
            }
        }
    }

    @Test
    fun `F92_I1 a mark in the area while the dose shows - the notification goes, no follow-up`() = runTest {
        val id = weekly()
        c.recompute()
        goTo(12, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        assertThat(dose()).isNotNull()
        val due = DueDose(id, LocalDate.of(2026, 11, 12), at(12, 18))
        repo.answerDue(id, due, DoseStatus.TAKEN)
        MedAlarmPlanner.clearAnswered(ctx, repo.doses().map { it.id }.toSet()) // ModuleState's dose observer
        assertThat(dose()).isNull()
        c.recompute()
        assertThat(FakeAlarms.keys()["MED_FOLLOW_UP"]).isEqualTo(at(19, 20))
    }

    @Test
    fun `F92 A-25 Taken on a notification that outlived its dose writes nothing and points to the area`() =
        runTest {
            weekly()
            c.recompute()
            goTo(12, 18)
            c.fireNow(AlarmChannel.MED_DOSE)
            val n = dose()!!
            goTo(18, 20, 1) // past next Wednesday's evening: the 12.11 dose no longer asks
            act(n, 0)
            assertThat(repo.doses()).isEmpty()
            assertThat(plain(title(answer()!!))).isEqualTo("Not recorded · mark it in the medication area")
            assertThat(actions(answer()!!)).isEmpty()
        }

    @Test
    fun `F92 A-26 the dose after a late mark says when the previous one was recorded`() = runTest {
        val id = weekly()
        c.recompute()
        goTo(14, 9) // Saturday: the Thursday dose marked two days late
        repo.answerDue(id, DueDose(id, LocalDate.of(2026, 11, 12), at(12, 18)), DoseStatus.TAKEN)
        c.recompute() // ModuleState's dose observer does this in the app
        goTo(19, 18)
        c.fireNow(AlarmChannel.MED_DOSE)
        assertThat(big(dose()!!)).contains("The previous one was recorded Saturday 09:00")
    }

    @Test
    fun `F92_R1 A-11 the upgrade - a 1_9_6 Later snooze never fires, old notices go, the new plan is armed`() =
        runTest {
            val id = weekly()
            c.ledger.update { it.copy(medPlan = 0) }
            c.ledger.snooze(AlarmChannel.MED_DOSE, Snooze(at(7, 13, 30), LocalDate.of(2026, 11, 7)), "$id:1")
            ctx.getSystemService(NotificationManager::class.java).notify(
                MedAlarmPlanner.doseId(0),
                NotificationCompat.Builder(ctx, ModuleState.CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("1.9.6").build(),
            )
            c.recompute()
            assertThat(c.ledger.read().snoozesOf(AlarmChannel.MED_DOSE)).isEmpty()
            assertThat(c.ledger.read().medPlan).isEqualTo(MedAlarmPlanner.MED_PLAN_VERSION)
            assertThat(dose()).isNull()
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18)) // the plan, not the 13:30 snooze
            assertThat(c.ledger.read().dueSnoozeKey(AlarmChannel.MED_DOSE, at(7, 13, 30))).isNull()
            assertThat(DoseIds.scheduled(id, LocalDate.of(2026, 11, 12)).let { t.db.medDoseDao().get(it) }).isNull()
        }

    @Test
    fun `F92_E4 G-12 the task date in words, in English and Hebrew`() = runTest {
        val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10").copy(remindDaysBefore = 1, remindAtMin = 9 * 60)
        repo.saveTask(task)
        c.recompute()
        goTo(9, 9)
        c.fireNow(AlarmChannel.MED_TASK)
        val n = nm.getNotification(MedAlarmPlanner.taskTag(task.id), MedAlarmPlanner.TASK_ID)!!
        assertThat(text(n)).isEqualTo("Blood test · Tue, 10 November")
        assertThat(MedAlarmPlanner.dateWords(LocalDate.of(2026, 12, 16), Locale.forLanguageTag("he")))
            .isEqualTo("יום ד׳, 16 בדצמבר")
    }

    private fun target(n: Notification) =
        shadowOf(n.contentIntent).savedIntent.getStringExtra(app.kalil.ui.navigation.MedLinks.EXTRA_MED_TARGET)

    @Test
    fun `F92_G3 A-12 the dose opens the area, the task Tools tasks - neither changes the other's target`() = runTest {
        weekly(time = 9 * 60, weekday = 2) // Tuesday 09:00
        val task = repo.newTask(MedTaskKind.BLOOD_TEST, "2026-11-10").copy(remindDaysBefore = 0, remindAtMin = 9 * 60)
        repo.saveTask(task)
        c.recompute()
        goTo(10, 9)
        c.fireNow(AlarmChannel.MED_DOSE)
        c.fireNow(AlarmChannel.MED_TASK)
        val t = nm.getNotification(MedAlarmPlanner.taskTag(task.id), MedAlarmPlanner.TASK_ID)!!
        assertThat(target(t)).isEqualTo("TOOLS_TASKS")
        assertThat(target(dose()!!)).isEqualTo("AREA")
        assertThat(app.kalil.diagnostics.InternalIntents.trusted(ctx, shadowOf(dose()!!.contentIntent).savedIntent))
            .isTrue()
    }

    @Test
    fun `F92_E5 SC-MA5 a zone change between the evening notice and the dose - one dose at 18_00 local`() =
        runTest {
            weekly()
            c.recompute()
            goTo(11, 20)
            c.fireNow(AlarmChannel.MED_EVE)
            val london = ZoneId.of("Europe/London")
            t.moveTo(london)
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(12, 18, zone = london))
            t.advance(at(12, 18, zone = london) - t.clock.millis())
            c.fireNow(AlarmChannel.MED_DOSE)
            assertThat(dose()).isNotNull()
            ctx.getSystemService(NotificationManager::class.java).cancelAll()
            c.recompute()
            assertThat(FakeAlarms.keys()["MED_DOSE"]).isEqualTo(at(19, 18, zone = london))
        }

    @Test
    fun `F92 A-11 the module off deletes both channels and every notice`() = runTest {
        weekly()
        val system = ctx.getSystemService(NotificationManager::class.java)
        assertThat(system.getNotificationChannel(MedAlarmPlanner.QUIET_CHANNEL)).isNotNull()
        testModuleState(ctx, t).setEnabled(false)
        assertThat(system.getNotificationChannel(MedAlarmPlanner.QUIET_CHANNEL)).isNull()
        assertThat(system.getNotificationChannel(ModuleState.CHANNEL)).isNull()
        assertThat(FakeAlarms.keys().keys.filter { it.startsWith("MED_") }).isEmpty()
    }
}
