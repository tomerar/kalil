package app.kalil.core.notify

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.notify.AlarmChannel.CLAUDE
import app.kalil.core.notify.AlarmChannel.FAST_CUTOFF_SOON
import app.kalil.core.notify.AlarmChannel.FAST_WINDOW_OPENS
import app.kalil.core.notify.AlarmChannel.HELD
import app.kalil.core.notify.AlarmChannel.MEAL
import app.kalil.core.notify.AlarmChannel.MOVEMENT_MICRO
import app.kalil.core.notify.AlarmChannel.MOVEMENT_MICRO_LATER
import app.kalil.core.notify.AlarmChannel.MOVEMENT_WALK
import app.kalil.core.notify.AlarmChannel.PLANNED_ENTRY
import app.kalil.core.notify.AlarmChannel.WATER
import app.kalil.core.notify.AlarmChannel.WEIGH_IN
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderSchedule
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** T446a (G17, SM-T-07, SM-T-10, B8, B17, B18): the next alarm per request from saved state. */
class AlarmPlanTest {
    private val jerusalem = ZoneId.of("Asia/Jerusalem")
    private val quiet = QuietHours(22 * 60 + 30, 7 * 60)
    private val min = 60_000L

    /** Night-time schedules in the DST tests need no quiet hours. */
    private val noQuiet = QuietHours(0, 0)

    /** Local Jerusalem wall time on 2026-11-[day] (standard time, +02:00). */
    private fun at(day: Int, hour: Int, minute: Int = 0): Long = wall(2026, 11, day, hour, minute)

    private fun wall(y: Int, m: Int, d: Int, h: Int, mi: Int): Long =
        LocalDateTime.of(y, m, d, h, mi).atZone(jerusalem).toInstant().toEpochMilli()

    private fun local(day: Int, hour: Int, minute: Int = 0) = Due.Wall(LocalDateTime.of(2026, 11, day, hour, minute))

    private fun plan(state: AlarmState, now: Long) = AlarmPlan.plan(state, now, jerusalem)

    private fun List<PlannedAlarm>.of(channel: AlarmChannel) = single { it.channel == channel }

    /** What the coordinator does: every armed time goes to the ledger; catch-ups fire right away. */
    private fun applyAndFire(state: AlarmState, alarms: List<PlannedAlarm>, now: Long): AlarmState {
        val ledger = state.ledger.toMutableMap()
        alarms.forEach { a ->
            ledger[a.requestKey] = if (a.catchUp) LedgerEntry(now, firedAt = now) else LedgerEntry(a.at)
        }
        return state.copy(ledger = ledger)
    }

