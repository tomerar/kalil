package app.kalil.notify

import android.content.Context
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.AlarmPlan
import app.kalil.core.notify.LedgerEntry
import app.kalil.core.notify.NotificationKind
import app.kalil.core.notify.ReminderOutcome
import app.kalil.core.notify.Snooze
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** One request: when it was last armed (its due time) and when it last went off. */
@Serializable
data class LedgerRecord(val scheduledAt: Long? = null, val firedAt: Long? = null)

/** A persisted "Later" (SM-T-03, SM-T-10): [day] = the logical day it was asked on; [extra] e.g. the meal slot. */
@Serializable
data class SnoozeRecord(val until: Long, val day: String, val extra: String? = null) {
    fun snooze() = Snooze(until, LocalDate.parse(day))
}

/**
 * A notice the gate held until quiet hours end (B17): rendered when it was due, posted as it was. [open] is the
 * tap's Intent as a URI (Intent.toUri), so it survives a reboot.
 */
@Serializable
data class HeldNotice(val id: Int, val channelId: String, val title: String, val text: String, val open: String)

/**
 * [dispatchedAt] (R2-06, B17): its alarm went off and it is being posted — the record stays until the notice is
 * posted, so a process death in between never loses it ([AlarmLedger.revive]). [retryAt] (R3-04): when that revived
 * delivery is due again; [until] stays quietEnd, so the TTL never restarts.
 */
@Serializable
data class HeldRecord(
    val until: Long,
    val notice: HeldNotice,
    val dispatchedAt: Long? = null,
    val retryAt: Long? = null,
)

/** A due reminder that fired, or was due and never fired (OS kill, Doze) — the rolling reliability window. */
@Serializable
data class OutcomeRecord(val channel: String, val scheduledAt: Long, val fired: Boolean)

@Serializable
data class LedgerState(
    val entries: Map<String, LedgerRecord> = emptyMap(),
    val snoozes: Map<String, SnoozeRecord> = emptyMap(),
    val held: Map<String, HeldRecord> = emptyMap(),
    val outcomes: List<OutcomeRecord> = emptyList(),
    val lastBootAt: Long? = null,
    val lastReliabilityAlertAt: Long? = null,
    /** The ≤ 1.3 request codes were cancelled once (MY_PACKAGE_REPLACED, T446b). */
    val legacyCancelled: Boolean = false,
    /** T418 (G14): when each channel's smart nudge was posted (epoch millis, the last two days) — the pace spacing. */
    val nudges: Map<String, List<Long>> = emptyMap(),
    /** T418 "mute today": channel → the logical day (yyyy-MM-dd) it was muted on; device-local, survives a reboot. */
    val mutes: Map<String, String> = emptyMap(),
) {
    fun nudges(channel: AlarmChannel): List<Long> = nudges[channel.name].orEmpty()

    fun mutedDay(channel: AlarmChannel): LocalDate? =
        mutes[channel.name]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** What [AlarmPlan] reads: an entry never armed keeps its last firing (so a kind that fired is never re-caught). */
    fun planLedger(): Map<String, LedgerEntry> = entries.mapNotNull { (key, r) ->
        val at = r.scheduledAt ?: r.firedAt ?: return@mapNotNull null
        key to LedgerEntry(at, r.firedAt)
    }.toMap()

    fun outcomes(): List<ReminderOutcome> = outcomes.map { ReminderOutcome(it.scheduledAt, it.fired) }

    /** The last due [channel] reminder never arrived and none arrived since (Settings › Reminders, Today). */
    fun missedRecently(channel: AlarmChannel): Boolean =
        outcomes.lastOrNull { it.channel == channel.name }?.fired == false
}

/**
 * The AlarmLedger (004 G17, B11): `ReminderLog` generalised to every alarm Kalil sets, keyed by
 * [AlarmPlan.requestKey]. Device-local: a file in `noBackupFilesDir`, which Android backup never copies (the old
 * `reminder_log` prefs could travel in Auto Backup). Small JSON, atomic tmp → rename, behind a JVM lock — never a
 * coroutine Mutex, so it can't take part in a lock-order cycle (B5).
 */
class AlarmLedger(private val file: File) {
    constructor(context: Context) : this(File(context.noBackupFilesDir, FILE))

    fun read(): LedgerState = synchronized(lock) { load() }

