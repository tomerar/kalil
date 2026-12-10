package app.kalil.core.notify

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.reminders.Fire
import app.kalil.core.reminders.QuietHours
import app.kalil.core.reminders.ReminderRules
import app.kalil.core.reminders.ReminderSchedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Every AlarmManager alarm Kalil sets (004 G17, T446a). [kind] is the notification it leads to (null = a recompute
 * trigger that posts nothing); [ttlMin] is how late a missed alarm may still be caught up (null = always: a
 * silent refresh or a recompute). TTLs from G17; craving, weekly and daily-check values are the builder's choice.
 */
enum class AlarmChannel(val kind: NotificationKind?, val ttlMin: Int?) {
    WATER(NotificationKind.WATER, 30),
    MEAL(NotificationKind.MEAL, 45),
    WEIGH_IN(NotificationKind.WEIGH_IN, 120),
    FAST_WINDOW_OPENS(NotificationKind.FAST_PHASE, 15),
    FAST_WINDOW_CLOSES_SOON(NotificationKind.FAST_PHASE, 15),
    FAST_CUTOFF_SOON(NotificationKind.FAST_PHASE, 15),

    /** The ongoing fast notification's phase-edge refresh (FastingOngoing). */
    FAST_ONGOING(NotificationKind.FAST_ONGOING, null),
    MOVEMENT_WORKOUT(NotificationKind.MOVEMENT, 30),
    MOVEMENT_WORKOUT_LATER(NotificationKind.MOVEMENT, 30),
    MOVEMENT_NUDGE(NotificationKind.MOVEMENT, 30),
    MOVEMENT_MICRO(NotificationKind.MOVEMENT, 30),
    MOVEMENT_MICRO_LATER(NotificationKind.MOVEMENT, 30),
    MOVEMENT_WALK(NotificationKind.MOVEMENT, 30),

    /** The 10-minute craving wait ending (CravingTimer). */
    CRAVING(NotificationKind.CRAVING, 30),

    /** MessageDeliveryPolicy's next wake (ClaudeNotifier). */
    CLAUDE(NotificationKind.CLAUDE, 60),

    /** 008 FR-E10: the evening check (planned only by `CloseDayPlanner`, A-9). */
    CLOSE_DAY(NotificationKind.CLOSE_DAY, 120),

    /** B8: the next planned entry's `loggedAt > now` → recompute fasts and reminder conditions. */
    PLANNED_ENTRY(null, null),

    /** B17: a notification the gate held (HoldUntil); one request per held kind, TTL counts from quietEnd. */
    HELD(null, null),

    /** SM-T-14 (T447c): widgets refresh at the logical day start and at meal-window edges ([WidgetEdges]). */
    WIDGET_EDGE(null, null),

    /** 009 A-3: the earliest next dose across live medications (`MedAlarmPlanner`); fire posts every one due. */
    MED_DOSE(NotificationKind.MEDICATION, 180),

    /** 009 FR-RX15: the earliest unanswered due + 2 h — one follow-up per due, never a third. */
    MED_FOLLOW_UP(NotificationKind.MEDICATION, 120),

    /** 009 FR-RX61: the earliest medical-task reminder. */
    MED_TASK(NotificationKind.MED_TASK, 240),

    /**
     * 016 FR-MA51 (A-11): the earliest evening-before notice — silent on its own low channel; not dropped by a life
     * mode nor scaled by intensity (as D-82).
     */
    MED_EVE(NotificationKind.MEDICATION_EVE, 120),
}

/** A time from a planner: an absolute instant, or a local wall time resolved in the zone (B18). */
sealed interface Due {
    data class At(val epochMillis: Long) : Due

    data class Wall(val local: LocalDateTime) : Due
}

/**
 * One channel's saved state. [next] is the planner's regular next time (null = off); [snooze] a persisted "Later"
 * (SM-T-10); [conditionHolds] is the recomputed condition a catch-up needs (meal still not logged, still behind
 * pace — G17).
 */
