package app.kalil.qa

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.notify.AlarmChannel
import app.kalil.data.settings.IntensitySource
import app.kalil.lifemode.LifeModeRepository
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmLedger
import app.kalil.notify.AlarmTriggerReceiver
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/**
 * T583 (FR-L30, K-4, SC-L3, A-5, A-6), QA F56: with notifications that can't be shown, the water pace reminder
 * re-armed itself about once a second all day (`now + 1 s`, nothing recorded because nothing was posted). The
 * harness runs the real coordinator for 24 h on a fake clock: next armed alarm → move the clock → deliver it as
 * AlarmTriggerReceiver does (`dispatching` then `deliver`) → repeat. The water goal is behind all day (13:00 Bangkok,
 * 250 ml drunk).
 *
 * Robolectric here has only the API 36 jar offline (see `exactAlarmSdk`), so "API 29, notifications off" is the
 * app-level switch (`areNotificationsEnabled`, the only check below API 33) and "API 33 denied" is POST_NOTIFICATIONS.
 */
@RunWith(AndroidJUnit4::class)
class F56NotificationsDeniedTest : FlowTest() {
    private val reminders by lazy { ReminderRepository(t.db, t.dayClock) }
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val am get() = ctx.getSystemService(AlarmManager::class.java)

    private fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun deny() = shadowOf(ctx).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private suspend fun setUp(): AlarmCoordinator {
        BackupSeed.seed(t.db)
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock, IntensitySource { NotificationIntensity.INTENSE })
        ReminderScheduler(ctx, t.db, reminders, t.dayClock, c).apply { createChannels() }
        return c
    }

    /** 24 h of firings: (request key, fired at). Stops at [MAX_FIRES] — the 1.8.0 loop would go on all day. */
    private suspend fun day(c: AlarmCoordinator): List<Pair<String, Long>> {
        val end = t.clock.millis() + DAY_MS
        val fired = mutableListOf<Pair<String, Long>>()
        c.recompute()
        while (fired.size < MAX_FIRES) {
            val next = shadowOf(am).scheduledAlarms
                .filter { shadowOf(it.operation).savedIntent.component?.className == RECEIVER }
                .minByOrNull { it.triggerAtTime }
                ?.takeIf { it.triggerAtTime <= end } ?: break
            if (next.triggerAtTime > t.clock.millis()) t.advance(next.triggerAtTime - t.clock.millis())
            am.cancel(next.operation!!) // a delivered alarm is gone, as on a phone
            val intent = shadowOf(next.operation).savedIntent
            val key = intent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY)!!
            fired += key to t.clock.millis()
            val due = intent.getLongExtra(AlarmTriggerReceiver.EXTRA_DUE, Long.MIN_VALUE).takeIf {
                it != Long.MIN_VALUE
            }
            c.dispatching(key, due)?.let { c.deliver(it) }
        }
        return fired
    }

    private fun assertCalm(fired: List<Pair<String, Long>>, start: Long) {
        assertThat(fired.size).isAtMost(24) // SC-L3
        val perChannelHour = fired.groupingBy { (key, at) -> key to (at - start) / HOUR_MS }.eachCount()
        assertThat(perChannelHour.values.maxOrNull() ?: 0).isAtMost(1)
    }

    private fun waterArmed() = FakeAlarms.keys().containsKey(AlarmChannel.WATER.name)

    @Test
    fun `F56_G1 SC-L3 POST_NOTIFICATIONS denied (API 33+) - no alarm storm, water is never armed`() = runTest {
        val c = setUp()
        deny()
        val start = t.clock.millis()
        val fired = day(c)
        assertCalm(fired, start)
        assertThat(fired.map { it.first }).doesNotContain(AlarmChannel.WATER.name)
    }

    @Test
    fun `F56_G1 SC-L3 notifications switched off for Kalil (API 29-32 check) - no alarm storm`() = runTest {
        val c = setUp()
        grant()
        shadowOf(nm).setNotificationsEnabled(false)
        val start = t.clock.millis()
        val fired = day(c)
        assertCalm(fired, start)
        assertThat(fired).isEmpty() // every reminder channel is off
    }

    @Test
    fun `F56_B1 A-5 only the water channel turned off - water is not armed, meals still are`() = runTest {
        val c = setUp()
        grant()
        nm.deleteNotificationChannel(ReminderScheduler.CHANNEL_WATER)
        nm.createNotificationChannel(
            NotificationChannel(ReminderScheduler.CHANNEL_WATER, "Water", NotificationManager.IMPORTANCE_NONE),
        )
        c.recompute()
        assertThat(waterArmed()).isFalse()
        assertThat(FakeAlarms.keys()).containsKey(AlarmChannel.MEAL.name)
        val start = t.clock.millis()
        assertCalm(day(c), start)
    }

    @Test
    fun `F56_E1 SC-L3 a life-mode Drop window (Sick) with notifications on - at most one per channel per hour`() =
        runTest {
            val c = setUp()
            grant()
            LifeModeRepository(t.db, t.dayClock).set(LifeMode.SICK)
            val start = t.clock.millis()
            assertCalm(day(c), start)
        }

    @Test
    fun `F56_E2 A-5 a water alarm armed before notifications went off records its attempt - the next one is spaced`() =
        runTest {
            val c = setUp()
            grant()
            c.recompute()
            assertThat(waterArmed()).isTrue()
            deny() // he turns them off; the alarm armed before still goes off
            c.blockedChannels = { emptySet() } // as if the change wasn't seen yet (no broadcast for a revoke)
            val key = AlarmChannel.WATER.name
            val armedAt = FakeAlarms.keys().getValue(key)
            if (armedAt > t.clock.millis()) t.advance(armedAt - t.clock.millis())
            c.dispatching(key, armedAt)?.let { c.deliver(it) }
            assertThat(AlarmLedger(ctx).read().nudges(AlarmChannel.WATER)).containsExactly(t.clock.millis())
            // The next water nudge follows the pace spacing (90 min), never now + 1 s.
            assertThat(FakeAlarms.keys().getValue(key) - t.clock.millis()).isAtLeast(60 * 60_000L)
        }

    @Test
    fun `F56_M1 A-6 denied - no water alarm, granted and back in the app - water is armed again`() = runTest {
        val c = setUp()
        deny()
        c.recompute()
        assertThat(waterArmed()).isFalse()
        c.recompute(onlyIfNotifyChanged = true) // nothing changed: no extra work
        assertThat(waterArmed()).isFalse()
        grant()
        c.recompute(onlyIfNotifyChanged = true) // MainActivity.onResume
        assertThat(waterArmed()).isTrue()
    }

    /** Q06: the fasting planner too (14:00–22:00), so the fast's edges and its ongoing notification are in the day. */
    private suspend fun withFast(c: AlarmCoordinator) {
        val plans = app.kalil.habits.HabitsRepository(t.db, t.dayClock)
        plans.savePlan(
            app.kalil.core.habits.FastingPlan(
                app.kalil.core.model.FastingMode.INTERMITTENT,
                windowStartMin = 14 * 60,
                windowEndMin = 22 * 60,
            ),
        )
        app.kalil.habits.FastingAlarms(ctx, plans, reminders, t.dayClock, c).createChannel()
    }

    /** What is armed: (request key, trigger time), sorted. */
    private fun armed() = shadowOf(am).scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.component?.className == RECEIVER }
        .map { shadowOf(it.operation).savedIntent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY) to it.triggerAtTime }
        .sortedBy { it.first }

    @Test
    fun `Q06 SC-L3 notifications allowed - a whole day of reminders and a fast, at most one per channel per hour`() =
        runTest {
            val c = setUp()
            grant()
            withFast(c)
            val start = t.clock.millis()
            val fired = day(c)
            assertCalm(fired, start)
            assertThat(fired.map { it.first }).contains(AlarmChannel.WATER.name) // allowed: reminders do ring
        }

    @Test
    fun `Q06 K-4 ten triggers in a row arm the same alarms once - allowed and denied`() = runTest {
        val c = setUp()
        withFast(c)
        listOf(::grant, ::deny).forEach { access ->
            access()
            c.recompute()
            val first = armed()
            assertThat(first.map { it.first }).containsNoDuplicates()
            repeat(10) {
                c.recompute()
                c.recompute(onlyIfNotifyChanged = true)
            }
            assertThat(armed()).isEqualTo(first) // nothing re-armed sooner, nothing added
            assertThat(first.none { it.second <= t.clock.millis() }).isTrue() // never "now" again
        }
    }

    private companion object {
        const val HOUR_MS = 60 * 60_000L
        const val DAY_MS = 24 * HOUR_MS
        const val MAX_FIRES = 300
        val RECEIVER: String = AlarmTriggerReceiver::class.java.name
    }
}
