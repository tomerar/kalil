package app.kalil.qa

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.backup.BackupSeed
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.ChannelInput
import app.kalil.notify.AlarmCoordinator
import app.kalil.notify.AlarmPlanner
import app.kalil.notify.FireContext
import app.kalil.notify.LedgerRecord
import app.kalil.notify.PlanContext
import app.kalil.notify.ReminderRepository
import app.kalil.notify.ReminderScheduler
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDateTime
import java.time.ZoneId

/** T449 re-review #1: the AlarmCoordinator defects NEW-08 and NEW-09, reproduced first. 13:00 Bangkok. */
@RunWith(AndroidJUnit4::class)
class T449AlarmFixesTest : FlowTest() {
    @Before fun grant() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun at(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 11, day, h, m).atZone(bangkok).toInstant().toEpochMilli()

    /** A planner whose inputs wait for [gate]: a recompute that is still running. */
    private class SlowPlanner(val reading: CompletableDeferred<Unit>, val gate: CompletableDeferred<Unit>) :
        AlarmPlanner {
        override val channels = emptySet<AlarmChannel>()

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> {
            reading.complete(Unit)
            gate.await()
            return emptyList()
        }

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) = Unit
    }

    @Test
    fun `NEW-08 a recompute in flight never arms a catch-up for a firing that is being dispatched`() = runTest {
        BackupSeed.seed(t.db) // lunch window 12:30–14:00 → meal reminder at 14:45
        t.db.foodEntryDao().all().forEach { food.softDelete(it.id) }
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock, c).apply { createChannels() }
        c.recompute()
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(7, 14, 45))
        hours(1.75) // 14:45: the alarm goes off …
        val reading = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        c.attach(SlowPlanner(reading, gate))
        val inFlight = launch { c.recompute() } // … while a recompute (a data change) has read the ledger
        reading.await()
        c.dispatching("MEAL") // AlarmTriggerReceiver.onReceive, first thing: this firing is being delivered
        gate.complete(Unit)
        inFlight.join()
        // No catch-up "now" for the same firing (it would post the reminder twice): the next regular one is armed.
        assertThat(FakeAlarms.keys()["MEAL"]).isEqualTo(at(8, 14, 45))
    }

    @Test
    fun `NEW-08 dispatching records the firing at once, before any delivery work`() = runTest {
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        val due = t.clock.millis() - 60_000L
        c.ledger.update { it.copy(entries = mapOf("MEAL" to LedgerRecord(scheduledAt = due))) }
        val d = c.dispatching("MEAL")!!
        assertThat(d.dueAt).isEqualTo(due)
        assertThat(c.ledger.read().entries.getValue("MEAL").firedAt).isEqualTo(t.clock.millis())
        assertThat(c.dispatching("NOT_A_CHANNEL")).isNull()
    }

    /** A planner that throws: its channels are not managed by this recompute. */
    private class BrokenPlanner : AlarmPlanner {
        override val channels = setOf(AlarmChannel.WATER)

        override suspend fun inputs(ctx: PlanContext): List<ChannelInput> = error("planner bug")

        override suspend fun fire(channel: AlarmChannel, ctx: FireContext) = Unit
    }

    @Test
    fun `NEW-09 a planner that throws never makes reliability count the same missed alarm again and again`() =
        runTest {
            val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
            c.attach(BrokenPlanner())
            val due = t.clock.millis() - 60 * 60_000L
            c.ledger.update { it.copy(entries = mapOf("WATER" to LedgerRecord(scheduledAt = due))) }
            repeat(3) { c.recompute() } // every trigger recomputes
            assertThat(c.ledger.read().outcomes.filter { it.channel == "WATER" && !it.fired }).isEmpty()
        }

    @Test
    fun `NEW-09 guard - a managed channel's missed alarm is counted once`() = runTest {
        BackupSeed.seed(t.db)
        val c = AlarmCoordinator.local(ctx, t.db, t.dayClock)
        ReminderScheduler(ctx, t.db, ReminderRepository(t.db, t.dayClock), t.dayClock, c).apply { createChannels() }
        val due = t.clock.millis() - 3 * 60 * 60_000L // 10:00 water, never fired (Doze), long past its TTL
        c.ledger.update { it.copy(entries = mapOf("WATER" to LedgerRecord(scheduledAt = due))) }
        repeat(3) { c.recompute() }
        val missed = c.ledger.read().outcomes.filter { it.channel == "WATER" && !it.fired }
        assertThat(missed.map { it.scheduledAt }).containsExactly(due)
    }
}
