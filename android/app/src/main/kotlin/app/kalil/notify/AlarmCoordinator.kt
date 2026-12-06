package app.kalil.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.kalil.R
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.notify.AlarmChannel
import app.kalil.core.notify.AlarmPlan
import app.kalil.core.notify.AlarmState
import app.kalil.core.notify.ChannelInput
import app.kalil.core.notify.CloseDayMark
import app.kalil.core.notify.GateDecision
import app.kalil.core.notify.GateSettings
import app.kalil.core.notify.GateState
import app.kalil.core.notify.HeldNotification
import app.kalil.core.notify.NotificationGate
import app.kalil.core.notify.NotificationKind
import app.kalil.core.notify.PlannedAlarm
import app.kalil.data.KalilDatabase
import app.kalil.data.repo.DayClock
import app.kalil.data.settings.IntensitySource
import app.kalil.lifemode.LifeModeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArraySet
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/** What a planner reads when the coordinator recomputes: one clock reading, the saved ledger. */
class PlanContext(val now: Long, val zone: ZoneId, val ledger: LedgerState)

/**
 * One alarm going off: [dueAt] = the time it was armed for (a catch-up's is past);
 * [snoozeExtra] e.g. the meal slot of a "Later".
 */
class FireContext(val now: Long, val dueAt: Long, val snoozeExtra: String? = null)

/**
 * A pure planner (T446b): it never touches AlarmManager. It says when each of its channels should go off next
 * (from saved state only) and what to show when one does — through the gate ([AlarmCoordinator.post]).
 */
interface AlarmPlanner {
    val channels: Set<AlarmChannel>

    suspend fun inputs(ctx: PlanContext): List<ChannelInput>

    suspend fun fire(channel: AlarmChannel, ctx: FireContext)

    /** B8: a planned entry's time came — conditions that read it (the fast) are brought up to date first. */
    suspend fun onPlannedEntry() = Unit

    /**
     * BUG-090 (F19_R1): what can be shown changed for [changed] (notifications or a channel turned on/off) — a
     * planner that shows something ongoing (the fast) brings it up now instead of at its next edge.
     */
    suspend fun onNotifyAccessChanged(changed: Set<AlarmChannel>) = Unit
}

/**
 * T446b/T447a (004 G16, G17, D-54): the one owner of AlarmManager and the one door for every notification.
 *
 * - [recompute] is idempotent and reads saved state only (planners, the device-local [AlarmLedger], planned
 *   entries): it arms what [AlarmPlan] returns, records each armed time, and cancels the rest. One Mutex; it runs
 *   only after a commit, never inside a Room transaction (B5: DataMutex → transaction → this mutex).
 * - Every trigger calls it: an alarm, boot, update, a clock or zone change, settings, quiet hours, restore, and
 *   every database change that can move a reminder ([start]).
 * - [post] / [notice] put every notification through [NotificationGate]: post, hold (persisted, re-armed after a
 *   reboot — B17) or drop. No poster checks quiet hours or life modes on its own any more.
 */
