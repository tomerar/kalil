package app.kalil.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.MealSlot
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.TestDb
import app.kalil.data.entity.WaterEntryEntity
import app.kalil.data.settings.IntensitySource
import app.kalil.qa.FakeAlarms
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T418 smart reminders (US-L9, G14, G16, G17, FR-L12) on fake clocks: the water reminder follows his pace through the
 * AlarmCoordinator (WATER planner), through the gate, quiet hours and intensity; "mute today" ends with the logical day
 * and survives a restart; after the phone was off at most one water nudge comes. Clock: Sat 2026-11-07 13:00 Bangkok;
 * BackupSeed = goal 2500 ml, 250 ml drunk, quiet 22:30–07:00 (awake 07:00–23:00).
 */
@RunWith(AndroidJUnit4::class)
class T418SmartRemindersTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val bangkok = ZoneId.of("Asia/Bangkok")

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun coordinator(intensity: NotificationIntensity = NotificationIntensity.INTENSE) =
        AlarmCoordinator.local(ctx, t.db, t.dayClock, IntensitySource { intensity })

    private fun scheduler(c: AlarmCoordinator = coordinator()) =
        ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }

    private fun at(day: Int, h: Int, m: Int = 0, zone: ZoneId = bangkok) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    private fun ledger() = AlarmLedger(ctx).read()

    private fun waterPosts() = nm.allNotifications.count { it.channelId == ReminderScheduler.CHANNEL_WATER }

    private fun clear() = ctx.getSystemService(NotificationManager::class.java).cancelAll()

    /** A drink logged [minutesAgo] before now (the seed's own 250 ml is from the morning). */
    private suspend fun drank(ml: Int, minutesAgo: Long = 120) {
        val at = t.clock.millis() - minutesAgo * 60_000L
        t.db.waterEntryDao().upsert(WaterEntryEntity("w-$ml-$at", at, at, null, at, OFFSET_MIN, "2026-11-07", ml))
    }

    @Test
    fun `F27_G1 T418 G14 behind on fluid by 15-00 - one nudge, none when on pace`() = runTest {
        BackupSeed.seed(t.db)
        hours(2) // 15:00: expected 1250 ml, 250 drunk
        val s = scheduler()
        s.rescheduleAll()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 15) + 1_000L) // behind: at once
        s.fire(ReminderType.WATER, null)
        assertThat(waterPosts()).isEqualTo(1)
        // One nudge: the same alarm again a minute later posts nothing; the next is 90 min later.
        clear()
        t.advance(60_000L)
        s.fire(ReminderType.WATER, null)
        assertThat(waterPosts()).isEqualTo(0)
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 16, 30))
        assertThat(ledger().nudges(AlarmChannel.WATER)).containsExactly(at(7, 15))

        // On pace (1350 ml, the rest drunk two hours ago): no nudge when the alarm fires.
        t.advance(-60_000L)
        drank(1100)
        clear()
        hours(1.6) // 16:36, past the spacing: expected 1500 ml, 1350 drunk = less than a cup behind
        s.fire(ReminderType.WATER, null)
        assertThat(waterPosts()).isEqualTo(0)
        // The next one only when he falls a cup behind again: 1600 ml of 2500 over 16 h → 17:14:24.
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 17, 14) + 24_000L)
    }

    @Test
    fun `F27_B1 T418 G14 G16 quiet hours - no nudge inside them, the alarm waits for tomorrow's pace`() = runTest {
        BackupSeed.seed(t.db)
        hours(9.75) // 22:45, far behind, inside quiet hours
        val s = scheduler()
        s.fire(ReminderType.WATER, null)
        assertThat(waterPosts()).isEqualTo(0)
        // Tomorrow: wake 07:00 + one cup of 2500 ml over 16 h (96 min) = 08:36.
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(8, 8, 36))
    }

    @Test
    fun `T418 DR-02 intensity - Calm spaces the pace nudges out to 270 min`() = runTest {
        BackupSeed.seed(t.db)
        val calm = scheduler(coordinator(NotificationIntensity.CALM))
        calm.fire(ReminderType.WATER, null) // 13:00: behind → one nudge
        assertThat(waterPosts()).isEqualTo(1)
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 17, 30)) // 13:00 + 270 min
        scheduler(coordinator(NotificationIntensity.INTENSE)).rescheduleAll()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 14, 30)) // 13:00 + 90 min
    }

    @Test
    fun `T418 G17 phone off - after it comes back at most one water nudge, the rest count as missed`() = runTest {
        BackupSeed.seed(t.db)
        val c = coordinator()
        val s = scheduler(c)
        // Off from 12:30 to 13:00: the 12:40 water alarm never went off (within water's 30-min catch-up).
        c.ledger.update { it.copy(entries = mapOf("WATER" to LedgerRecord(scheduledAt = at(7, 12, 40)))) }
        s.rescheduleAll() // boot
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 13)) // the catch-up, now
        c.onAlarm("WATER")
        c.onAlarm("WATER") // delivered again (two triggers after boot)
        s.rescheduleAll()
        c.onAlarm("WATER")
        assertThat(waterPosts()).isEqualTo(1)
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 14, 30))
    }

    @Test
    fun `T418 G14 mute today ends at the logical day - quiet until 04-00 even after a restart`() = runTest {
        BackupSeed.seed(t.db)
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) } // nothing logged: the meal reminder would show
        scheduler().muteToday(ReminderType.WATER, null)
        scheduler().muteToday(ReminderType.MEAL, MealSlot.LUNCH)

        // A restart: a new coordinator and scheduler read the ledger file — still muted.
        val s = scheduler()
        assertThat(ledger().mutes).containsExactly("WATER", "2026-11-07", "MEAL", "2026-11-07")
        s.fire(ReminderType.WATER, null)
        s.fire(ReminderType.MEAL, MealSlot.LUNCH)
        assertThat(nm.allNotifications).isEmpty()
        // Water's next is tomorrow's pace (08:36); the meal reminder tomorrow after lunch (14:00 + 45 min).
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(8, 8, 36))
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(8, 14, 45))

        hours(14.98) // 03:59 tomorrow — still the same logical day
        s.fire(ReminderType.MEAL, MealSlot.LUNCH)
        assertThat(nm.allNotifications).isEmpty()
        assertThat(coordinator().mutedToday(AlarmChannel.WATER)).isTrue()
        hours(0.02) // 04:00: a new logical day
        assertThat(coordinator().mutedToday(AlarmChannel.WATER)).isFalse()
        assertThat(coordinator().mutedToday(AlarmChannel.MEAL)).isFalse()
    }

    @Test
    fun `F27_G3 T418 G14 his Later comes back after 30 min inside the pace spacing, and offers mute today`() = runTest {
        BackupSeed.seed(t.db)
        val s = scheduler()
        s.fire(ReminderType.WATER, null) // 13:00 nudge
        s.snooze(ReminderType.WATER, null)
        val answer = nm.allNotifications.single()
        assertThat(answer.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("OK, back at ⁨13:30⁩")
        // FT2-03: tuning lives on the answer too.
        assertThat(answer.actions.map { it.title.toString() })
            .containsExactly("Mute today", "Adjust reminders").inOrder()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 13, 30))
        clear()
        hours(0.5)
        s.fire(ReminderType.WATER, null) // his Later: still behind → shown, though only 30 min after the nudge
        assertThat(waterPosts()).isEqualTo(1)
    }

    @Test
    fun `T418 F28 DST spring-forward - the first nudge is at wake pace on the wall clock`() = runTest {
        val berlin = ZoneId.of("Europe/Berlin")
        // 2026-03-29 05:00 Berlin (03:00Z), the night the clocks jumped 02:00 → 03:00.
        val dst = TestDb(Instant.parse("2026-03-29T03:00:00Z")).apply { moveTo(berlin) }
        try {
            BackupSeed.seed(dst.db)
            dst.db.waterEntryDao().clear()
            val c = AlarmCoordinator.local(ctx, dst.db, dst.dayClock)
            ReminderScheduler(ctx, dst.db, ReminderRepository(dst.db, dst.dayClock), dst.dayClock, c).rescheduleAll()
            val expected = LocalDateTime.of(2026, 3, 29, 8, 36).atZone(berlin).toInstant().toEpochMilli()
            assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(expected)
            assertThat(LocalDateTime.of(2026, 3, 29, 2, 30).atZone(berlin).hour).isEqualTo(3) // the gap is real
        } finally {
            dst.close()
        }
    }

    @Test
    fun `F27_U1 T418 G14 pace off - the fixed interval stays, one setting in the water row`() = runTest {
        BackupSeed.seed(t.db)
        val water = reminders.all().first { it.type == ReminderType.WATER }
        reminders.save(water.copy(pace = false))
        assertThat(t.db.reminderConfigDao().all().first { it.type == ReminderType.WATER }.scheduleJson)
            .contains("\"pace\":false")
        scheduler().rescheduleAll()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 14)) // 08:00 + 4 × 90
        assertThat(ReminderRepository.decodePace("{\"everyMin\":90}")).isTrue() // a 1.3 row: pace on
        val am = shadowOf(ctx.getSystemService(AlarmManager::class.java))
        assertThat(am.scheduledAlarms).isNotEmpty()
    }

    private companion object {
        const val OFFSET_MIN = 420 // Bangkok
    }
}
