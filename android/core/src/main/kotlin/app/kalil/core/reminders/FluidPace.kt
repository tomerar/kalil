package app.kalil.core.reminders

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** The waking day the fluid goal is spread over (Day setup wake → sleep), as instants. */
data class PaceWindow(val wake: Instant, val sleep: Instant)

/** Everything [FluidPace.nextNudge] needs; [notBefore] = snooze end or "mute today" (logical day end). */
data class PaceInput(
    val goalMl: Int,
    val drankMl: Int,
    val window: PaceWindow,
    val now: Instant,
    val quiet: QuietHours,
    val zone: ZoneId,
    val cupMl: Int = FluidPace.DEFAULT_CUP_ML,
    val lastReminderAt: Instant? = null,
    val remindersToday: Int = 0,
    val notBefore: Instant? = null,
)

/**
 * Drink reminders that follow pace (G14, US-L9, FR-L12). No polling: after every drink log, at wake and on a goal
 * change the app asks [nextNudge] for one inexact alarm and re-checks with [shouldNudgeNow] when it fires.
 * Expected = goal × (now − wake) / (sleep − wake) in real elapsed time (DST safe, FR-L20).
 */
object FluidPace {
    const val DEFAULT_CUP_ML = 250
    const val MIN_GAP_MIN = 90L
    const val MAX_PER_DAY = 6
    const val NONE_BEFORE_SLEEP_MIN = 60L
    private const val MINUTES_PER_HOUR = 60
    private const val DAY_MIN = 24 * 60

    /** Wake and sleep on the logical [day]; a sleep time at or before wake is on the next date. */
    fun window(day: LocalDate, wakeMin: Int, sleepMin: Int, zone: ZoneId): PaceWindow {
        val sleepDay = if (Math.floorMod(sleepMin, DAY_MIN) <= Math.floorMod(wakeMin, DAY_MIN)) day.plusDays(1) else day
        return PaceWindow(local(day, wakeMin, zone), local(sleepDay, sleepMin, zone))
    }

    /** Expected ml by [now]: 0 before wake, the whole goal after sleep. */
    fun expectedMl(goalMl: Int, window: PaceWindow, now: Instant): Int {
        val total = Duration.between(window.wake, window.sleep).toMillis()
        if (goalMl <= 0 || total <= 0) return 0
        val elapsed = Duration.between(window.wake, now).toMillis().coerceIn(0L, total)
        return (goalMl.toLong() * elapsed / total).toInt()
    }

    /** At least one usual cup behind the even pace right now. */
    fun isBehind(goalMl: Int, drankMl: Int, window: PaceWindow, now: Instant, cupMl: Int = DEFAULT_CUP_ML): Boolean =
        drankMl < goalMl && expectedMl(goalMl, window, now) - drankMl >= cupMl

    /** `t_behind`: the first moment he will be one cup behind; null when less than a cup of the goal is left. */
    fun behindAt(goalMl: Int, drankMl: Int, window: PaceWindow, cupMl: Int = DEFAULT_CUP_ML): Instant? {
        val target = drankMl.toLong() + cupMl.coerceAtLeast(1)
        if (goalMl <= 0 || target > goalMl) return null
        val total = Duration.between(window.wake, window.sleep).toMillis()
        if (total <= 0) return null
        val offset = (total * target + goalMl - 1) / goalMl // rounded up: at t_behind he is a full cup behind
        return window.wake.plusMillis(offset)
    }

    /**
     * When to remind next: `t_behind`, but not before now, 90 min after the last reminder or [PaceInput.notBefore];
     * moved out of quiet hours; null after 6 a day or in the last 60 min before sleep.
     */
    fun nextNudge(i: PaceInput): Instant? {
        if (i.remindersToday >= MAX_PER_DAY) return null
        val due = behindAt(i.goalMl, i.drankMl, i.window, i.cupMl) ?: return null
        val gap = i.lastReminderAt?.plus(Duration.ofMinutes(MIN_GAP_MIN))
        val earliest = listOfNotNull(due, i.now, gap, i.notBefore).max()
        val at = outOfQuiet(earliest, i.quiet, i.zone)
        return at.takeIf { !it.isAfter(i.window.sleep.minus(Duration.ofMinutes(NONE_BEFORE_SLEEP_MIN))) }
    }

    /** Re-check when the alarm fires: remind now? */
    fun shouldNudgeNow(i: PaceInput): Boolean = nextNudge(i)?.let { !it.isAfter(i.now) } ?: false

    /** The first moment at or after [t] outside [quiet]; a quiet end in a DST gap moves forward (B18). */
    private fun outOfQuiet(t: Instant, quiet: QuietHours, zone: ZoneId): Instant {
        val z = t.atZone(zone)
        val minute = z.hour * MINUTES_PER_HOUR + z.minute
        if (!quiet.contains(minute)) return t
        val endDay = if (minute < quiet.endMin) z.toLocalDate() else z.toLocalDate().plusDays(1)
        return local(endDay, quiet.endMin, zone)
    }

    private fun local(day: LocalDate, minute: Int, zone: ZoneId): Instant {
        val m = Math.floorMod(minute, DAY_MIN)
        return ZonedDateTime.of(day, LocalTime.of(m / MINUTES_PER_HOUR, m % MINUTES_PER_HOUR), zone).toInstant()
    }
}
