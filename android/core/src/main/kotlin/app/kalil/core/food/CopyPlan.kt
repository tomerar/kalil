package app.kalil.core.food

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import java.time.LocalDate
import java.time.ZoneId

/**
 * G19: where a moved, copied or duplicated meal lands (T401, FR-L01) — pure, so every move/copy path agrees.
 *
 * - The same logical day keeps the exact moment and offset (a traveller's meal is never shifted).
 * - Another day: the source's local clock time on the target day, re-stamped with the zone's offset for that date
 *   (G18: before the day start = the next calendar morning).
 * - Today, at a time still ahead: now.
 * - An explicit [Target.at] (008 A-2) is used as is.
 * - Up to [MAX_DAYS_AHEAD] days ahead is allowed; such a meal is **planned** (loggedAt > now). Further is refused.
 */
object CopyPlan {
    const val MAX_DAYS_AHEAD = 7L

    /** The meal being moved or copied: its moment, stored offset and slot. */
    data class Source(val epochMillis: Long, val offsetMinutes: Int, val slot: MealSlot)

    /**
     * Where to: a logical day, and a meal (null = keep the source's). [at] = an explicit moment on [day] (008 A-2: an
     * evening answer sits at the meal window's middle, never at the source's clock time); null = the rules below.
     */
    data class Target(val day: LocalDate, val slot: MealSlot? = null, val at: Long? = null)

    /** The new moment, offset, logical day and slot; [planned] = in the future (counted, not yet eaten). */
    data class Placement(
        val epochMillis: Long,
        val offsetMinutes: Int,
        val logicalDay: LocalDate,
        val slot: MealSlot,
        val planned: Boolean,
    )

    /** Null = the target day is more than a week ahead. */
    fun place(
        source: Source,
        target: Target,
        now: Long,
        zone: ZoneId,
        dayStartHour: Int = LogicalDay.DEFAULT_DAY_START_HOUR,
    ): Placement? {
        val today = LogicalDay.of(now, zone, dayStartHour)
        if (target.day.isAfter(today.plusDays(MAX_DAYS_AHEAD))) return null
        val slot = target.slot ?: source.slot
        val sourceDay = LogicalDay.of(source.epochMillis, source.offsetMinutes, dayStartHour)
        val stamp = when {
            target.at != null -> LogicalDay.Stamp(target.at, LogicalDay.offsetMinutes(target.at, zone), target.day)
            target.day == sourceDay -> LogicalDay.Stamp(source.epochMillis, source.offsetMinutes, sourceDay)
            else -> {
                val time = LogicalDay.localTime(source.epochMillis, source.offsetMinutes)
                val placed = LogicalDay.restamp(target.day, time, zone, dayStartHour)
                if (target.day == today && placed.epochMillis > now) {
                    LogicalDay.Stamp(now, LogicalDay.offsetMinutes(now, zone), today)
                } else {
                    placed
                }
            }
        }
        return Placement(stamp.epochMillis, stamp.offsetMinutes, stamp.logicalDay, slot, stamp.epochMillis > now)
    }
}