data class ChannelInput(
    val channel: AlarmChannel,
    val next: Due? = null,
    val snooze: Snooze? = null,
    val conditionHolds: Boolean = true,
)

/**
 * A notification the gate held until [until] (epoch millis), persisted so a reboot re-arms it (B17). [retryAt]
 * (R3-04): a delivery that died before it posted is due again then — while the TTL still counts from [until].
 */
data class HeldNotification(
    val kind: NotificationKind,
    val until: Long,
    val conditionHolds: Boolean = true,
    val retryAt: Long? = null,
)

/** What the AlarmLedger knows about one request: when it was last armed and when it last fired. */
data class LedgerEntry(val scheduledAt: Long, val firedAt: Long? = null) {
    /** Due, but it never went off (Doze, OEM kill, phone off). */
    fun unfiredAt(now: Long): Boolean = scheduledAt <= now && (firedAt == null || firedAt < scheduledAt)
}

/** Everything the plan reads; all of it survives a reboot. [ledger] is keyed by [PlannedAlarm.requestKey]. */
data class AlarmState(
    val channels: List<ChannelInput> = emptyList(),
    val held: List<HeldNotification> = emptyList(),
    /** `loggedAt` of live entries; those after now are planned (G19, B8). */
    val plannedEntries: List<Long> = emptyList(),
    val ledger: Map<String, LedgerEntry> = emptyMap(),
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
)

/**
 * One alarm to arm. [requestKey] and [requestCode] are stable for the same request, so the coordinator can
 * replace in place and cancel whatever is missing from the plan. [catchUp] = a missed alarm fired now (G17).
 * [dueAt] (R2-01) = the due time this firing stands for: [at] for a regular alarm, the original due time for a
 * catch-up — delivery is idempotent per (request, due time), so the same firing never posts twice.
 */
data class PlannedAlarm(
    val channel: AlarmChannel,
    val at: Long,
    val requestKey: String,
    val requestCode: Int,
    val catchUp: Boolean = false,
    val dueAt: Long = at,
)

/** A regular schedule's next firing as an instant. */
data class TimedFire(val fire: Fire, val at: Long)

/**
 * T446a (004 G17, SM-T-07, SM-T-10, B8, B17, B18): from saved state + now + zone, the next alarm per request.
 * Pure and deterministic; the AlarmCoordinator (T446b) only arms what this returns and cancels the rest.
 *
 * Catch-up: a request that was due, never fired, is within its TTL and whose condition still holds fires now —
 * at most one per notification kind, the latest due wins; the rest count as missed and get their next regular
 * time. The coordinator writes every armed time to the ledger, so a loser is never caught up later.
 */
object AlarmPlan {
    const val REQUEST_BASE = 20_000
    private const val CHANNEL_STRIDE = 100
    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MIN = 24 * 60
    private const val HOUR_MIN = 60
    private const val MAX_STEPS = 4
    private const val HELD_NOTICE_TTL_MIN = 120

    /**
     * R2-01: a catch-up for an alarm due less than this ago waits until then — its own broadcast may still be on its
     * way (two alarms due at the same instant are delivered one at a time), so a recompute never re-arms it at once.
     */
    const val CATCH_UP_GRACE_MS = 30_000L

    /**
     * T583 (FR-L30, A-5 (3)): a backstop per channel — a channel that shows a notification is never armed sooner than
     * this after its own last firing, whatever its planner asks (the water loop of K-4 armed now + 1 s all day).
     */
    const val MIN_GAP_MS = 60_000L

