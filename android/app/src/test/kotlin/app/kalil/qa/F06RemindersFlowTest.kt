package app.kalil.qa

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.ReminderType
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.notify.AlarmLedger
import app.kalil.notify.AlarmTriggerReceiver
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.ui.onboarding.ReminderAccessCard
import app.kalil.ui.onboarding.ReminderFixes
import app.kalil.ui.onboarding.reminderAccess
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * QA F06 (water & habit reminders, qa-flows.md). Rules-level cases: core ReminderRulesTest (M1, M2, E1);
 * scheduler-level: ReminderSchedulerTest (M1, M2). Receivers (G1, I1): [F06ReminderReceiversTest].
 * Clock: 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class F06RemindersFlowTest : FlowTest() {
    @get:Rule val compose = createComposeRule()

    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val scheduler by lazy { ReminderScheduler(ctx, t.db, reminders, t.dayClock).apply { createChannels() } }

    private fun notificationsOff() {
        shadowOf(ctx).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
    }

    @Test
    fun `F06_B2 notifications off - the reminder is skipped without a crash, not re-armed until they are back`() =
        runTest {
            BackupSeed.seed(t.db) // 250 of 2500 ml → a water reminder would be shown
            val c = app.kalil.notify.AlarmCoordinator.local(ctx, t.db, t.dayClock)
            val s = ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }
            notificationsOff()

            s.fire(ReminderType.WATER, null)

            assertThat(notifications()).isEmpty()
            val log = AlarmLedger(ctx).read().entries.getValue("WATER")
            assertThat(log.firedAt).isEqualTo(t.clock.millis())
            // 010 T583 (FR-L30): nothing is armed while nothing can be shown (1.8.0 re-armed it every second).
            assertThat(FakeAlarms.keys()).doesNotContainKey("WATER")
            assertThat(reminderAccess(ctx).notificationsAllowed).isFalse()
            // Back on (A-6): the app's next resume re-arms it.
            shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(ctx.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
            c.recompute(onlyIfNotifyChanged = true)
            assertThat(FakeAlarms.keys()["WATER"]).isGreaterThan(t.clock.millis())
        }

    @Test
    fun `F06_B2 notifications off - the in-app reliability check says so and offers the fix`() {
        notificationsOff()
        val access = reminderAccess(ctx)
        compose.setContent { KalilTheme { ReminderAccessCard(access, ReminderFixes({}, {}, {})) } }
        compose.onNodeWithText("So water and meal reminders show up on your screen.").assertIsDisplayed()
        compose.onNodeWithText("Allow notifications").assertIsDisplayed()
    }

    @Test
    fun `F06_M1 goal reached - later water reminders are suppressed for the rest of the day`() = runTest {
        BackupSeed.seed(t.db) // 250 ml logged
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        water.add(2250) // goal 2500 reached at 13:00
        repeat(3) {
            hours(1.5) // 14:30, 16:00, 17:30 — every water reminder of the afternoon
            scheduler.fire(ReminderType.WATER, null)
        }
        assertThat(notifications()).isEmpty()
        assertThat(AlarmLedger(ctx).read().entries.getValue("WATER").firedAt).isEqualTo(t.clock.millis())
    }

    @Test
    fun `F06_M2 meal logged on time - no reminder, unlogged - one reminder at window end + 45 min`() =
        runTest {
            BackupSeed.seed(t.db) // lunch window 12:30–14:00, lunch e1 logged
            shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            scheduler.rescheduleAll()
            val lunchReminderAt = Instant.parse("2026-11-07T07:45:00Z").toEpochMilli() // 14:45 Bangkok
            assertThat(AlarmLedger(ctx).read().entries.getValue("MEAL").scheduledAt).isEqualTo(lunchReminderAt)

            hours(1.75) // 14:45
            scheduler.fire(ReminderType.MEAL, app.kalil.core.model.MealSlot.LUNCH)
            assertThat(notifications()).isEmpty()

            t.db.foodEntryDao().all().forEach { food.softDelete(it.id) } // nothing logged now
            scheduler.fire(ReminderType.MEAL, app.kalil.core.model.MealSlot.LUNCH)
            assertThat(notifications()).hasSize(1)
            // Next meal reminder is tomorrow's lunch (only one window): one reminder per unlogged meal.
            val next = AlarmLedger(ctx).read().entries.getValue("MEAL").scheduledAt
            assertThat(next).isEqualTo(lunchReminderAt + DAY_MILLIS)
        }

    @Test
    fun `F06_E1 SM-T-03 quiet hours - a reminder at 22 30 is not shown, a snooze at 22 15 lapses with its day`() =
        runTest {
            BackupSeed.seed(t.db) // quiet hours 22:30–07:00
            shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            hours(9.5) // 22:30
            scheduler.fire(ReminderType.WATER, null)
            assertThat(notifications()).isEmpty()

            t.advance(-15 * 60_000L) // 22:15
            scheduler.snooze(ReminderType.WATER, null)
            // 22:45 is quiet → 07:00 (2026-11-08T00:00Z), tomorrow's logical day: no nag about yesterday's water
            // (G18) — the snooze lapses and only the regular schedule stays armed: T418 pace, tomorrow's first nudge
            // (07:00 wake + one 250 ml cup of 2500 ml over 16 h = 08:36).
            assertThat(AlarmLedger(ctx).read().snoozes).isEmpty()
            assertThat(FakeAlarms.keys()["WATER"]).isEqualTo(Instant.parse("2026-11-08T01:36:00Z").toEpochMilli())
        }

    private companion object {
        const val DAY_MILLIS = 24 * 60 * 60_000L
    }
}

