package app.kalil.qa

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.habits.FastState
import app.kalil.core.habits.FastingPlan
import app.kalil.core.model.FastStatus
import app.kalil.core.model.FastingMode
import app.kalil.core.model.MessageState
import app.kalil.habits.FastingAlarms
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmTriggerReceiver
import app.kalil.notify.AlarmTriggers
import app.kalil.notify.ClaudeNotifier
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.sync.OutboxImporter
import app.kalil.sync.OutboxImporterTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.ZoneId

/**
 * T448c — F28 time cases at the app level: a time-zone jump mid-fast (E2), a Claude message held across a 03:00
 * reboot (I5, B17) and a reboot at a window close with concurrent syncs (U1, G17). Pure time rules (E3, E4, I4):
 * `:core` F28TimeRulesTest; the push cursor after a clock set back (G2): F28DataRobustnessTest.
 * Clock: Sat 2026-11-07 13:00 Bangkok.
 */
@RunWith(AndroidJUnit4::class)
class F28TimeRobustnessTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val bangkok = ZoneId.of("Asia/Bangkok")
    private val jerusalem = ZoneId.of("Asia/Jerusalem")

    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private suspend fun live() = t.db.fastLogDao().all().filter { it.deletedAt == null }

    /** A reboot: every alarm is gone; saved state (database, ledger, prefs) stays. */
    private fun reboot() {
        val am = ctx.getSystemService(AlarmManager::class.java)
        shadowOf(am).scheduledAlarms.mapNotNull { it.operation }.forEach { am.cancel(it) }
    }

    /** What is armed, per request key — never two alarms for one key. */
    private fun armed(): Map<String, Long> {
        val all = shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms
            .mapNotNull { a -> shadowOf(a.operation).savedIntent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY) }
        assertThat(all).containsNoDuplicates()
        return FakeAlarms.keys()
    }

    private fun local(y: Int, m: Int, d: Int, h: Int, zone: ZoneId) =
        java.time.LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun alerts() = shadowOf(nm).allNotifications.filter { it.flags and Notification.FLAG_ONGOING_EVENT == 0 }

    private suspend fun <T> real(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(WAIT_MS) { block() } }

    // ---- E2: a time-zone jump mid-fast ----------------------------------------------------------------------------

    @Test
    fun `F28_E2 a time-zone jump mid-fast keeps the fast's instants - an ended fast doesn't come back`() = runTest {
        BackupSeed.seed(t.db)
        t.db.fastLogDao().clear()
        habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 14 * 60, windowEndMin = 22 * 60))
        habits.syncFastLog() // 13:00 Bangkok: fasting since 22:00 last night, until 14:00
        val fast = live().single()
        assertThat(fast.status).isEqualTo(FastStatus.ACTIVE)

        t.moveTo(jerusalem) // the same instant is 08:00 in Jerusalem
        habits.syncFastLog()
        // One fast, the same row and start instant (T430/SM-T-08: never "now − minutes"); while it runs its end
        // follows the plan where he is now — the window opens at 14:00 Jerusalem time.
        val there = live().single()
        assertThat(there.id).isEqualTo(fast.id)
        assertThat(there.startAt).isEqualTo(fast.startAt)
        assertThat(there.status).isEqualTo(FastStatus.ACTIVE)
        assertThat(there.plannedEndAt).isEqualTo(local(2026, 11, 7, 14, jerusalem))
        hours(0.5)
        t.moveTo(bangkok) // and back: the same fast, ending at 14:00 Bangkok again
        habits.syncFastLog()
        assertThat(live()).containsExactly(fast.copy(updatedAt = live().single().updatedAt))
        assertThat(habits.currentState()).isInstanceOf(FastState.Fasting::class.java)

        assertThat(habits.endFastNow()).isTrue() // he ends it at 13:30 Bangkok
        val ended = live().single()
        t.moveTo(jerusalem) // 08:30 there: by the plan he would be fasting again
        habits.syncFastLog()
        t.moveTo(bangkok)
        habits.syncFastLog()
        assertThat(live()).containsExactly(ended)
        assertThat(habits.currentState()).isInstanceOf(FastState.Eating::class.java)
    }

    // ---- I5 (B17): a Claude message held across a 03:00 reboot ---------------------------------------------------

    private fun TestScope.notifier(c: AlarmCoordinator) =
        ClaudeNotifier(ctx, t.db, settings(backgroundScope), t.dayClock, coordinator = c).apply { createChannels() }

    @Test
    fun `F28_I5 a Claude message held by quiet hours survives a 03 00 reboot - delivered once after quiet end`() =
        runTest {
            hours(10) // 23:00 Bangkok: quiet (22:30–07:00)
            val m = OutboxImporter.parse(OutboxImporterTest.fixture("question.json"), t.clock.millis())!!
                .copy(deliverAt = t.clock.millis() - 60_000, expiresAt = null)
            t.db.claudeMessageDao().upsert(m)
            notifier(AlarmCoordinator.local(ctx, t.db, t.dayClock)).deliver()
            assertThat(alerts()).isEmpty()
            val sevenAm = java.time.LocalDateTime.of(2026, 11, 8, 7, 0).atZone(bangkok).toInstant().toEpochMilli()
            assertThat(armed()["CLAUDE"]).isEqualTo(sevenAm)

            hours(4) // 03:00: the phone restarts
            reboot()
            val after = AlarmCoordinator.local(ctx, t.db, t.dayClock) // a new process
            notifier(after)
            AlarmTriggers(ctx, after, t.dayClock).onSystem(Intent.ACTION_BOOT_COMPLETED)
            assertThat(armed()["CLAUDE"]).isEqualTo(sevenAm) // re-armed from the messages table
            assertThat(alerts()).isEmpty() // nothing at 03:00

            hours(4) // 07:00
            after.onAlarm("CLAUDE")
            after.onAlarm("CLAUDE") // a second wake delivers nothing new
            assertThat(alerts()).hasSize(1)
            assertThat(t.db.claudeMessageDao().byId(m.id)!!.state).isEqualTo(MessageState.NOTIFIED)
        }

    // ---- U1 (G17): a reboot at a window close with two concurrent syncs --------------------------------------------

    @Test
    fun `F28_U1 reboot at the eating window's close with two concurrent syncs - one alarm per kind, no burst`() =
        runTest {
            BackupSeed.seed(t.db) // lunch 12:30–14:00, water reminders, quiet 22:30–07:00
            t.db.fastLogDao().clear()
            habits.savePlan(FastingPlan(FastingMode.INTERMITTENT, windowStartMin = 6 * 60, windowEndMin = 13 * 60))
            hours(-1) // 12:00: everything armed for the day
            val before = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            ReminderScheduler(ctx, t.db, reminders, t.dayClock, before).createChannels()
            FastingAlarms(ctx, habits, reminders, t.dayClock, before).createChannel()
            before.recompute()
            assertThat(armed().keys).contains("FAST_WINDOW_CLOSES_SOON")

            reboot() // off at 12:20, on again at 13:00 — the window closes as it boots
            hours(1)
            val c = AlarmCoordinator.local(ctx, t.db, t.dayClock) // the new process
            ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).createChannels()
            val fasting = FastingAlarms(ctx, habits, reminders, t.dayClock, c).apply { createChannel() }
            val triggers = AlarmTriggers(ctx, c, t.dayClock)
            real {
                listOf(
                    async { triggers.onSystem(Intent.ACTION_BOOT_COMPLETED) },
                    async { fasting.refresh() }, // sync #1: the fast log + re-arm
                    async { habits.syncFastLog() }, // sync #2 (another trigger, the same moment)
                    async { triggers.onSystem(Intent.ACTION_TIME_CHANGED) },
                ).awaitAll()
            }
            assertThat(live().count { it.status == FastStatus.ACTIVE }).isEqualTo(1)
            val now = t.clock.millis()
            val due = armed().filterValues { it <= now }.keys

            // The OS delivers what is due (catch-ups) — all at once.
            real { due.map { key -> async { c.onAlarm(key) } }.awaitAll() }
            val first = alerts()
            assertThat(first.groupBy { it.channelId }.values.map { it.size }.maxOrNull() ?: 0).isAtMost(1)

            // Any later trigger finds nothing more to catch up: no serial burst.
            nm.cancelAll()
            real { listOf(async { c.recompute() }, async { fasting.refresh() }).awaitAll() }
            val again = armed().filterValues { it <= t.clock.millis() }.keys
            real { again.map { key -> async { c.onAlarm(key) } }.awaitAll() }
            assertThat(alerts()).isEmpty()
            assertThat(armed().values.none { it <= t.clock.millis() }).isTrue()
        }

    private companion object {
        const val WAIT_MS = 20_000L
    }
}