    fun plan(state: AlarmState, now: Long, zone: ZoneId): List<PlannedAlarm> {
        val today = LogicalDay.of(now, zone, state.dayStartHour)
        val slots = state.channels.map { channelSlot(it, state.ledger, now, zone, today) } +
            state.held.map { heldSlot(it, state.ledger, now) } +
            plannedSlot(state.plannedEntries, state.ledger, now)
        // Something of the same kind already went off after this one was due → it is stale (no serial burst).
        val lastFired = slots.groupBy { it.group }.mapValues { (_, g) -> g.mapNotNull { it.firedAt }.maxOrNull() }
        val winners = slots.filter { it.catchUpDue(now, lastFired[it.group]) }
            .groupBy { it.group }
            .values.map { group -> group.maxWith(compareBy<Slot> { it.pastDue }.thenByDescending { it.key }) }
            .map { it.key }.toSet()
        return slots.mapNotNull { s ->
            when {
                s.key in winners -> s.pastDue!!.let { due ->
                    PlannedAlarm(s.channel, maxOf(now, due + CATCH_UP_GRACE_MS), s.key, s.code, true, due)
                }
                s.future != null -> PlannedAlarm(s.channel, s.gapped(s.future), s.key, s.code)
                else -> null
            }
        }.sortedWith(compareBy({ it.channel.ordinal }, { it.requestKey }))
    }

    /** The ledger/request key: the channel name, or `HELD:<kind>` for a held notification. */
    fun requestKey(channel: AlarmChannel, held: NotificationKind? = null): String =
        if (held == null) channel.name else "${channel.name}:${held.name}"

    /** A PendingIntent request code clear of every legacy code (4201, 5100–7799). */
    fun requestCode(channel: AlarmChannel, held: NotificationKind? = null): Int =
        REQUEST_BASE + channel.ordinal * CHANNEL_STRIDE + (held?.ordinal?.plus(1) ?: 0)

    /**
     * A wall time as an instant after [now] (B18): a time in a spring-forward gap moves forward by the gap; in a
     * fall-back overlap the earlier offset only, so a wall time never fires twice. Null when already passed.
     */
    fun resolve(local: LocalDateTime, zone: ZoneId, now: Long): Long? =
        ZonedDateTime.ofLocal(local, zone, null).toInstant().toEpochMilli().takeIf { it > now }

    /** A planner helper: the next firing of [schedule] after [now] on the wall clock, quiet hours skipped. */
    fun nextFire(schedule: ReminderSchedule, now: Long, zone: ZoneId, quiet: QuietHours): TimedFire? {
        val local = Instant.ofEpochMilli(now).atZone(zone)
        val date = local.toLocalDate()
        var after = local.hour * HOUR_MIN + local.minute
        repeat(MAX_STEPS) {
            val fire = ReminderRules.next(schedule, after, quiet) ?: return null
            val wall = date.plusDays(Math.floorDiv(fire.minute, DAY_MIN).toLong()).atTime(
                LocalTime.of(Math.floorMod(fire.minute, DAY_MIN) / HOUR_MIN, Math.floorMod(fire.minute, HOUR_MIN)),
            )
            resolve(wall, zone, now)?.let { return TimedFire(fire, it) }
            after = fire.minute
        }
        return null
    }

    private fun channelSlot(
        input: ChannelInput,
        ledger: Map<String, LedgerEntry>,
        now: Long,
        zone: ZoneId,
        today: LocalDate,
    ): Slot {
        val key = requestKey(input.channel)
        val entry = ledger[key]
        // A "Later" lives only on the logical day it was asked on (G18); it survives reboots (SM-T-10). 010 FR-L41: a
        // medication „אחר כך“ is a prescribed dose, not a habit nag — it rings at its time across the day start.
        val snooze = input.snooze?.takeIf { it.logicalDay == today || input.channel == AlarmChannel.MED_DOSE }
        val regular = when (val d = input.next) {
            is Due.At -> d.epochMillis.takeIf { it > now }
            is Due.Wall -> resolve(d.local, zone, now)
            null -> null
        }
        val snoozeFuture = snooze?.until?.takeIf { it > now }
        val future = listOfNotNull(regular, snoozeFuture).minOrNull()
        val missedSnooze = snooze?.until?.takeIf { it <= now && unfired(entry, it) }
        val missedArmed = entry?.takeIf { it.unfiredAt(now) }?.scheduledAt
        val pastDue = listOfNotNull(missedSnooze, missedArmed).maxOrNull()
        val code = requestCode(input.channel)
        return Slot(input.channel, input.channel.kind, key, code, future, pastDue, input.conditionHolds, entry?.firedAt)
    }

