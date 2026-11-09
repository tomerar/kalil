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

/** T449 re-review #3: the alarm findings R3-03, R3-04 and R3-07 (b). Sat 2026-11-07 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class T449Fixes3AlarmTest : FlowTest() {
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

    private suspend fun receive(c: AlarmCoordinator, key: String, due: Long?) {
        c.dispatching(key, due)?.let { c.deliver(it) }
    }

    private fun advanceTo(time: Long) {
        if (time > t.clock.millis()) t.advance(time - t.clock.millis())
    }

    /** The workout reminder and the movement nudge (one kind, MOVEMENT), both due at [due]. */
    private class TwoMovement(val due: Long) : AlarmPlanner {
        override val channels = setOf(AlarmChannel.MOVEMENT_WORKOUT, AlarmChannel.MOVEMENT_NUDGE)
        val posted = mutableListOf<AlarmChannel>()

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> =
            channels.map { c -> ChannelInput(c, next = Due.At(if (c in posted) due + DAY else due)) }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) {
            posted += channel
        }
    }

    // ---- R3-03 (S3) -----------------------------------------------------------------------------------------------

    @Test
    fun `R3-03 two reminders of one kind due at the same instant never record a false missed`() = runTest {
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        val due = at(7, 14)
        val p = TwoMovement(due).also { c.attach(it) }
        c.recompute()

        advanceTo(due + 1_000) // 14:00:01: both went off; the nudge's broadcast is still queued
        receive(c, "MOVEMENT_WORKOUT", due) // the workout reminder: posted, everything recomputed
        assertThat(AlarmLedger(ctx).read().outcomes.filterNot { it.fired }).isEmpty() // not "missed" yet
        receive(c, "MOVEMENT_NUDGE", due) // the nudge's own broadcast arrives

        val ledger = AlarmLedger(ctx).read()
        assertThat(p.posted).containsExactly(AlarmChannel.MOVEMENT_WORKOUT, AlarmChannel.MOVEMENT_NUDGE)
        assertThat(ledger.outcomes.filterNot { it.fired }).isEmpty()
        // Its outcome is the firing it stands for (the broadcast's due time), not the time it was re-armed for.
        assertThat(ledger.outcomes.filter { it.channel == "MOVEMENT_NUDGE" }.map { it.scheduledAt })
            .containsExactly(due)
        assertThat(ledger.missedRecently(AlarmChannel.MOVEMENT_NUDGE)).isFalse()
    }

    // ---- R3-04 (S3) -----------------------------------------------------------------------------------------------

    private suspend fun heldWeekly(c: AlarmCoordinator): Armed {
        ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("weekly", "w", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(ctx, app.kalil.MainActivity::class.java).toUri(0)
        hours(9.75) // 22:45: quiet hours
        assertThat(c.notice(NotificationKind.WEEKLY_SUMMARY, notice(open))).isTrue()
        return armed(KEY)!!.also { assertThat(it.at).isEqualTo(at(8, 7)) }
    }

    private fun notice(open: String) = HeldNotice(7, "weekly", "Week", "x", open)

    @Test
    fun `R3-04 B17 a held notice whose delivery keeps dying keeps its TTL from quietEnd and is dropped after it`() =
        runTest {
            val held = heldWeekly(AlarmCoordinator.local(ctx, t.db, t.dayClock))
            advanceTo(held.at) // 07:00: the alarm goes off …
            assertThat(AlarmCoordinator.local(ctx, t.db, t.dayClock).dispatching(KEY, held.due)).isNotNull() // … dies

            repeat(STEPS) {
                // every 15 minutes a new process starts, its retry goes off, and the process dies again
                hours(0.25)
                val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
                c.recompute()
                AlarmLedger(ctx).read().held["WEEKLY_SUMMARY"]?.let { assertThat(it.until).isEqualTo(at(8, 7)) }
                armed(KEY)?.let { retry ->
                    advanceTo(retry.at)
                    c.dispatching(KEY, retry.due)
                }
            }
            // 10:00, past the 120-minute TTL from quietEnd (07:00): no more retries, nothing left to post.
            AlarmCoordinator.local(ctx, t.db, t.dayClock).recompute()
            assertThat(armed(KEY)).isNull()
            assertThat(AlarmLedger(ctx).read().held).isEmpty()
            assertThat(nm.allNotifications).isEmpty()
        }

    // ---- R3-07 (b) (S3) -------------------------------------------------------------------------------------------

    @Test
    fun `R3-07 B17 a kill between notify and posted re-posts the held notice once under its id - at-least-once`() =
        runTest {
            val first = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            val held = heldWeekly(first)
            advanceTo(held.at) // 07:00
            val d = first.dispatching(KEY, held.due)!!
            first.notice(NotificationKind.WEEKLY_SUMMARY, d.heldNotice!!, release = true) // notify() …
            assertThat(nm.allNotifications).hasSize(1) // … and the process dies before posted()

            val after = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            hours(0.05) // 07:03, a new process
            after.recompute()
            val retry = armed(KEY)!!
            advanceTo(retry.at)
            receive(after, KEY, retry.due) // posted again under the same id: it replaces the first post

            assertThat(nm.allNotifications).hasSize(1)
            repeat(2) {
                hours(1)
                after.recompute()
            }
            assertThat(armed(KEY)).isNull()
            assertThat(AlarmLedger(ctx).read().held).isEmpty()
            assertThat(nm.allNotifications).hasSize(1)
        }

    private companion object {
        const val DAY = 24 * 60 * 60_000L
        const val KEY = "HELD:WEEKLY_SUMMARY"
        const val STEPS = 12
    }
}
