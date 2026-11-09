package app.kalil.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.MealSlot
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderSchedule
import app.kalil.data.TestDb
import app.kalil.data.repo.WaterRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant

/** T063: reminders are armed at the rule's next time, shown only when relevant, with direct actions. */
@RunWith(AndroidJUnit4::class)
class ReminderSchedulerTest {
    private val t = TestDb() // 2026-11-07 13:00 Bangkok
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val nm get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val repo = ReminderRepository(t.db, t.dayClock)
    private val scheduler = ReminderScheduler(app, t.db, repo, t.dayClock).apply { createChannels() }

    @Before fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After fun close() = t.close()

    private fun bangkok(h: Int, m: Int) = Instant.parse("2026-11-07T%02d:%02d:00Z".format(h - 7, m)).toEpochMilli()

    private fun ledger() = AlarmLedger(app).read()

    @Test
    fun `defaults - water follows pace (T418), alarms for every enabled reminder`() = runTest {
        BackupSeed.seed(t.db) // profile (goal 2500 ml) + windows; 250 ml by 13:00 = a cup behind and more
        t.db.reminderConfigDao().clear()
        assertThat(repo.all().first { it.type == ReminderType.WATER }.pace).isTrue()
        scheduler.rescheduleAll()
        // Behind already: the water alarm goes off at once (re-checked when it fires).
        assertThat(ledger().entries.getValue("WATER").scheduledAt).isEqualTo(bangkok(13, 0) + 1_000L)
        assertThat(ledger().entries.keys).containsAtLeast("WATER", "MEAL", "WEIGH_IN")
    }

    @Test
    fun `pace off - water next at 14 00 on the fixed interval`() = runTest {
        BackupSeed.seed(t.db)
        t.db.reminderConfigDao().clear()
        repo.save(repo.all().first { it.type == ReminderType.WATER }.copy(pace = false))
        assertThat(repo.all().first { it.type == ReminderType.WATER }.pace).isFalse()
        scheduler.rescheduleAll()
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertThat(alarms.map { it.triggerAtTime }).contains(bangkok(14, 0)) // 08:00 + 4×90
        assertThat(ledger().entries.getValue("WATER").scheduledAt).isEqualTo(bangkok(14, 0))
    }

    @Test
    fun `F06_M1 water reminder shows with +250 and +500, but not once the goal is met`() = runTest {
        BackupSeed.seed(t.db)
        scheduler.fire(ReminderType.WATER, null)
        val n = nm.allNotifications.single()
        assertThat(n.actions.map { it.title.toString() }).containsExactly("+250 ml", "+500 ml", "Later").inOrder()

        app.getSystemService(NotificationManager::class.java).cancelAll()
        WaterRepository(t.db.waterEntryDao(), t.dayClock).add(2500)
        scheduler.fire(ReminderType.WATER, null)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(ledger().entries.getValue("WATER").firedAt).isNotNull()
    }

    @Test
    fun `F06_M2 meal reminder only for a meal with nothing logged, disabled reminders never show`() = runTest {
        BackupSeed.seed(t.db) // lunch logged (e1)
        scheduler.fire(ReminderType.MEAL, MealSlot.LUNCH)
        assertThat(nm.allNotifications).isEmpty()
        scheduler.fire(ReminderType.MEAL, MealSlot.DINNER)
        assertThat(nm.allNotifications.single().extras.getString("android.title")).isEqualTo("Dinner — did you eat?")
        app.getSystemService(NotificationManager::class.java).cancelAll()

        val water = repo.all().first { it.type == ReminderType.WATER }
        repo.save(water.copy(enabled = false))
        scheduler.fire(ReminderType.WATER, null)
        assertThat(nm.allNotifications).isEmpty()
    }

    @Test
    fun `settings round-trip - schedule JSON and shared quiet hours, broken JSON falls back to defaults`() = runTest {
        val custom = ReminderSchedule.Interval(60, 9 * 60, 20 * 60)
        repo.save(repo.all().first { it.type == ReminderType.WATER }.copy(schedule = custom))
        repo.saveQuietHours(QuietHours(23 * 60, 6 * 60))
        val all = repo.all()
        assertThat(all.first { it.type == ReminderType.WATER }.schedule).isEqualTo(custom)
        assertThat(all.map { it.quiet }.toSet()).containsExactly(QuietHours(23 * 60, 6 * 60))
        assertThat(ReminderRepository.decode(ReminderType.WATER, "not json"))
            .isEqualTo(ReminderRepository.default(ReminderType.WATER).schedule)
    }

    @Test
    fun `a snooze survives a later re-arm, then the regular schedule continues`() = runTest {
        BackupSeed.seed(t.db)
        repo.save(repo.all().first { it.type == ReminderType.WATER }.copy(pace = false)) // the fixed interval
        scheduler.rescheduleAll()
        scheduler.snooze(ReminderType.WATER, null) // 13:00 → 13:30 (before the regular 14:00)
        scheduler.rescheduleAll() // e.g. another reminder fired, settings changed, app restarted
        assertThat(ledger().entries.getValue("WATER").scheduledAt).isEqualTo(bangkok(13, 30))
        t.advance(30 * 60_000L)
        scheduler.fire(ReminderType.WATER, null) // snooze consumed → back to the regular 14:00
        assertThat(ledger().entries.getValue("WATER").scheduledAt).isEqualTo(bangkok(14, 0))
        assertThat(ledger().snoozes).isEmpty()
    }

    @Test
    fun `a reminder the OS killed is reported, turning a type off clears it`() = runTest {
        BackupSeed.seed(t.db)
        // Never fired, and 31 min overdue — past water's 30-minute catch-up: recorded as missed, not caught up.
        AlarmLedger(app).update { it.copy(entries = mapOf("WATER" to LedgerRecord(scheduledAt = bangkok(12, 29)))) }
        scheduler.rescheduleAll()
        assertThat(ledger().missedRecently(AlarmChannel.WATER)).isTrue()
        repo.save(repo.all().first { it.type == ReminderType.WATER }.copy(enabled = false))
        scheduler.rescheduleAll()
        assertThat(ledger().entries["WATER"]?.scheduledAt).isNull() // off: nothing armed, nothing pending
        assertThat(ledger().missedRecently(AlarmChannel.WATER)).isFalse() // off ≠ missed
    }
}
