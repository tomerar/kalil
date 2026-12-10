package app.kalil.core.notify

import app.kalil.core.layout.LifeMode
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.NotificationIntensity
import app.kalil.core.reminders.QuietHours
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Every kind of notification Kalil posts (004 G16). */
enum class NotificationKind {
    MEAL,
    WATER,
    WEIGH_IN,
    FAST_PHASE,
    FAST_ONGOING,
    MOVEMENT,
    CRAVING,
    WEEKLY_TARGET,
    WEEKLY_SUMMARY,
    DAILY_CHECK,
    CLAUDE,

    /** 008 FR-E10: the evening check, one per logical day. */
    CLOSE_DAY,

    /**
     * 009 (FR-RX14, RX15; A-4): a dose reminder and its one follow-up — never dropped by a life mode or scaled by
     * intensity; inside quiet hours only the dose and a „אחר כך“ he asked for ring (`ringsInQuiet`).
     */
    MEDICATION,

    /** 009 (FR-RX61): a medical-task reminder, planned at quiet end by `MedTasks.reminderAt` (never held). */
    MED_TASK,

    /** 016 (FR-MA51): the evening-before notice — always posted silent (its channel is low), in quiet hours too. */
    MEDICATION_EVE,
}

/** What to do with a notification that wants to show now. */
sealed interface GateDecision {
    data class Post(val silent: Boolean) : GateDecision

    /** Try again at [at] (epoch millis). */
    data class HoldUntil(val at: Long) : GateDecision

    data object Drop : GateDecision
}

/** A "Later": comes back at [until], only on the logical day it was asked on (G18, SM-T-03). */
data class Snooze(val until: Long, val logicalDay: LocalDate)

/** The owner's notification settings. Intense (the default) = his own limits, unscaled (FR-086). */
data class GateSettings(
    val quiet: QuietHours,
    val lifeMode: LifeMode = LifeMode.NORMAL,
    val intensity: NotificationIntensity = NotificationIntensity.INTENSE,
    /** Kinds the owner turned off. */
    val disabled: Set<NotificationKind> = emptySet(),
    /** Claude notifications per rolling hour before intensity (FR-083). Habit reminders are uncapped. */
    val claudeHourlyLimit: Int = NotificationIntensityRules.DEFAULT_CLAUDE_LIMIT,
    val dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
)

/** Per-kind state: a pending snooze and when this kind was posted recently (epoch millis). */
data class GateState(
    val snooze: Snooze? = null,
    val recentPosts: List<Long> = emptyList(),
    /** WEEKLY_SUMMARY only (A-6): today's close-day minute and its post, for the two-way spacing. */
    val closeDay: CloseDayMark? = null,
)

/** The minute close-day really rings today (null = off) and when it last posted (epoch millis), A-6. */
data class CloseDayMark(val minute: Int?, val postedAt: Long?)

/**
 * The one gate every poster goes through (004 G16, T431): quiet hours, life mode, per-kind toggles, snoozes
 * and the Claude hourly counter. Pure and deterministic; the app only posts, holds (re-arms) or drops.
 */
object NotificationGate {
    private const val MINUTES_PER_HOUR = 60
    private const val HOUR_MILLIS = 3_600_000L
    private const val MINUTE_MILLIS = 60_000L
    private const val SPACING_MIN = 30

    /** Held through quiet hours and delivered at their end; every other kind but FAST_ONGOING is dropped. */
    private val HELD_IN_QUIET =
        setOf(NotificationKind.WEEKLY_SUMMARY, NotificationKind.WEEKLY_TARGET, NotificationKind.CLAUDE)

    /** Sick and Break rest from these (no kcal, meal or movement nags); everything else as in Normal. */
    private val RESTING_DROPS =
        setOf(
            NotificationKind.WEEKLY_TARGET,
            NotificationKind.MEAL,
            NotificationKind.MOVEMENT,
            NotificationKind.CRAVING,
            NotificationKind.CLOSE_DAY,
        )

    /**
     * Travel (002 FR-D09 "gentler: no meal-window nags"): G16 is silent on Travel, so the owner-approved FR-D09 rule
     * stays — and lives here, the one gate (T447a); every other kind posts as in Normal.
     */
    private val TRAVEL_DROPS = setOf(NotificationKind.MEAL)

    fun decide(
        kind: NotificationKind,
        now: Long,
        zone: ZoneId,
        settings: GateSettings,
        state: GateState = GateState(),
        /** 009 A-4: the dose reminder or a requested „אחר כך“ — a MEDICATION post that rings in quiet hours. */
        ringsInQuiet: Boolean = false,
    ): GateDecision {
        val snooze = state.snooze
        val snoozeDayOver = snooze != null && LogicalDay.of(now, zone, settings.dayStartHour) != snooze.logicalDay
        val claudeHold = if (kind == NotificationKind.CLAUDE) claudeHold(now, settings, state.recentPosts) else null
        val spacing = if (kind ==
            NotificationKind.WEEKLY_SUMMARY
        ) {
            spacingHold(now, zone, settings, state.closeDay)
        } else {
            null
        }
        return when {
            kind in settings.disabled -> GateDecision.Drop
            kind == NotificationKind.MEDICATION_EVE -> GateDecision.Post(silent = true)
            snoozeDayOver -> GateDecision.Drop
            restsFrom(settings.lifeMode, kind) -> GateDecision.Drop
            snooze != null && now < snooze.until -> GateDecision.HoldUntil(snooze.until)
            isQuiet(now, zone, settings.quiet) -> inQuiet(kind, now, zone, settings.quiet, ringsInQuiet)
            claudeHold != null -> GateDecision.HoldUntil(claudeHold)
            spacing != null -> GateDecision.HoldUntil(spacing)
            else -> GateDecision.Post(silent = false)
        }
    }