@Singleton
class AlarmCoordinator(
    private val context: Context,
    private val clock: DayClock,
    /** Null for a coordinator built by hand without a database: default quiet hours, Normal, no planned entries. */
    private val db: KalilDatabase?,
    private val intensity: IntensitySource,
    val ledger: AlarmLedger,
    private val registered: () -> Collection<AlarmPlanner>,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        db: KalilDatabase,
        clock: DayClock,
        intensity: IntensitySource,
        planners: Provider<Set<@JvmSuppressWildcards AlarmPlanner>>,
    ) : this(context, clock, db, intensity, AlarmLedger(context), { planners.get() })

    private val reminders = db?.let { ReminderRepository(it, clock) }
    private val lifeModes = db?.let { LifeModeRepository(it, clock) }

    private suspend fun quietHours() = reminders?.quietHours() ?: ReminderRepository.DEFAULT_QUIET

    private val mutex = Mutex()
    private val attached = CopyOnWriteArraySet<AlarmPlanner>()
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    /** A planner built by hand (tests) joins its coordinator; Hilt's planners come from the multibinding too. */
    fun attach(planner: AlarmPlanner) {
        attached += planner
    }

    private fun planners(): List<AlarmPlanner> = (registered() + attached).distinct()

    /** The intensity the planners scale by (DR-02). */
    suspend fun intensity() = intensity.intensity()

    /**
     * Re-arms everything from saved state. Safe to call any number of times, from any trigger. T583 (A-6):
     * [onlyIfNotifyChanged] — there is no broadcast for a runtime permission grant, so the app re-checks when it comes
     * to the foreground (and back from the permission dialog or system settings): one recompute only when what can be
     * shown changed since the last one.
     */
    suspend fun recompute(onlyIfNotifyChanged: Boolean = false) {
        val before = lastBlocked
        if (onlyIfNotifyChanged && blockedChannels() == before) return
        mutex.withLock { recomputeLocked() }
        // BUG-090: outside the lock (the planner posts through [post]); not on the process's first recompute — the
        // app start already shows what is ongoing.
        val after = lastBlocked
        if (before != null && after != null && after != before) {
            val changed = (before - after) + (after - before)
            planners().filter { p -> p.channels.any { it in changed } }.forEach { p ->
                runCatching { p.onNotifyAccessChanged(changed) }
                    .onFailure { app.kalil.util.KLog.w(TAG, "access change failed", it) }
            }
        }
    }

    /** T583 (A-5): the reminder channels that can't show a notification now; tests may replace it. */
    @androidx.annotation.VisibleForTesting
    internal var blockedChannels: () -> Set<AlarmChannel> = { NotifyAccess.blocked(context) }

    /** What [blockedChannels] said at the last recompute (null = none yet in this process). */
    @Volatile private var lastBlocked: Set<AlarmChannel>? = null

    private suspend fun recomputeLocked(): LedgerState {
        val now = clock.nowMillis()
        val zone = clock.zone()
        val dayStart = clock.dayStartHour()
        val saved = ledger.read()
        val ctx = PlanContext(now, zone, saved)
        val today = LogicalDay.of(now, zone, dayStart).toString()
        // SM-T-03 (G18): a "Later" comes back only on the logical day it was asked on — one that lands after the
        // day start (e.g. moved past quiet hours to 07:00) is never armed: no nag about yesterday's dinner.
        val lives = { r: SnoozeRecord -> r.day == today && LogicalDay.of(r.until, zone, dayStart).toString() == r.day }
        // 010 FR-L41 (A-13): a medication „אחר כך“ is exempt — a Later at 03:40 on a 02:00 dose rings at ~04:10 and
        // answers that same due (the planner takes the latest due at or before it), never the new day's.
        val livesFor = { channel: AlarmChannel -> if (channel == AlarmChannel.MED_DOSE) MED_LATER_LIVES else lives }
        val managed = mutableSetOf(AlarmChannel.HELD, AlarmChannel.PLANNED_ENTRY)
        // T583 (FR-L30, K-4): a reminder that can't be shown (notifications off, permission denied, its channel off)
        // is not armed at all — like a channel that is off; it comes back when the app sees the change (A-6).
        val blocked = blockedChannels().also { lastBlocked = it }
        val raw = planners().flatMap { p ->
            // A planner that fails keeps its alarms as they are (never cancelled by an error).
            runCatching { p.inputs(ctx) }.onSuccess { managed += p.channels }
                .onFailure { app.kalil.util.KLog.w(TAG, "planner failed", it) }.getOrDefault(emptyList())
        }.filter { it.channel in managed && it.channel !in blocked }
        val plannedEntries = db?.foodEntryDao()?.loggedTimesSince(now + 1).orEmpty()
        // NEW-08: planned and armed against the ledger as it is NOW, under its lock — an alarm whose firing was
        // recorded (AlarmTriggerReceiver, first thing) while the planners ran is never taken for a missed one.
        return ledger.update { saved ->
            // R2-06: a held notice whose delivery died before it was posted is due again.
            val fresh = AlarmLedger.revive(saved, now)
            val inputs = raw.map { input ->
                input.copy(snooze = fresh.nextSnooze(input.channel, livesFor(input.channel))?.snooze()) // CR-18
            }
            val state = AlarmState(
                channels = inputs,
                held = fresh.held.mapNotNull { (k, r) ->
                    kindOf(k)?.let { HeldNotification(it, r.until, retryAt = r.retryAt) }
                },
                plannedEntries = plannedEntries,
                ledger = fresh.planLedger(),
                dayStartHour = dayStart,
            )
            val plan = AlarmPlan.plan(state, now, zone)
            plan.forEach { arm(it) }
            val planned = plan.associateBy { it.requestKey }
            val stale = fresh.entries.keys.filter { it !in planned && channelOf(it)?.first in managed }
            stale.forEach { key -> requestOf(key)?.let { alarms.cancel(alarmIntent(key, it)) } }
            // A channel that is off has no input: its reliability record goes too (off is never "didn't arrive").
            val off = managed - inputs.map { it.channel }.toSet()
            afterPlan(fresh, Armed(planned, stale, managed, off.map { it.name }.toSet(), now, lives))
        }
    }

    /** What one recompute armed and cancelled; [off] = managed channels with no input (turned off). */
    private class Armed(
        val planned: Map<String, PlannedAlarm>,
        val stale: List<String>,
        val managed: Set<AlarmChannel>,
        val off: Set<String>,
        val now: Long,
        val lives: (SnoozeRecord) -> Boolean,
    )

    /** The ledger after arming: armed times saved, missed ones counted, used-up snoozes and holds removed. */
    private fun afterPlan(s: LedgerState, r: Armed): LedgerState {
        val catchUps = r.planned.values.filter { it.catchUp }
        val catchUpChannels = catchUps.map { it.channel.name }.toSet()
        val heldCatchUps = catchUps.filter { it.channel == AlarmChannel.HELD }.map { it.requestKey.substringAfter(':') }
        return s.copy(
            entries = entriesAfter(s.entries, r),
            outcomes = AlarmLedger.trim(s.outcomes.filterNot { it.channel in r.off } + missed(s, r), r.now),
            snoozes = s.snoozes.filter { (c, snooze) ->
                val channel = AlarmChannel.entries.firstOrNull { it.name == AlarmLedger.snoozeChannel(c) }
                // A "Later" lives on the logical day it was asked on (G18): yesterday's is gone at 04:00.
                channel !in r.managed ||
                    (snooze.until > r.now && (channel == AlarmChannel.MED_DOSE || r.lives(snooze))) ||
                    AlarmLedger.snoozeChannel(c) in catchUpChannels
            },
            // R2-06: one being delivered stays until it is posted. R3-04: a retry waits for its own due time.
            held = s.held.filter { (k, h) ->
                maxOf(h.until, h.retryAt ?: h.until) > r.now || k in heldCatchUps || h.dispatchedAt != null
            },
        )
    }

    /**
     * Due, never fired, and not being caught up now: the OS dropped it (R04) — counted once, when it's replaced.
     * NEW-09: only a channel this recompute manages (a planner that threw keeps its entry as it was, so counting it
     * would repeat at every trigger), and never twice for the same (channel, due time). R3-03: never one due less than
     * [AlarmPlan.CATCH_UP_GRACE_MS] ago — its broadcast may still be on its way (two alarms of one kind due at the
     * same instant are delivered one at a time); when it arrives, its outcome is recorded for that due time.
     */
    private fun missed(s: LedgerState, r: Armed): List<OutcomeRecord> =
        s.entries.mapNotNull { (key, old) ->
            val channel = channelOf(key)?.first?.takeIf { AlarmLedger.counted(it) && it in r.managed }
                ?: return@mapNotNull null
            val due = old.scheduledAt?.takeIf {
                it <= r.now - AlarmPlan.CATCH_UP_GRACE_MS && (old.firedAt == null || old.firedAt < it)
            }
            due?.takeIf { r.planned[key]?.catchUp != true }?.let { OutcomeRecord(channel.name, it, false) }
        }.filter { m -> s.outcomes.none { it.channel == m.channel && it.scheduledAt == m.scheduledAt } }
            .distinctBy { it.channel to it.scheduledAt }

    /** Every armed time saved; a catch-up keeps its original due time (the TTL counts from it); stale ones go. */
    private fun entriesAfter(entries: Map<String, LedgerRecord>, r: Armed): Map<String, LedgerRecord> {
        val next = entries.toMutableMap()
        r.planned.values.forEach { a ->
            val old = next[a.requestKey] ?: LedgerRecord()
            next[a.requestKey] = if (a.catchUp) old else old.copy(scheduledAt = a.at)
        }
        r.stale.forEach { key ->
            val fired = next[key]?.firedAt
            if (fired == null) next.remove(key) else next[key] = LedgerRecord(firedAt = fired)
        }
        return next
    }

    private fun arm(a: PlannedAlarm) {
        val pi = alarmIntent(a.requestKey, a.requestCode, a.dueAt)
        if (exactAllowed()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        }
    }

    /** API 31–32 can deny exact alarms (DR-07); inexact ones still arrive, only later. */
    fun exactAllowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    /** [due] (R2-01): the due time the broadcast carries; null only to cancel (extras don't match intents). */
    private fun alarmIntent(key: String, code: Int, due: Long? = null): PendingIntent = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, AlarmTriggerReceiver::class.java).setAction(AlarmTriggerReceiver.ACTION_ALARM)
            .putExtra(AlarmTriggerReceiver.EXTRA_KEY, key)
            .apply { due?.let { putExtra(AlarmTriggerReceiver.EXTRA_DUE, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** One alarm being delivered: what the ledger said just before its firing was recorded ([dispatching]). */
    class Dispatch internal constructor(
        val key: String,
        val channel: AlarmChannel,
        val held: NotificationKind?,
        val now: Long,
        val dueAt: Long,
        val snoozeExtra: String?,
        val heldNotice: HeldNotice?,
    )

    /**
     * NEW-08: the firing of [key] is recorded at once — synchronously, first thing in the receiver's onReceive, before
     * any async work — so a recompute already running can't take this firing for a missed one and arm a catch-up
     * (two posts). Null for an unknown key, and (R2-01) for a firing already delivered: idempotent per (key, [due]) —
     * the due time the broadcast carries (the ledger's armed time for an intent from before it carried one).
     */
    fun dispatching(key: String, due: Long? = null): Dispatch? {
        val (channel, held) = channelOf(key) ?: return null
        val now = clock.nowMillis()
        var dispatch: Dispatch? = null
        ledger.update { before ->
            val entry = before.entries[key]
            val dueAt = due ?: entry?.scheduledAt
            val fired = entry?.firedAt
            if (dueAt != null && fired != null && fired >= dueAt) return@update before // already delivered
            val snooze = before.dueSnoozeKey(channel, now)?.let { before.snoozes[it] }
            dispatch = Dispatch(
                key,
                channel,
                held,
                now,
                dueAt ?: now,
                snooze?.extra,
                held?.let { before.held[it.name]?.notice },
            )
            AlarmLedger.firedState(before, key, channel, held, now, dueAt) // R3-03: the broadcast's due time
        }
        return dispatch
    }

    /**
     * An alarm went off. The firing is saved first (a process death can't make it fire twice), the planner shows
     * what still matters — through the gate — and everything is re-armed. Never under the mutex.
     */
    suspend fun onAlarm(key: String) {
        dispatching(key)?.let { deliver(it) }
    }

    /** The work after [dispatching]: the planner (or the held notice) through the gate, then one recompute. */
    suspend fun deliver(d: Dispatch) {
        runCatching {
            when (d.channel) {
                AlarmChannel.HELD -> d.held?.let { k ->
                    d.heldNotice?.let { notice(k, it, release = true) }
                    // R2-06 (B17): only now, once posted (or held again / dropped), is the record done.
                    // R3-07 (b), B17: a kill between notify() above and posted() here is the one window left: the
                    // record survives, [AlarmLedger.revive] retries it within its TTL and it is posted again under
                    // the same id — at-least-once, so it replaces the first post (or shows again if he had swiped it).
                    ledger.update { AlarmLedger.posted(it, k, d.now) }
                }
                AlarmChannel.PLANNED_ENTRY -> planners().forEach { it.onPlannedEntry() }
                else -> planners().firstOrNull { d.channel in it.channels }
                    ?.fire(d.channel, FireContext(d.now, d.dueAt, d.snoozeExtra))
            }
        }.onFailure { app.kalil.util.KLog.w(TAG, "alarm ${d.key} failed", it) }
        recompute()
    }

    /** A test or a planner's own entry point: [channel] goes off now. */
    suspend fun fireNow(channel: AlarmChannel, ctx: FireContext? = null) {
        val now = clock.nowMillis()
        val key = AlarmPlan.requestKey(channel)
        val before = ledger.read()
        val snooze = before.dueSnoozeKey(channel, now)?.let { before.snoozes[it] }
        ledger.fired(key, channel, null, now)
        planners().firstOrNull { channel in it.channels }
            ?.fire(channel, ctx ?: FireContext(now, before.entries[key]?.scheduledAt ?: now, snooze?.extra))
        recompute()
    }

    /** "Later" (SM-T-03, SM-T-10): persisted with its logical day, moved past quiet hours, then re-armed. */
    suspend fun snooze(
        channel: AlarmChannel,
        extra: String? = null,
        minutes: Int = ReminderRepository.SNOOZE_MIN,
        /** 009 A-4: a medication „אחר כך“ rings at its time, inside quiet hours too. */
        moveOutOfQuiet: Boolean = true,
    ) {
        val snooze = NotificationGate.snooze(
            clock.nowMillis(),
            clock.zone(),
            minutes,
            quietHours(),
            clock.dayStartHour(),
            moveOutOfQuiet,
        )
        ledger.snooze(channel, snooze, extra, clock.nowMillis())
        recompute()
    }

    /**
     * T418 "mute today": [channel] stays quiet until the logical day ends — persisted in the ledger (a reboot keeps
     * it), its "Later" dropped, then re-armed (the planner moves its next time past the day end). D4-04: several
     * channels of one kind (the fasting heads-ups) are muted together, with one re-arm.
     */
    suspend fun muteToday(vararg channels: AlarmChannel) {
        val day = LogicalDay.of(clock.nowMillis(), clock.zone(), clock.dayStartHour())
        channels.forEach { ledger.mute(it, day) }
        recompute()
    }

    /** T418: is [channel] muted for the rest of today? */
    suspend fun mutedToday(channel: AlarmChannel): Boolean = app.kalil.core.reminders.SmartReminders.isMuted(
        ledger.read().mutedDay(channel),
        clock.nowMillis(),
        clock.zone(),
        clock.dayStartHour(),
    )

    /** The gate's answer for [kind] now (G16). */
    suspend fun decide(kind: NotificationKind, ringsInQuiet: Boolean = false): GateDecision {
        val state = if (kind == NotificationKind.WEEKLY_SUMMARY) GateState(closeDay = closeDayMark()) else GateState()
        return NotificationGate.decide(kind, clock.nowMillis(), clock.zone(), gateSettings(), state, ringsInQuiet)
    }

    /** 008 A-6: today's close-day minute and its post today — the weekly summary keeps 30 min from it. */
    private suspend fun closeDayMark(): CloseDayMark {
        val today = clock.today()
        val posted = ledger.read().nudges(AlarmChannel.CLOSE_DAY).filter {
            app.kalil.core.logicalday.LogicalDay.of(it, clock.zone(), clock.dayStartHour()).toString() == today
        }.maxOrNull()
        return CloseDayMark(reminders?.closeDayMinute(), posted)
    }

    private suspend fun gateSettings() = GateSettings(
        quiet = quietHours(),
        lifeMode = runCatching { lifeModes?.current() }.getOrNull() ?: app.kalil.core.layout.LifeMode.NORMAL,
        intensity = intensity.intensity(),
        dayStartHour = clock.dayStartHour(),
    )

    /**
     * T447a: [build] is posted under [id] only when the gate says Post (silent in quiet hours for the ongoing fast).
     * A held kind that can't be re-rendered later (Claude) re-arms through its own planner. True = it was posted.
     */
    @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
    suspend fun post(
        kind: NotificationKind,
        id: Int,
        /** 009 A-4: the planner says which MEDICATION post may ring in quiet hours (the dose, a requested Later). */
        ringsInQuiet: Boolean = false,
        /** 009 R3: a notification tag — one task, one notification, under the same [id]. */
        tag: String? = null,
        build: (silent: Boolean) -> Notification,
    ): Boolean {
        val d = decide(kind, ringsInQuiet)
        if (d !is GateDecision.Post || !canNotify(context)) return false
        NotificationManagerCompat.from(context).notify(tag, id, build(d.silent))
        return true
    }

    /**
     * A plain notice (weekly target, weekly summary, daily checks): posted, held until quiet hours end — saved in
     * the ledger and re-armed by [recompute], so a reboot can't lose it (B17) — or dropped. True = posted or held.
     */
    @android.annotation.SuppressLint("MissingPermission") // checked by canNotify()
    suspend fun notice(kind: NotificationKind, notice: HeldNotice, release: Boolean = false): Boolean =
        when (val d = decide(kind)) {
            is GateDecision.Post -> {
                if (canNotify(
                        context,
                    )
                ) {
                    NotificationManagerCompat.from(context).notify(notice.id, build(notice, d.silent))
                }
                canNotify(context)
            }
            is GateDecision.HoldUntil -> {
                ledger.hold(kind, d.at, notice)
                if (!release) recompute()
                true
            }
            GateDecision.Drop -> false
        }

    private fun build(n: HeldNotice, silent: Boolean): Notification {
        val open = runCatching { Intent.parseUri(n.open, 0) }.getOrNull()
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val b = NotificationCompat.Builder(context, n.channelId).setSmallIcon(R.drawable.ic_stat_kalil)
            .setContentTitle(n.title).setContentText(n.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
            .setAutoCancel(true).setSilent(silent)
        open?.let { b.setContentIntent(PendingIntent.getActivity(context, n.id, it, PendingIntent.FLAG_IMMUTABLE)) }
        return b.build()
    }

    /**
     * Database changes that can move a reminder (a meal logged, water, quiet hours, meal windows, a life mode, a
     * restore) re-arm after their commit — Room's invalidation runs after the transaction, never inside it (B5).
     */
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        val db = db ?: return
        scope.launch {
            db.invalidationTracker.createFlow(*TABLES).debounce(DEBOUNCE_MILLIS).collect {
                runCatching { recompute() }.onFailure { app.kalil.util.KLog.w(TAG, "recompute failed", it) }
            }
        }
    }

    companion object {
        private const val TAG = "KalilAlarms"
        private const val DEBOUNCE_MILLIS = 1_000L
        private val MED_LATER_LIVES: (SnoozeRecord) -> Boolean = { true }
        private val TABLES = arrayOf(
            "food_entry",
            "day_status",
            "water_entry",
            "weight_entry",
            "meal_window",
            "reminder_config",
            "life_mode",
            "fast_log",
            "fasting_config",
            "workout_plan",
            "workout_log",
            "micro_workout_log",
            "claude_message",
            "profile",
            // 009: a dose answer, a medication or task edit, the module switch re-arm the module's alarms.
            "med_settings",
            "medication",
            "med_dose",
            "med_task",
        )

        private fun kindOf(name: String) = NotificationKind.entries.firstOrNull { it.name == name }

        /** `CHANNEL` or `HELD:KIND` (AlarmPlan.requestKey) → the channel and the held kind. */
        fun channelOf(key: String): Pair<AlarmChannel, NotificationKind?>? {
            val channel = AlarmChannel.entries.firstOrNull { it.name == key.substringBefore(':') } ?: return null
            val held = if (key.contains(':')) kindOf(key.substringAfter(':')) ?: return null else null
            return channel to held
        }

        fun requestOf(key: String): Int? = channelOf(key)?.let { (c, k) -> AlarmPlan.requestCode(c, k) }

        /** A coordinator for planners built by hand (tests, previews): same ledger file, no Hilt. */
        fun local(
            context: Context,
            db: KalilDatabase?,
            clock: DayClock,
            intensity: IntensitySource = IntensitySource.DEFAULT,
        ) = AlarmCoordinator(context, clock, db, intensity, AlarmLedger(context)) { emptyList() }
    }
}