/** F06 receivers against the real Hilt graph: notification actions and re-arming after reboot / update. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class F06ReminderReceiversTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: KalilDatabase

    private val ctx: Application = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        hilt.inject()
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { BackupSeed.seed(db) } // profile (goal 2500 ml), lunch window, reminder settings
    }

    private fun waterMl() = runBlocking { db.waterEntryDao().all().filter { it.deletedAt == null }.sumOf { it.ml } }

    private fun notifications() = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications

    @Test
    fun `F06_G1 water reminder - +250 from the notification is saved without opening the app`() {
        val bangkok = ZoneId.of("Asia/Bangkok")
        val at13 = DayClock(Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok), db.profileDao()) { bangkok }
        val scheduler = ReminderScheduler(ctx, db, ReminderRepository(db, at13), at13).apply { createChannels() }
        runBlocking { scheduler.fire(ReminderType.WATER, null) }
        val plus250 = notifications().single().actions.single { it.title.toString() == "+250 ml" }
        val before = waterMl()

        plus250.actionIntent.send() // the tap: a broadcast to ReminderActionReceiver, no activity

        awaitTrue { waterMl() == before + 250 }
        // Re-audit R-08: the reminder turns into a short confirmation that leaves by itself — only Undo (B7).
        awaitTrue {
            notifications().singleOrNull()?.extras?.getString("android.title")?.startsWith("✓ 250 ml saved") == true
        }
        assertThat(notifications().single().actions.map { it.title.toString() }).containsExactly("Undo")
        assertThat(shadowOf(ctx).nextStartedActivity).isNull()
    }

    /**
     * J16 (notification half): the water reminder's „+250 ml“ (FR-021: the notification's fixed amounts; home's
     * pill repeats the last drink, 011 Q2) is one journaled change with source NOTIFICATION, and its Undo reverts
     * that group.
     */
    @Test
    fun `J16 F64_G1 the notification +250 is journaled with source NOTIFICATION - its Undo reverts that group`() {
        val bangkok = ZoneId.of("Asia/Bangkok")
        val at13 = DayClock(Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok), db.profileDao()) { bangkok }
        val scheduler = ReminderScheduler(ctx, db, ReminderRepository(db, at13), at13).apply { createChannels() }
        runBlocking { scheduler.fire(ReminderType.WATER, null) }
        val before = waterMl()
        val rows = runBlocking { db.waterEntryDao().all() }.map { it.id }.toSet()
        val groups = db.journalGroups().size
        notifications().single().actions.single { it.title.toString() == "+250 ml" }.actionIntent.send()
        awaitTrue { waterMl() == before + 250 }
        awaitTrue { db.journalGroups().size == groups + 1 }
        val add = db.journalGroups().last()
        assertThat(add.kind).isEqualTo(app.kalil.core.journal.Kind.ADD)
        assertThat(add.area).isEqualTo(app.kalil.core.journal.Area.WATER)
        assertThat(add.source).isEqualTo(app.kalil.core.journal.Source.NOTIFICATION)
        val row = runBlocking { db.waterEntryDao().all() }.single { it.id !in rows }
        assertThat(row.ml).isEqualTo(250)
        assertThat(add.rowIds).contains(row.id)

        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent.send()
        awaitTrue { waterMl() == before }
        awaitTrue { db.journalGroups().size == groups + 2 }
        val revert = db.journalGroups().last()
        assertThat(revert.kind).isEqualTo(app.kalil.core.journal.Kind.REVERT)
        assertThat(revert.revertsGroupId).isEqualTo(add.groupId)
        assertThat(shadowOf(ctx).nextStartedActivity).isNull()
    }

    @Test
    fun `F28_I6 (B7) the notification Undo reverses exactly that water entry, even twice, with nothing in memory`() {
        val bangkok = ZoneId.of("Asia/Bangkok")
        val at13 = DayClock(Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok), db.profileDao()) { bangkok }
        val scheduler = ReminderScheduler(ctx, db, ReminderRepository(db, at13), at13).apply { createChannels() }
        runBlocking { scheduler.fire(ReminderType.WATER, null) }
        val before = waterMl()
        notifications().single().actions.single { it.title.toString() == "+250 ml" }.actionIntent.send()
        awaitTrue { notifications().singleOrNull()?.actions?.any { it.title.toString() == "Undo" } == true }
        val undo = notifications().single().actions.single { it.title.toString() == "Undo" }.actionIntent
        assertThat(shadowOf(undo).savedIntent.getStringExtra(ReminderScheduler.EXTRA_UNDO_KIND)).isEqualTo("WATER")

        undo.send() // a new process could do the same: the row id travels in the intent
        awaitTrue { waterMl() == before && notifications().isEmpty() }
        undo.send() // idempotent: a second tap changes nothing
        Thread.sleep(POLL_MILLIS * 4)
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(waterMl()).isEqualTo(before)
    }

    @Test
    fun `NEW-13 the same +250 tap delivered twice saves 250 ml once - the next reminder's tap saves again`() {
        val bangkok = ZoneId.of("Asia/Bangkok")
        val at13 = DayClock(Clock.fixed(Instant.parse("2026-11-07T06:00:00Z"), bangkok), db.profileDao()) { bangkok }
        val repo = ReminderRepository(db, at13)
        // Two firings in the same minute: the fixed interval (T418 pace would space them 90 min apart).
        runBlocking { repo.save(repo.all().first { it.type == ReminderType.WATER }.copy(pace = false)) }
        val scheduler = ReminderScheduler(ctx, db, repo, at13).apply { createChannels() }
        runBlocking { scheduler.fire(ReminderType.WATER, null) }
        val before = waterMl()
        val plus250 = notifications().single().actions.single { it.title.toString() == "+250 ml" }.actionIntent

        plus250.send()
        awaitTrue { waterMl() == before + 250 }
        plus250.send() // a double tap, or the broadcast delivered again
        val deadline = System.currentTimeMillis() + POLL_MILLIS * 30 // the receiver works off the main thread
        while (System.currentTimeMillis() < deadline && waterMl() == before + 250) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MILLIS)
        }
        assertThat(waterMl()).isEqualTo(before + 250)

        runBlocking { scheduler.fire(ReminderType.WATER, null) } // the next reminder is a new firing
        notifications().single().actions.single { it.title.toString() == "+250 ml" }.actionIntent.send()
        awaitTrue { waterMl() == before + 500 }
    }

    @Test
    fun `F06_I1 reboot - every enabled reminder is armed again`() = assertReArmedAfter(Intent.ACTION_BOOT_COMPLETED)

    @Test
    fun `F06_I1 app update - every enabled reminder is armed again`() =
        assertReArmedAfter(Intent.ACTION_MY_PACKAGE_REPLACED)

    private fun assertReArmedAfter(action: String) {
        assertThat(FakeAlarms.keys()).isEmpty() // fresh process: nothing armed
        ctx.sendBroadcast(Intent(action).setClass(ctx, AlarmTriggerReceiver::class.java))
        val all = ReminderRepository.TYPES.map { it.name }
        // The receiver arms each alarm, then records it in the ledger — wait for both (the write can lag).
        awaitTrue {
            FakeAlarms.keys().keys.containsAll(all) &&
                all.all { AlarmLedger(ctx).read().entries[it]?.scheduledAt != null }
        }
    }

    /** Receivers finish on a background coroutine (goAsync): poll in real time, draining the main looper. */
    private fun awaitTrue(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            check(System.currentTimeMillis() < deadline) { "timed out" }
            Thread.sleep(POLL_MILLIS)
        }
    }

    private companion object {
        const val WAIT_MILLIS = 10_000L
        const val POLL_MILLIS = 50L
    }
}