    /** Life modes (G16; Travel per FR-D09): the one rule — no poster checks a life mode on its own. */
    private fun restsFrom(mode: LifeMode, kind: NotificationKind): Boolean = when (mode) {
        LifeMode.SICK, LifeMode.BREAK -> kind in RESTING_DROPS
        LifeMode.TRAVEL -> kind in TRAVEL_DROPS
        LifeMode.NORMAL -> false
    }

    private fun inQuiet(
        kind: NotificationKind,
        now: Long,
        zone: ZoneId,
        quiet: QuietHours,
        ringsInQuiet: Boolean,
    ): GateDecision =
        when (kind) {
            NotificationKind.FAST_ONGOING -> GateDecision.Post(silent = true)
            NotificationKind.MEDICATION -> if (ringsInQuiet) GateDecision.Post(silent = false) else GateDecision.Drop
            in HELD_IN_QUIET -> GateDecision.HoldUntil(quietEnd(now, zone, quiet))
            else -> GateDecision.Drop
        }

    /**
     * A-6 (FR-E11): two Kalil notices never land together on an evening. On the same logical day, after a close-day
     * post → wait until 30 min after it; in the 30 min before close-day's minute (not posted yet) → until its
     * minute + 1, then decided again.
     */
    private fun spacingHold(now: Long, zone: ZoneId, settings: GateSettings, mark: CloseDayMark?): Long? {
        if (mark == null) return null
        val today = LogicalDay.of(now, zone, settings.dayStartHour)
        val posted = mark.postedAt?.takeIf { LogicalDay.of(it, zone, settings.dayStartHour) == today }
        if (posted != null) return (posted + SPACING_MIN * MINUTE_MILLIS).takeIf { now < it }
        val minute = mark.minute ?: return null
        val date = if (minute < settings.dayStartHour * MINUTES_PER_HOUR) today.plusDays(1) else today
        val ring = date.atTime(LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR))
            .atZone(zone).toInstant().toEpochMilli()
        return (ring + MINUTE_MILLIS).takeIf { now in (ring - SPACING_MIN * MINUTE_MILLIS) until it }
    }

    /** At the limit: wait until the oldest of the last N posts is an hour old. */
    private fun claudeHold(now: Long, settings: GateSettings, posts: List<Long>): Long? {
        val limit = NotificationIntensityRules.claudeHourlyLimit(settings.claudeHourlyLimit, settings.intensity)
        val recent = posts.filter { it in (now - HOUR_MILLIS + 1)..now }.sorted()
        return if (recent.size >= limit) recent[recent.size - limit] + HOUR_MILLIS else null
    }

    fun isQuiet(now: Long, zone: ZoneId, quiet: QuietHours): Boolean =
        quiet.contains(Instant.ofEpochMilli(now).atZone(zone).let { it.hour * MINUTES_PER_HOUR + it.minute })

    /**
     * The next end of quiet hours after [now], at local wall time (SM-T-05): 07:00 is 07:00 on 23- and 25-hour
     * days. An end inside the repeated hour keeps the current offset, so it is never in the past.
     */
    fun quietEnd(now: Long, zone: ZoneId, quiet: QuietHours): Long {
        val local = Instant.ofEpochMilli(now).atZone(zone)
        val minute = local.hour * MINUTES_PER_HOUR + local.minute
        val date = if (minute < quiet.endMin) local.toLocalDate() else local.toLocalDate().plusDays(1)
        val end = date.atTime(LocalTime.of(quiet.endMin / MINUTES_PER_HOUR, quiet.endMin % MINUTES_PER_HOUR))
        return ZonedDateTime.ofLocal(end, zone, local.offset).toInstant().toEpochMilli()
    }

    /**
     * "Later" for [minutes]: a time in quiet hours moves to their end; the snooze keeps today's logical day.
     * [moveOutOfQuiet] false (009 A-4, a medication „אחר כך“): it rings at its time, so it stays on its logical day.
     */
    fun snooze(
        now: Long,
        zone: ZoneId,
        minutes: Int,
        quiet: QuietHours,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
        moveOutOfQuiet: Boolean = true,
    ): Snooze {
        val at = now + minutes * MINUTE_MILLIS
        val until = if (moveOutOfQuiet && isQuiet(at, zone, quiet)) quietEnd(at, zone, quiet) else at
        return Snooze(until, LogicalDay.of(now, zone, dayStartHour))
    }
}
