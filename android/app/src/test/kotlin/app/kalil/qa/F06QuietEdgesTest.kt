package app.kalil.qa

import android.Manifest
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.health.SelfChecks
import app.kalil.movement.HealthConnectSteps
import app.kalil.movement.MovementAlarms
import app.kalil.notify.ReminderRepository
import app.kalil.qa.FlowTest
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.ZoneId

/** Charter 4 probes: notifications at the edges. Clock starts Sat 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class F06QuietEdgesTest : FlowTest() {
    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private fun localMinute(millis: Long) =
        Instant.ofEpochMilli(millis).atZone(ZoneId.of("Asia/Bangkok")).toLocalTime().let { it.hour * 60 + it.minute }

    @Test
    fun `F06_E2 daily checks never notify inside quiet hours (QA C4-1)`() = runTest {
        hours(10.75) // 23:45
        val s = settings(backgroundScope)
        s.setDataRepo("tomer/kalil-data")
        s.setTokenExpiry("2026-11-21") // 14 days left: exactly a threshold day
        SelfChecks(ctx, s, t.dayClock, ReminderRepository(t.db, t.dayClock)).run()
        // Expected: nothing at 23:45 (quiet 22:30–07:00); held until the morning.
        assertThat(notifications()).isEmpty()
    }

    @Test
    fun `F07_B5 token reminder says the real days left (QA C4-2)`() = runTest {
        val s = settings(backgroundScope)
        s.setDataRepo("tomer/kalil-data")
        s.setTokenExpiry("2026-11-14") // a 7-day token: 7 days left today
        SelfChecks(ctx, s, t.dayClock, ReminderRepository(t.db, t.dayClock)).run()
        val text = notifications().single().extras.getCharSequence("android.text").toString()
        assertThat(text).contains("7 days") // actual: "expires in 14 days"
    }

    @Test
    fun `F10_E2 SM-T-03 workout Later never lands in quiet hours - into the next day it lapses (QA C4-3)`() = runTest {
        hours(9.25) // 22:15
        val alarms = MovementAlarms(
            ctx,
            movement,
            HealthConnectSteps(ctx, movement, settings(backgroundScope), t.dayClock),
            ReminderRepository(t.db, t.dayClock),
            t.dayClock,
        ).apply { createChannel() }
        alarms.onAction(MovementAlarms.ACTION_WORKOUT_LATER, Intent())
        // 22:45 is quiet → it would move to 07:00, the next logical day: yesterday's workout is never nagged about
        // (G18) — nothing armed, nothing kept.
        assertThat(FakeAlarms.keys()).doesNotContainKey("MOVEMENT_WORKOUT_LATER")
        assertThat(app.kalil.notify.AlarmLedger(ctx).read().snoozes).isEmpty()

        hours(-1) // 21:15 → Later at 21:45, outside quiet hours, the same day: armed
        alarms.onAction(MovementAlarms.ACTION_WORKOUT_LATER, Intent())
        val later = FakeAlarms.keys().getValue("MOVEMENT_WORKOUT_LATER")
        assertThat(ReminderRepository.DEFAULT_QUIET.contains(localMinute(later))).isFalse()
    }
}
