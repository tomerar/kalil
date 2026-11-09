package app.kalil.qa

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.Due
import app.kalil.core.notify.NotificationKind
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmLedger
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.AlarmTriggerReceiver
import app.kalil.notify.FireContext
import app.kalil.notify.HeldNotice
import app.kalil.notify.PlanContext
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDateTime
import java.time.ZoneId

/** T449 re-review #2: the alarm defects R2-01 and R2-06, reproduced first. Sat 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class T449Fixes2AlarmTest : FlowTest() {
    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private val nm get() = shadowOf(ctx.getSystemService(NotificationManager::class.java))
    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    /** What AlarmManager holds for [key]: its trigger time and the due time its broadcast will carry. */
    private class Armed(val at: Long, val due: Long?)

    private fun armed(key: String): Armed? =
        shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms.firstNotNullOfOrNull { a ->
            val intent = shadowOf(a.operation).savedIntent
            if (intent.getStringExtra(AlarmTriggerReceiver.EXTRA_KEY) != key) return@firstNotNullOfOrNull null
            val due = intent.getLongExtra(AlarmTriggerReceiver.EXTRA_DUE, Long.MIN_VALUE)
            Armed(a.triggerAtTime, due.takeIf { it != Long.MIN_VALUE })
        }

    /** AlarmTriggerReceiver.onReceive for the broadcast of [key] armed for [due], then its delivery. */
    private suspend fun receive(c: AlarmCoordinator, key: String, due: Long?) {
        c.dispatching(key, due)?.let { c.deliver(it) }
    }

    /** Water and the meal reminder, both due at [due]; each counts what it posted. */
    private class TwoReminders(val due: Long) : AlarmPlanner {
        override val channels = setOf(AlarmChannel.WATER, AlarmChannel.MEAL)
        val posted = mutableListOf<AlarmChannel>()

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> =
            channels.map { c -> ChannelInput(c, next = Due.At(if (c in posted) due + DAY else due)) }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            posted += channel
        }
    }

    @Test
    fun `R2-01 two alarms due at the same instant post once each - B's broadcast arrives after A's recompute`() =
        runTest {
            val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            val due = at(7, 14)
            val p = TwoReminders(due).also { c.attach(it) }
            c.recompute()
            assertThat(armed("MEAL")!!.at).isEqualTo(due)

            t.advance(due + 1_000 - t.clock.millis()) // 14:00:01: both went off; B's broadcast is still queued
            receive(c, "WATER", due) // A: dispatched, posted, everything recomputed
            val rearmed = armed("MEAL")!! // what A's recompute armed for B, while B's original is in flight
            receive(c, "MEAL", due) // B's original broadcast
            if (rearmed.at > t.clock.millis()) t.advance(rearmed.at - t.clock.millis())
            receive(c, "MEAL", rearmed.due) // the re-armed one, if it went off before B's recompute replaced it

            assertThat(p.posted.count { it == AlarmChannel.WATER }).isEqualTo(1)
            assertThat(p.posted.count { it == AlarmChannel.MEAL }).isEqualTo(1)
        }

    @Test
    fun `R2-06 B17 a held notice survives a kill between dispatch and post, and is never posted twice`() = runTest {
        ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("weekly", "w", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(ctx, app.kalil.MainActivity::class.java).toUri(0)
        hours(9.75) // 22:45: quiet hours
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        assertThat(c.notice(NotificationKind.WEEKLY_SUMMARY, HeldNotice(7, "weekly", "Week", "x", open))).isTrue()
        val key = "HELD:WEEKLY_SUMMARY"
        val held = armed(key)!!
        assertThat(held.at).isEqualTo(at(8, 7))

        t.advance(held.at - t.clock.millis()) // 07:00: the alarm goes off …
        assertThat(c.dispatching(key, held.due)).isNotNull() // … onReceive recorded it, then the process died

        val after = AlarmCoordinator.local(ctx, t.db, t.dayClock) // a new process
        hours(0.05) // 07:03
        after.recompute() // any trigger (app start, a data change)
        val again = armed(key)
        assertThat(again).isNotNull()
        if (again!!.at > t.clock.millis()) t.advance(again.at - t.clock.millis())
        receive(after, key, again.due)
        assertThat(nm.allNotifications).hasSize(1)

        // Never twice: the stale broadcasts and every later trigger post nothing more.
        receive(after, key, again.due)
        receive(after, key, held.due)
        repeat(2) {
            hours(1)
            after.recompute()
        }
        assertThat(armed(key)).isNull()
        assertThat(nm.allNotifications).hasSize(1)
        assertThat(AlarmLedger(ctx).read().held).isEmpty()
    }

    private companion object {
        const val DAY = 24 * 60 * 60_000L
    }
}
