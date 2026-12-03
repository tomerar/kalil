package app.kalil.qa

import android.Manifest
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.settings.IntensitySource
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmLedger
import app.kalil.notify.AlarmTriggers
import app.kalil.notify.LedgerRecord
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import app.kalil.notify.SnoozeRecord
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * T592 (FR-L31, K-13, A-28): the phone's clock is set back (a wrong clock fixed, a time-zone hop). 1.8.0 kept the
 * "fired at" stamps from the clock that was ahead: a stamp in the future made the next real due look delivered
 * already (`fired >= due`) and pushed the spacing (`firedAt + gap`) into the future, so water and medication reminders
 * stayed silent until the clock caught up. On TIME_SET / TIMEZONE_CHANGED every future stamp is cleared, then a
 * recompute.
 */
@RunWith(AndroidJUnit4::class)
class T592ClockChangeTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }

    private suspend fun setUp(): AlarmCoordinator {
        BackupSeed.seed(t.db)
        shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock, IntensitySource { NotificationIntensity.INTENSE })
        ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }
        return c
    }

    private fun ledger() = AlarmLedger(ctx).read()

    @Test
    fun `F56_R1 A-28 clock +2 h, water fires, clock back 2 h - no stamp in the future and the next water rings`() = runTest {
        val c = setUp()
        c.recompute()
        val key = AlarmChannel.WATER.name
        assertThat(FakeAlarms.keys()).containsKey(key)
        hours(2) // the clock jumps ahead; the armed water alarm goes off
        c.dispatching(key, FakeAlarms.keys().getValue(key))?.let { c.deliver(it) }
        val ahead = t.clock.millis()
        assertThat(ledger().nudges(AlarmChannel.WATER)).contains(ahead)
        hours(-2) // fixed
        AlarmTriggers(ctx, c, t.dayClock).onSystem(Intent.ACTION_TIME_CHANGED)
        val now = t.clock.millis()
        val s = ledger()
        assertThat(s.entries.values.mapNotNull { it.firedAt }.filter { it > now }).isEmpty()
        assertThat(s.nudges.values.flatten().filter { it > now }).isEmpty()
        // The next water reminder is armed in the real hour ahead and is delivered (not taken for a delivered one).
        val next = FakeAlarms.keys().getValue(key)
        assertThat(next).isLessThan(ahead)
        if (next > now) t.advance(next - now)
        assertThat(c.dispatching(key, next)).isNotNull()
    }

    @Test
    fun `F56_R2 A-28 a medication stamp and a Later made on the clock that was ahead are cleared, past ones stay`() = runTest {
        val c = setUp()
        val now = t.clock.millis()
        val h = 60 * 60_000L
        AlarmLedger(ctx).update {
            it.copy(
                entries = mapOf(
                    "MED_DOSE:m1" to LedgerRecord(scheduledAt = now + h, firedAt = now + 2 * h),
                    "MEAL" to LedgerRecord(scheduledAt = now - 2 * h, firedAt = now - h),
                ),
                snoozes = mapOf(
                    "MED_DOSE" to SnoozeRecord(now + 3 * h, "2026-11-07", "m1:1", createdAt = now + 2 * h),
                    "MEAL" to SnoozeRecord(now + h, "2026-11-07", null, createdAt = now - h),
                ),
            )
        }
        AlarmTriggers(ctx, c, t.dayClock).onSystem(Intent.ACTION_TIMEZONE_CHANGED)
        val s = ledger()
        assertThat(s.entries.getValue("MED_DOSE:m1").firedAt).isAtMost(now) // the med dose due at now + 1 h rings
        assertThat(s.entries.getValue("MEAL").firedAt).isEqualTo(now - h)
        assertThat(s.snoozes.keys).doesNotContain("MED_DOSE")
        assertThat(s.snoozes.keys).contains("MEAL")
    }
}
