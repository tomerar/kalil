package app.kalil.qa

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.MicroWorkouts
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.MealSlot
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.model.ReminderType
import app.kalil.core.notify.NotificationIntensityRules
import app.kalil.core.notify.NotificationKind
import app.kalil.core.reminders.QuietHours
import app.kalil.core.target.AdaptiveResult
import app.kalil.data.entity.MealWindowEntity
import app.kalil.data.entity.TargetHistoryEntity
import app.kalil.data.settings.IntensitySource
import app.kalil.habits.CravingTimer
import app.kalil.health.SelfChecks
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementAlarms
import app.kalil.movement.MovementSettings
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmLedger
import app.kalil.notify.AlarmTriggerReceiver
import app.kalil.notify.AlarmTriggers
import app.kalil.notify.HeldNotice
import app.kalil.notify.OutcomeRecord
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.cancelLegacyOnce
import app.kalil.notify.exactAlarmSdk
import app.kalil.notify.exactAlarmsDenied
import app.kalil.target.WeeklyOutcome
import app.kalil.target.WeeklyTargetWorker
import app.kalil.ui.onboarding.ReminderAccessCard
import app.kalil.ui.onboarding.ReminderFixes
import app.kalil.ui.theme.KalilTheme
import app.kalil.widget.WidgetEdgeAlarm
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * T446b/T446c/T447a/T447c (004 G16, G17, B5, B7, B17; SM-T-03…T-16; DR-02, DR-07): one AlarmCoordinator arms every
 * alarm from saved state, every trigger recomputes, every notification goes through the gate. Each SM finding has its
 * regression test here (or, for Claude, in ClaudeNotifierTest). Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class AlarmCoordinatorTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val bangkok = ZoneId.of("Asia/Bangkok")

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun coordinator(intensity: NotificationIntensity = NotificationIntensity.INTENSE) =
        AlarmCoordinator.local(ctx, t.db, t.dayClock, IntensitySource { intensity })

    private fun scheduler(c: AlarmCoordinator = coordinator()) =
        ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }

    private fun movementAlarms(c: AlarmCoordinator, steps: HealthConnectSteps) =
        MovementAlarms(ctx, movement, steps, reminders, t.dayClock, c).apply { createChannel() }

    private fun at(day: Int, h: Int, m: Int = 0, zone: ZoneId = bangkok) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    private fun ledger() = AlarmLedger(ctx).read()

    /** T418: the fixed-interval water reminder (pace off) — these cases test its spacing and snoozes. */
    private suspend fun fixedWater() =
        reminders.save(reminders.all().first { it.type == ReminderType.WATER }.copy(pace = false))

    private fun titles() = nm.allNotifications.map { it.extras.getString(Notification.EXTRA_TITLE) }

    /** A reboot: every alarm is gone; saved state (database, ledger, prefs) stays. */
    private fun reboot() {
        val am = ctx.getSystemService(AlarmManager::class.java)
        shadowOf(am).scheduledAlarms.mapNotNull { it.operation }.forEach { am.cancel(it) }
    }

    @Test
    fun `F28_R2 SM-T-03 a Later stays on its day - 13 00 comes back at 13 30, a late one never nags next morning`() =
        runTest {
            BackupSeed.seed(t.db)
            fixedWater()
            val s = scheduler()
            s.snooze(ReminderType.WATER, null)
            assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 13, 30))
            s.rescheduleAll() // persisted: another trigger never loses it
            assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 13, 30))

            hours(9.25) // 22:15 → would be 07:00 tomorrow, the next logical day
            s.snooze(ReminderType.WATER, null)
            assertThat(ledger().snoozes).isEmpty()
            assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(8, 8)) // the regular 08:00 only
        }

    @Test
    fun `F28_R3 SM-T-04 a second meal reminder alerts while the first is still in the shade`() = runTest {
        BackupSeed.seed(t.db)
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) } // nothing logged
        val s = scheduler()
        s.fire(ReminderType.MEAL, MealSlot.LUNCH)
        s.fire(ReminderType.MEAL, MealSlot.DINNER)
        assertThat(titles()).containsExactly("Lunch — did you eat?", "Dinner — did you eat?")
        // A new firing alerts: OnlyAlertOnce is only for in-place updates (the weigh-in / water answers).
        assertThat(nm.allNotifications.none { it.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0 }).isTrue()
    }

    @Test
    fun `F28_E1 SM-T-05 guard - a notice held on the DST fall-back night comes at 07 00 local, not 06 00`() = runTest {
        // Already fixed by T431 (NotificationGate.quietEnd); this guards the app path through the coordinator.
        val jerusalem = ZoneId.of("Asia/Jerusalem")
        t.moveTo(jerusalem)
        t.advance(LocalDateTime.of(2026, 10, 24, 23, 0).atZone(jerusalem).toInstant().toEpochMilli() - t.clock.millis())
        val open = Intent(ctx, app.kalil.MainActivity::class.java).toUri(0)
        coordinator().notice(NotificationKind.WEEKLY_SUMMARY, HeldNotice(1, "weekly", "Week", "x", open))
        val sevenAm = LocalDateTime.of(2026, 10, 25, 7, 0).atZone(jerusalem).toInstant().toEpochMilli()
        assertThat(ledger().held.getValue("WEEKLY_SUMMARY").until).isEqualTo(sevenAm)
        assertThat(FakeAlarms.keys()["HELD:WEEKLY_SUMMARY"]).isEqualTo(sevenAm)
        assertThat(nm.allNotifications).isEmpty()
    }

    @Test
    fun `F28_R4 SM-T-06 B17 the weekly target waits out quiet hours, survives a reboot, and is dropped while Sick`() =
        runTest {
            ctx.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(WeeklyTargetWorker.CHANNEL, "t", 3))
            val entry = TargetHistoryEntity("th", 0, 0, null, "2026-11-08", 2400, 1900, 3, "", 1)
            val outcome = WeeklyOutcome(entry, AdaptiveResult.NotEnoughData(3, 5), 1900)
            hours(9.75) // 22:45: quiet
            assertThat(WeeklyTargetWorker.notify(ctx, coordinator(), outcome)).isTrue() // held
            assertThat(nm.allNotifications).isEmpty()

            reboot() // B17: the hold is saved, so a fresh process re-arms it
            val after = coordinator()
            AlarmTriggers(ctx, after, t.dayClock).onSystem(Intent.ACTION_BOOT_COMPLETED)
            assertThat(FakeAlarms.keys()["HELD:WEEKLY_TARGET"]).isEqualTo(at(8, 7))
            hours(8.25) // 07:00
            after.onAlarm("HELD:WEEKLY_TARGET")
            after.onAlarm("HELD:WEEKLY_TARGET") // delivered once
            assertThat(nm.allNotifications).hasSize(1)

            ctx.getSystemService(NotificationManager::class.java).cancelAll()
            habits.lifeModes.set(LifeMode.SICK)
            hours(4) // 11:00
            assertThat(WeeklyTargetWorker.notify(ctx, after, outcome)).isFalse() // no kcal numbers while resting
            assertThat(nm.allNotifications).isEmpty()
            assertThat(ledger().held).isEmpty()
        }

    @Test
    fun `F28_I4 SM-T-07 a Doze-held meal alarm is caught up once, never overwritten`() = runTest {
        BackupSeed.seed(t.db) // lunch window 12:30–14:00 → reminder at 14:45
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) } // lunch not logged
        val c = coordinator()
        val s = scheduler(c)
        s.rescheduleAll()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(7, 14, 45))
        hours(2) // 15:00 — the 14:45 alarm never went off
        s.rescheduleAll() // any trigger: it fires now instead of being moved to tomorrow
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(t.clock.millis())
        c.onAlarm("MEAL")
        assertThat(titles()).containsExactly("Lunch — did you eat?")
        c.recompute()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(8, 14, 45)) // tomorrow, never twice
    }

    @Test
    fun `SM-T-10 a movement Later and the craving wait are armed again after a reboot`() = runTest {
        val steps = HealthConnectSteps(ctx, movement, settings(backgroundScope), t.dayClock)
        movementAlarms(coordinator(), steps).onAction(MovementAlarms.ACTION_MICRO_LATER, Intent()) // → 13:30
        val ends = t.clock.millis() + CravingTimer.WAIT_MS // a wait saved before the reboot
        ctx.getSharedPreferences("craving_timer", 0).edit().putLong("ends_at", ends).commit()
        reboot()
        assertThat(FakeAlarms.keys()).isEmpty()

        val after = coordinator() // the new process: fresh planners, the same saved state
        movementAlarms(after, steps)
        CravingTimer(ctx, t.dayClock, after)
        AlarmTriggers(ctx, after, t.dayClock).onSystem(Intent.ACTION_BOOT_COMPLETED)
        assertThat(FakeAlarms.keys()["MOVEMENT_MICRO_LATER"]).isEqualTo(at(7, 13, 30))
        assertThat(FakeAlarms.keys()["CRAVING"]).isEqualTo(ends)
    }

    @Test
    fun `SM-T-12 reliability - a phone switched off isn't counted, an alert held by quiet hours isn't lost`() =
        runTest {
            val c = coordinator()
            val checks = SelfChecks(ctx, settings(backgroundScope), t.dayClock, reminders, c)
            val now = t.clock.millis()
            val missed = List(3) { OutcomeRecord("WATER", now - (5 + it) * 3_600_000L, false) }
            val fired = List(6) { OutcomeRecord("WATER", now - (10 + it) * 3_600_000L, true) }
            AlarmLedger(ctx).update { it.copy(outcomes = fired + missed, lastBootAt = now - 3_600_000L) }
            checks.run()
            assertThat(titles()).isEmpty() // due while the phone was off: not the OS's fault

            AlarmLedger(ctx).update { it.copy(lastBootAt = null) } // the same misses, phone on: the OS killed them
            hours(10.75) // 23:45, quiet: nothing posted, nothing recorded
            checks.run()
            assertThat(titles()).isEmpty()
            assertThat(ledger().lastReliabilityAlertAt).isNull()
            hours(10) // 09:45 Sunday morning: the alert comes — once
            checks.run()
            checks.run()
            assertThat(titles()).containsExactly("Some reminders didn't arrive")
            assertThat(ledger().lastReliabilityAlertAt).isEqualTo(t.clock.millis())
        }

    @Test
    fun `SM-T-14 widgets refresh at meal-window edges and at the 04 00 rollover`() = runTest {
        BackupSeed.seed(t.db) // lunch 12:30–14:00
        var refreshed = 0
        val c = coordinator()
        WidgetEdgeAlarm(ctx, t.db, t.dayClock, c) { refreshed++ }
        c.recompute()
        assertThat(FakeAlarms.keys()["WIDGET_EDGE"]).isEqualTo(at(7, 14)) // the lunch window closes
        hours(1.5) // 14:30
        c.onAlarm("WIDGET_EDGE")
        assertThat(refreshed).isEqualTo(1)
        assertThat(FakeAlarms.keys()["WIDGET_EDGE"]).isEqualTo(at(8, 4)) // no "yesterday" after 04:00
    }

    @Test
    fun `F28_E4 SM-T-15 guard - a dinner window ending 23 30 reminds at 00 15 tonight, not tomorrow night`() = runTest {
        // Already fixed in :core by T431 (floorMod); this guards the app path.
        t.db.mealWindowDao().upsert(MealWindowEntity("d", 0, 0, null, "Dinner", MealSlot.DINNER, 19 * 60, 23 * 60 + 30))
        reminders.saveQuietHours(QuietHours(1 * 60, 7 * 60))
        // 008 A-6: with close-day on, close-day lists this dinner instead; the guard is about the reminder's own time.
        reminders.save(reminders.all().single { it.type == ReminderType.CLOSE_DAY }.copy(enabled = false))
        scheduler().rescheduleAll()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(8, 0, 15))
    }

    @Test
    fun `SM-T-16 exact alarms allowed again (API 31-32) re-arm everything through the one receiver`() = runTest {
        val intent = Intent(AlarmTriggerReceiver.EXACT_ALARM_PERMISSION).setPackage(ctx.packageName)
        val receivers = ctx.packageManager.queryBroadcastReceivers(intent, 0).map { it.activityInfo.name }
        assertThat(receivers).contains(AlarmTriggerReceiver::class.java.name)
        BackupSeed.seed(t.db)
        val c = coordinator()
        scheduler(c)
        assertThat(FakeAlarms.keys()).isEmpty()
        AlarmTriggers(ctx, c, t.dayClock).onSystem(AlarmTriggerReceiver.EXACT_ALARM_PERMISSION)
        assertThat(FakeAlarms.keys().keys).containsAtLeast("WATER", "MEAL", "WEIGH_IN")
    }

    @Test
    fun `DR-07 exact alarms denied on API 31-32 - Settings shows the notice and its fix`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertThat(exactAlarmsDenied(ctx, sdk = 31)).isTrue()
        assertThat(exactAlarmsDenied(ctx, sdk = 33)).isFalse() // API 33+: USE_EXACT_ALARM
        var opened = false
        exactAlarmSdk = 31 // the owner's phone is API 35; the notice exists for API 31–32
        try {
            val access = app.kalil.ui.onboarding.reminderAccess(ctx)
            assertThat(access.exactAlarmsDenied).isTrue()
            compose.setContent {
                KalilTheme {
                    ReminderAccessCard(access, ReminderFixes({}, {}, {}, allowExactAlarms = { opened = true }))
                }
            }
            compose.onNodeWithText("Exact alarms are off for Kalil, so reminders can arrive late.").assertExists()
            // The card list is taller than the test window: the click action, not a touch at its position.
            compose.onNodeWithText("Allow exact alarms").performSemanticsAction(SemanticsActions.OnClick)
            assertThat(opened).isTrue()
        } finally {
            exactAlarmSdk = android.os.Build.VERSION.SDK_INT
        }
    }

    @Test
    fun `T446b legacy request codes are cancelled once on an app update`() = runTest {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val legacy = PendingIntent.getBroadcast(
            ctx,
            5100,
            Intent("app.kalil.REMINDER_FIRE").setClassName(ctx, "app.kalil.notify.ReminderReceiver"),
            PendingIntent.FLAG_IMMUTABLE,
        )
        am.set(AlarmManager.RTC_WAKEUP, at(7, 14), legacy) // what 1.3 left armed
        assertThat(shadowOf(am).scheduledAlarms).hasSize(1)
        AlarmTriggers(ctx, coordinator(), t.dayClock).onSystem(Intent.ACTION_MY_PACKAGE_REPLACED)
        assertThat(shadowOf(am).scheduledAlarms.none { it.operation == legacy }).isTrue()
        assertThat(ledger().legacyCancelled).isTrue()
        am.set(AlarmManager.RTC_WAKEUP, at(7, 15), legacy)
        cancelLegacyOnce(ctx, AlarmLedger(ctx)) // once: a later update doesn't touch anything
        assertThat(shadowOf(am).scheduledAlarms.any { it.operation == legacy }).isTrue()
    }

    @Test
    fun `F27_M1 life-mode rule - Sick keeps the weigh-in (G16), Travel drops only meal nags (FR-D09)`() = runTest {
        BackupSeed.seed(t.db) // lunch logged, water below goal
        t.db.weightEntryDao().all().forEach { t.db.weightEntryDao().upsert(it.copy(deletedAt = it.updatedAt + 1)) }
        val s = scheduler()
        habits.lifeModes.set(LifeMode.SICK)
        s.fire(ReminderType.WEIGH_IN, null)
        s.fire(ReminderType.MEAL, MealSlot.DINNER)
        assertThat(titles()).hasSize(1) // the weigh-in; no meal nag while resting
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
        habits.lifeModes.set(LifeMode.TRAVEL)
        s.fire(ReminderType.MEAL, MealSlot.DINNER)
        s.fire(ReminderType.WATER, null)
        assertThat(nm.allNotifications.map { it.channelId }).containsExactly(ReminderScheduler.CHANNEL_WATER)
    }

    @Test
    fun `DR-02 Calm spaces water reminders out, Normal asks for fewer micro-workouts`() = runTest {
        fixedWater()
        scheduler(coordinator(NotificationIntensity.CALM)).rescheduleAll()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 17)) // every 270 min: 08:00, 12:30, 17:00
        scheduler(coordinator(NotificationIntensity.INTENSE)).rescheduleAll()
        assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(at(7, 14)) // every 90 min: …, 12:30, 14:00

        val steps = HealthConnectSteps(ctx, movement, settings(backgroundScope), t.dayClock)
        movementAlarms(coordinator(NotificationIntensity.NORMAL), steps).rescheduleAll()
        val d = MovementSettings() // 3 a day, 10:00–19:00: 10:00, 14:30, 19:00
        val normal = NotificationIntensityRules.microWorkoutsPerDay(d.microPerDay, NotificationIntensity.NORMAL)
        assertThat(MicroWorkouts.promptTimes(normal, d.microStartMin, d.microEndMin)).containsExactly(600, 1140)
        assertThat(FakeAlarms.keys()["MOVEMENT_MICRO"]).isEqualTo(at(7, 19)) // 14:30 is no longer asked
    }

    @Test
    fun `DR-02 the intensity is a DataStore setting that travels in backups`() = runTest {
        val s = settings(backgroundScope)
        assertThat(s.intensity()).isEqualTo(NotificationIntensity.INTENSE) // the owner's own settings, unscaled
        s.setNotificationIntensity(NotificationIntensity.CALM)
        assertThat(s.portable().notificationIntensity).isEqualTo("CALM")
        val other = settings(backgroundScope)
        other.applyPortable(s.portable())
        assertThat(other.intensity()).isEqualTo(NotificationIntensity.CALM)
        other.applyPortable(s.portable().copy(notificationIntensity = "LOUD")) // unknown → kept
        assertThat(other.intensity()).isEqualTo(NotificationIntensity.CALM)
    }
}
