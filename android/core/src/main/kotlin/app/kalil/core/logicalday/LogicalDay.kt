package app.kalil.core.logicalday

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The owner's "day" (plan.md §2): an entry's day = local date of (timestamp − dayStartHour).
 * Default day start 04:00, so a 00:30 snack counts toward the previous day.
 * Entries keep their original offset, so travelling never moves past entries between days.
 */
object LogicalDay {
    const val DEFAULT_DAY_START_HOUR = 4
    private const val MINUTES_PER_HOUR = 60
    private const val SECONDS_PER_MINUTE = 60
    private const val MAX_HOUR = 23

    /** Logical day for an instant stored with its original UTC offset in minutes. */
    fun of(epochMillis: Long, offsetMinutes: Int, dayStartHour: Int = DEFAULT_DAY_START_HOUR): LocalDate {
        requireHour(dayStartHour)
        val offset = ZoneOffset.ofTotalSeconds(offsetMinutes * SECONDS_PER_MINUTE)
        return Instant.ofEpochMilli(epochMillis).atOffset(offset).minusHours(dayStartHour.toLong()).toLocalDate()
    }

    /** Logical day for an instant in a zone (used at write time, with the device zone). */
    fun of(epochMillis: Long, zone: ZoneId, dayStartHour: Int = DEFAULT_DAY_START_HOUR): LocalDate =
        of(epochMillis, offsetMinutes(epochMillis, zone), dayStartHour)

    /** UTC offset in minutes of [zone] at [epochMillis] — stored next to every timestamp. */
    fun offsetMinutes(epochMillis: Long, zone: ZoneId): Int =
        zone.rules.getOffset(Instant.ofEpochMilli(epochMillis)).totalSeconds / SECONDS_PER_MINUTE

    /** [start, end) epoch millis of a logical day in [zone]; 23/25 h on DST change days. */
    fun bounds(day: LocalDate, zone: ZoneId, dayStartHour: Int = DEFAULT_DAY_START_HOUR): Pair<Long, Long> {
        requireHour(dayStartHour)
        val start = day.atTime(dayStartHour, 0).atZone(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atTime(dayStartHour, 0).atZone(zone).toInstant().toEpochMilli()
        return start to end
    }

    /** Minutes since local midnight of [epochMillis] at the stored offset (for meal windows). */
    fun minuteOfDay(epochMillis: Long, offsetMinutes: Int): Int {
        val t = Instant.ofEpochMilli(
            epochMillis,
        ).atOffset(ZoneOffset.ofTotalSeconds(offsetMinutes * SECONDS_PER_MINUTE))
        return t.hour * MINUTES_PER_HOUR + t.minute
    }

    private fun requireHour(hour: Int) = require(hour in 0..MAX_HOUR) { "dayStartHour must be 0..23, was $hour" }
}