    @Test
    fun `F28_I4 SM-T-07 a Doze-delayed alarm that never fired is caught up once`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(11, 13, 45))),
            ledger = mapOf("MEAL" to LedgerEntry(scheduledAt = at(10, 13, 45))),
        )
        val now = at(10, 14, 0)
        val first = plan(state, now)
        // R2-01: the catch-up keeps the due time it stands for (13:45), so the same firing is delivered once.
        assertThat(first).containsExactly(
            PlannedAlarm(MEAL, now, "MEAL", AlarmPlan.requestCode(MEAL), catchUp = true, dueAt = at(10, 13, 45)),
        )

        // Fired now, then re-armed: tomorrow's regular time, no second catch-up.
        val after = applyAndFire(state, first, now)
        assertThat(plan(after, now + min).of(MEAL)).isEqualTo(
            PlannedAlarm(MEAL, at(11, 13, 45), "MEAL", AlarmPlan.requestCode(MEAL)),
        )
    }

    @Test
    fun `R2-01 an alarm due a moment ago is caught up only after the grace - its own broadcast may be on its way`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(11, 13, 45))),
            ledger = mapOf("MEAL" to LedgerEntry(scheduledAt = at(10, 13, 45))),
        )
        val justDue = at(10, 13, 45) + 1_000
        val alarm = plan(state, justDue).of(MEAL)
        assertThat(alarm.catchUp).isTrue()
        assertThat(alarm.at).isEqualTo(at(10, 13, 45) + AlarmPlan.CATCH_UP_GRACE_MS)
        assertThat(alarm.dueAt).isEqualTo(at(10, 13, 45))
        assertThat(plan(state, at(10, 13, 50)).of(MEAL).at).isEqualTo(at(10, 13, 50)) // long past: at once
    }

    @Test
    fun `SM-T-07 an alarm that did fire is not caught up`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(11, 13, 45))),
            ledger = mapOf("MEAL" to LedgerEntry(at(10, 13, 45), firedAt = at(10, 13, 46))),
        )
        assertThat(plan(state, at(10, 14, 0)).of(MEAL).catchUp).isFalse()
    }

    @Test
    fun `G17 a missed alarm older than its TTL counts as missed and is not fired`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(11, 13, 45))),
            ledger = mapOf("MEAL" to LedgerEntry(at(10, 13, 45))),
        )
        // Meal TTL = 45 min: 13:45 + 46 min is too late.
        val alarm = plan(state, at(10, 14, 31)).of(MEAL)
        assertThat(alarm.catchUp).isFalse()
        assertThat(alarm.at).isEqualTo(at(11, 13, 45))
        assertThat(plan(state, at(10, 14, 30)).of(MEAL).catchUp).isTrue()
    }

    @Test
    fun `G17 a catch-up needs its condition to still hold`() {
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(11, 13, 45), conditionHolds = false)),
            ledger = mapOf("MEAL" to LedgerEntry(at(10, 13, 45))),
        )
        val alarm = plan(state, at(10, 14, 0)).of(MEAL)
        assertThat(alarm.catchUp).isFalse()
        assertThat(alarm.at).isEqualTo(at(11, 13, 45))
    }

    @Test
    fun `G17 TTLs per channel`() {
        assertThat(MEAL.ttlMin).isEqualTo(45)
        assertThat(WATER.ttlMin).isEqualTo(30)
        assertThat(WEIGH_IN.ttlMin).isEqualTo(120)
        assertThat(MOVEMENT_MICRO.ttlMin).isEqualTo(30)
        assertThat(FAST_WINDOW_OPENS.ttlMin).isEqualTo(15)
        assertThat(CLAUDE.ttlMin).isEqualTo(60)
    }

    @Test
    fun `F28_G3 (G17) phone off 22-00 to 08-00 gives at most one alarm per kind`() {
        val now = at(11, 8, 0)
        val missed = mapOf(
            MEAL to at(10, 21, 45),
            WEIGH_IN to at(11, 7, 30),
            WATER to at(11, 7, 45),
            MOVEMENT_MICRO to at(11, 7, 40),
            MOVEMENT_WALK to at(11, 7, 50),
            FAST_WINDOW_OPENS to at(11, 7, 55),
            FAST_CUTOFF_SOON to at(10, 21, 30),
            CLAUDE to at(11, 7, 50),
        )
        val state = AlarmState(
            channels = missed.keys.map { ChannelInput(it, next = local(12, 9, 0)) },
            held = listOf(HeldNotification(NotificationKind.CLAUDE, until = at(11, 7, 0))),
            ledger = missed.entries.associate { (c, t) -> c.name to LedgerEntry(t) },
        )
        val alarms = plan(state, now)
        val caughtUp = alarms.filter { it.catchUp }
        assertThat(
            caughtUp.map {
                it.channel
            },
        ).containsExactly(WEIGH_IN, WATER, FAST_WINDOW_OPENS, MOVEMENT_WALK, CLAUDE)
        assertThat(caughtUp.groupBy { it.channel.kind }.values.map { it.size }).containsNoneOf(2, 3, 4)
        assertThat(caughtUp.map { it.at }.distinct()).containsExactly(now)

        // After they fire, the next recompute catches nothing else up (no serial burst).
        val after = applyAndFire(state, alarms, now)
        assertThat(plan(after, now + min).filter { it.catchUp }).isEmpty()
        assertThat(plan(after, now + 2 * min).filter { it.catchUp }).isEmpty()
    }

    @Test
    fun `B18 DST spring-forward in Asia-Jerusalem moves a wall time in the gap forward`() {
        // 2026-03-27 02:00 +02:00 → 03:00 +03:00.
        val before = wall(2026, 3, 27, 1, 0)
        assertThat(jerusalem.rules.getOffset(java.time.Instant.ofEpochMilli(before))).isEqualTo(ZoneOffset.ofHours(2))
        val inGap = LocalDateTime.of(2026, 3, 27, 2, 30)
        assertThat(AlarmPlan.resolve(inGap, jerusalem, before))
            .isEqualTo(LocalDateTime.of(2026, 3, 27, 3, 30).atOffset(ZoneOffset.ofHours(3)).toInstant().toEpochMilli())

        val daily = AlarmPlan.nextFire(ReminderSchedule.Daily(2 * 60 + 30), before, jerusalem, noQuiet)
        assertThat(daily?.at).isEqualTo(before + 90 * min)

        // 07:30 stays 07:30 on the 23-hour day.
        val weigh = AlarmPlan.nextFire(ReminderSchedule.Daily(7 * 60 + 30), before, jerusalem, quiet)
        assertThat(weigh?.at)
            .isEqualTo(LocalDateTime.of(2026, 3, 27, 7, 30).atOffset(ZoneOffset.ofHours(3)).toInstant().toEpochMilli())
    }

    @Test
    fun `B18 DST fall-back in Asia-Jerusalem fires a repeated wall time once`() {
        // 2026-10-25 02:00 +03:00 → 01:00 +02:00: 01:30 happens twice.
        val firstHalfPast = LocalDateTime.of(2026, 10, 25, 1, 30).atOffset(ZoneOffset.ofHours(3)).toInstant()
        val daily = ReminderSchedule.Daily(60 + 30)
        val early = firstHalfPast.minusSeconds(3600).toEpochMilli()
        assertThat(AlarmPlan.nextFire(daily, early, jerusalem, noQuiet)?.at).isEqualTo(firstHalfPast.toEpochMilli())

        // 01:20 the second time (+02:00): 01:30 already fired → tomorrow, not the repeated hour.
        val secondTime = LocalDateTime.of(2026, 10, 25, 1, 20).atOffset(ZoneOffset.ofHours(2)).toInstant()
        assertThat(AlarmPlan.nextFire(daily, secondTime.toEpochMilli(), jerusalem, noQuiet)?.at)
            .isEqualTo(LocalDateTime.of(2026, 10, 26, 1, 30).atZone(jerusalem).toInstant().toEpochMilli())

        // 07:30 stays 07:30 on the 25-hour day.
        val weigh = AlarmPlan.nextFire(ReminderSchedule.Daily(7 * 60 + 30), early, jerusalem, quiet)
        assertThat(weigh?.at)
            .isEqualTo(LocalDateTime.of(2026, 10, 25, 7, 30).atOffset(ZoneOffset.ofHours(2)).toInstant().toEpochMilli())
    }

    @Test
    fun `B18 a wall time inside quiet hours is skipped`() {
        val now = at(10, 21, 0)
        val water = AlarmPlan.nextFire(ReminderSchedule.Interval(120, 7 * 60, 23 * 60), now, jerusalem, quiet)
        // 23:00 is in quiet hours (22:30–07:00) → 07:00 tomorrow.
        assertThat(water?.at).isEqualTo(at(11, 7, 0))
    }

    @Test
    fun `B8 a planned entry gets an alarm at its time`() {
        val state = AlarmState(plannedEntries = listOf(at(10, 9, 0), at(10, 20, 0), at(10, 19, 0)))
        val alarm = plan(state, at(10, 12, 0)).of(PLANNED_ENTRY)
        assertThat(alarm.at).isEqualTo(at(10, 19, 0))
        assertThat(alarm.catchUp).isFalse()
    }

    @Test
    fun `B8 a planned entry whose time passed while the phone was off triggers one recompute`() {
        val state = AlarmState(
            plannedEntries = listOf(at(10, 19, 0)),
            ledger = mapOf("PLANNED_ENTRY" to LedgerEntry(at(10, 19, 0))),
        )
        val now = at(11, 8, 0)
        val first = plan(state, now)
        assertThat(first.of(PLANNED_ENTRY).catchUp).isTrue()
        assertThat(plan(applyAndFire(state, first, now), now + min)).isEmpty()
    }

    @Test
    fun `F28_I5 (B17) a held Claude message is re-armed after a reboot at quietEnd`() {
        val held = HeldNotification(NotificationKind.CLAUDE, until = at(11, 7, 0))
        val state = AlarmState(held = listOf(held))
        val alarm = plan(state, at(11, 3, 0)).of(HELD)
        assertThat(alarm.at).isEqualTo(at(11, 7, 0))
        assertThat(alarm.requestKey).isEqualTo("HELD:CLAUDE")
        assertThat(alarm.requestCode).isEqualTo(AlarmPlan.requestCode(HELD, NotificationKind.CLAUDE))
    }

    @Test
    fun `R3-04 (B17) a held retry is due at its own time but its TTL still counts from quietEnd`() {
        val held = HeldNotification(NotificationKind.CLAUDE, until = at(11, 7, 0), retryAt = at(11, 7, 50))
        // The 07:00 delivery died; a retry at 07:50 is still within Claude's 60 minutes from 07:00 …
        val ledger = mapOf("HELD:CLAUDE" to LedgerEntry(at(11, 7, 0), firedAt = at(11, 7, 0)))
        val retry = plan(AlarmState(held = listOf(held), ledger = ledger), at(11, 7, 50)).of(HELD)
        assertThat(retry.catchUp).isTrue()
        assertThat(retry.dueAt).isEqualTo(at(11, 7, 50))
        // … one at 08:01 is not: the retry never restarted the TTL.
        val late = held.copy(retryAt = at(11, 8, 1))
        assertThat(plan(AlarmState(held = listOf(late), ledger = ledger), at(11, 8, 1))).isEmpty()
        assertThat(AlarmPlan.heldExpired(NotificationKind.CLAUDE, at(11, 7, 0), at(11, 8, 1))).isTrue()
    }

    @Test
    fun `F28_I5 (B17) a held message missed at quietEnd is delivered once within the TTL counted from quietEnd`() {
        val state = AlarmState(held = listOf(HeldNotification(NotificationKind.CLAUDE, until = at(11, 7, 0))))
        val now = at(11, 7, 40)
        val first = plan(state, now)
        assertThat(first.of(HELD).catchUp).isTrue()
        assertThat(plan(applyAndFire(state, first, now), now + min)).isEmpty()
        // Claude TTL 60 from 07:00.
        assertThat(plan(state, at(11, 8, 1))).isEmpty()
    }

    @Test
    fun `SM-T-10 a snooze survives a reboot`() {
        val today = LogicalDay.of(at(10, 13, 0), jerusalem)
        val state = AlarmState(
            channels = listOf(
                ChannelInput(MEAL, next = local(11, 13, 45), snooze = Snooze(at(10, 13, 30), today)),
                ChannelInput(MOVEMENT_MICRO_LATER, snooze = Snooze(at(10, 13, 40), today)),
            ),
        )
        // Rebooted at 13:10: both come back at their snoozed time.
        val alarms = plan(state, at(10, 13, 10))
        assertThat(alarms.of(MEAL).at).isEqualTo(at(10, 13, 30))
        assertThat(alarms.of(MOVEMENT_MICRO_LATER).at).isEqualTo(at(10, 13, 40))
    }

    @Test
    fun `SM-T-10 a snooze due while the phone was off is caught up once`() {
        val today = LogicalDay.of(at(10, 13, 0), jerusalem)
        val state = AlarmState(
            channels = listOf(ChannelInput(MOVEMENT_MICRO_LATER, snooze = Snooze(at(10, 13, 30), today))),
        )
        val now = at(10, 13, 50)
        val first = plan(state, now)
        assertThat(first.of(MOVEMENT_MICRO_LATER).catchUp).isTrue()
        assertThat(plan(applyAndFire(state, first, now), now + min)).isEmpty()
    }

    @Test
    fun `F28_R2 (G18) a snooze from an earlier logical day is dropped`() {
        val yesterday = LogicalDay.of(at(9, 23, 0), jerusalem)
        val state = AlarmState(
            channels = listOf(ChannelInput(MEAL, next = local(10, 13, 45), snooze = Snooze(at(10, 5, 0), yesterday))),
        )
        assertThat(plan(state, at(10, 4, 30)).of(MEAL).at).isEqualTo(at(10, 13, 45))
    }

    @Test
    fun `G17 the plan is stable and request codes are unique and clear of legacy codes`() {
        val state = AlarmState(
            channels = AlarmChannel.entries.filter { it != HELD && it != PLANNED_ENTRY }
                .map { ChannelInput(it, next = local(10, 20, 0)) }.reversed(),
            held = NotificationKind.entries.map { HeldNotification(it, at(11, 7, 0)) },
            plannedEntries = listOf(at(10, 21, 0)),
        )
        val now = at(10, 12, 0)
        val first = plan(state, now)
        assertThat(plan(state, now)).isEqualTo(first)
        assertThat(first.map { it.channel.ordinal }).isInOrder()
        assertThat(first.map { it.requestKey }).containsNoDuplicates()
        assertThat(first.map { it.requestCode }).containsNoDuplicates()
        assertThat(first.map { it.requestCode }.all { it >= AlarmPlan.REQUEST_BASE }).isTrue()
    }
}