    fun update(change: (LedgerState) -> LedgerState): LedgerState = synchronized(lock) {
        val next = change(load())
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(LedgerState.serializer(), next))
        check(tmp.renameTo(file)) { "Cannot save the alarm ledger" }
        next
    }

    /** The alarm for [key] went off at [now]; a passed snooze or hold of that request is used up. */
    fun fired(key: String, channel: AlarmChannel, held: NotificationKind?, now: Long) =
        update { s -> firedState(s, key, channel, held, now) }

    fun snooze(channel: AlarmChannel, snooze: Snooze, extra: String?) = update {
        it.copy(
            snoozes = it.snoozes + (channel.name to SnoozeRecord(snooze.until, snooze.logicalDay.toString(), extra)),
        )
    }

    fun clearSnooze(channel: AlarmChannel) = update { it.copy(snoozes = it.snoozes - channel.name) }

    /** T418: a smart nudge of [channel] was posted at [at]; only the last two days are kept. */
    fun nudged(channel: AlarmChannel, at: Long) = update {
        val kept = (it.nudges(channel) + at).filter { t -> t > at - NUDGE_KEEP_MILLIS }
        it.copy(nudges = it.nudges + (channel.name to kept))
    }

    /** T418 "mute today": [channel] stays quiet for the rest of logical [day]; its "Later" goes too. */
    fun mute(channel: AlarmChannel, day: LocalDate) = update {
        it.copy(mutes = it.mutes + (channel.name to day.toString()), snoozes = it.snoozes - channel.name)
    }

    fun hold(kind: NotificationKind, until: Long, notice: HeldNotice) =
        update { it.copy(held = it.held + (kind.name to HeldRecord(until, notice))) }

    fun booted(now: Long) = update { it.copy(lastBootAt = now) }

    private fun load(): LedgerState =
        runCatching { json.decodeFromString(LedgerState.serializer(), file.readText()) }.getOrDefault(LedgerState())

    companion object {
        const val FILE = "alarm-ledger.json"
        private const val WINDOW_MILLIS = 8 * 24 * 3_600_000L
        private const val NUDGE_KEEP_MILLIS = 2 * 24 * 3_600_000L
        private val lock = Any()
        private val json = Json { ignoreUnknownKeys = true }

        /** Claude's wake-ups and the ongoing fast refresh are not "reminders that must arrive". */
        private val UNCOUNTED = setOf(NotificationKind.CLAUDE, NotificationKind.FAST_ONGOING)

        fun counted(channel: AlarmChannel) = channel.kind != null && channel.kind !in UNCOUNTED

        /**
         * [s] after the alarm for [key] went off at [now]. [dueAt] (R3-03): the due time its broadcast carries — the
         * outcome is recorded for it (a recompute may have re-armed the entry meanwhile), and replaces a "missed" for
         * the same (channel, due time).
         */
        fun firedState(
            s: LedgerState,
            key: String,
            channel: AlarmChannel,
            held: NotificationKind?,
            now: Long,
            dueAt: Long? = null,
        ): LedgerState {
            val old = s.entries[key] ?: LedgerRecord()
            val due = dueAt ?: old.scheduledAt ?: now
            val outcome = OutcomeRecord(channel.name, due, true).takeIf { counted(channel) }
            val earlier = s.outcomes.filterNot { it.channel == channel.name && it.scheduledAt == due && !it.fired }
            // R2-06 (B17): a held notice is only marked; it goes once it was posted ([posted]).
            val dispatched = held?.let { k -> s.held[k.name]?.let { k.name to it.copy(dispatchedAt = now) } }
            return s.copy(
                entries = s.entries + (key to old.copy(firedAt = now)),
                snoozes = s.snoozes.filterNot { (c, r) -> c == channel.name && r.until <= now },
                held = if (dispatched == null) s.held else s.held + dispatched,
                outcomes = trim(earlier + listOfNotNull(outcome), now),
            )
        }

        /** R2-06: the held [kind] dispatched at [dispatchedAt] was posted (or dropped by the gate) — it is done. */
        fun posted(s: LedgerState, kind: NotificationKind, dispatchedAt: Long): LedgerState {
            if (s.held[kind.name]?.dispatchedAt != dispatchedAt) return s // held again meanwhile: it stays
            return s.copy(held = s.held - kind.name)
        }

        /**
         * R2-06 (B17): a held notice dispatched more than [STUCK_MILLIS] ago and never posted — the process died in
         * between — is due again now (a new due time, so its catch-up is a new firing, delivered once). R3-04: the
         * retry has its own due time ([HeldRecord.retryAt]); [HeldRecord.until] stays quietEnd, so the TTL counts from
         * it — and a notice past its TTL is dropped, never retried again.
         */
        fun revive(s: LedgerState, now: Long): LedgerState {
            val stuck = s.held.filterValues { h -> h.dispatchedAt != null && h.dispatchedAt < now - STUCK_MILLIS }
            if (stuck.isEmpty()) return s
            val expired = stuck.filter { (k, h) ->
                NotificationKind.entries.firstOrNull { it.name == k }
                    ?.let { AlarmPlan.heldExpired(it, h.until, now) } ?: true
            }.keys
            val retried = (stuck - expired).mapValues { (_, h) -> h.copy(retryAt = now, dispatchedAt = null) }
            return s.copy(held = s.held - expired + retried)
        }

        /** Longer than any delivery takes (a receiver's goAsync gets about 10 s). */
        const val STUCK_MILLIS = 60_000L

        /** The reliability window is 7 days (ReminderReliability); keep one more for the boundary. */
        fun trim(outcomes: List<OutcomeRecord>, now: Long) = outcomes.filter { it.scheduledAt > now - WINDOW_MILLIS }
    }
}