    /**
     * B17: until quietEnd it waits; after it, the TTL counts from quietEnd and it fires once. R3-04: a retry is due at
     * [HeldNotification.retryAt], but its TTL still counts from quietEnd — a retry never restarts it.
     */
    private fun heldSlot(held: HeldNotification, ledger: Map<String, LedgerEntry>, now: Long): Slot {
        val key = requestKey(AlarmChannel.HELD, held.kind)
        val due = maxOf(held.until, held.retryAt ?: held.until)
        val future = due.takeIf { it > now }
        val pastDue = due.takeIf { it <= now && unfired(ledger[key], it) }
        return Slot(
            channel = AlarmChannel.HELD,
            kind = held.kind,
            key = key,
            code = requestCode(AlarmChannel.HELD, held.kind),
            future = future,
            pastDue = pastDue,
            conditionHolds = held.conditionHolds,
            firedAt = ledger[key]?.firedAt,
            ttlMin = heldTtlMin(held.kind),
            ttlFrom = held.until,
        )
    }

    /** B8: the next planned entry; a passed one that never triggered a recompute triggers it now. */
    private fun plannedSlot(loggedAt: List<Long>, ledger: Map<String, LedgerEntry>, now: Long): Slot {
        val channel = AlarmChannel.PLANNED_ENTRY
        val key = requestKey(channel)
        val entry = ledger[key]
        val pastDue = entry?.takeIf { it.unfiredAt(now) }?.scheduledAt
        val future = loggedAt.filter { it > now }.minOrNull()
        return Slot(channel, null, key, requestCode(channel), future, pastDue, true, entry?.firedAt)
    }

    private fun unfired(entry: LedgerEntry?, due: Long): Boolean = entry?.firedAt?.let { it < due } ?: true

    /** Held kinds take the TTL of the channel that posts them (Claude 60); weekly/daily notices 120. */
    fun heldTtlMin(kind: NotificationKind): Int =
        AlarmChannel.entries.firstOrNull { it.kind == kind }?.ttlMin ?: HELD_NOTICE_TTL_MIN

    /** R3-04 (B17): a held [kind] whose TTL from quietEnd [until] is over at [now] is never delivered any more. */
    fun heldExpired(kind: NotificationKind, until: Long, now: Long): Boolean =
        now - until > heldTtlMin(kind) * MINUTE_MILLIS

    private data class Slot(
        val channel: AlarmChannel,
        val kind: NotificationKind?,
        val key: String,
        val code: Int,
        val future: Long?,
        val pastDue: Long?,
        val conditionHolds: Boolean,
        val firedAt: Long?,
        val ttlMin: Int? = channel.ttlMin,
        /** Where the TTL counts from (R3-04: a held retry's quietEnd); null = the due time. */
        val ttlFrom: Long? = null,
    ) {
        /** T583: never sooner than [MIN_GAP_MS] after this channel's own last firing (reminder channels only). */
        fun gapped(at: Long): Long = if (channel.kind == null ||
            firedAt == null
        ) {
            at
        } else {
            maxOf(at, firedAt + MIN_GAP_MS)
        }

        /** Catch-ups are limited per notification kind; a recompute trigger is its own group. */
        val group: Any get() = kind ?: key

        fun catchUpDue(now: Long, kindLastFired: Long?): Boolean {
            val due = pastDue ?: return false
            val inTtl = ttlMin == null || now - (ttlFrom ?: due) <= ttlMin * MINUTE_MILLIS
            return conditionHolds && inTtl && (kindLastFired == null || kindLastFired < due)
        }
    }
}
