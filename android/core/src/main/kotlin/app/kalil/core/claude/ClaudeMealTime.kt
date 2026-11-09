package app.kalil.core.claude

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** 003 T351: when a meal from Claude was eaten, from the block's local "HH:MM" (contracts/claude-meal-share.md). */
object ClaudeMealTime {
    private const val MINUTES_PER_HOUR = 60L
    private const val SKEW_MINUTES = 15L

    /**
     * [minuteOfDay] null → [nowMillis]. A time up to 15 min ahead is clock skew → now; further ahead it was
     * yesterday (he ate at 23:40 and shares at 00:30). L13: the instant is built from the local date in [zone], so
     * "yesterday" carries yesterday's offset (DST); a gap moves forward, an overlap takes the earlier offset.
     */
    fun eatenAt(minuteOfDay: Int?, nowMillis: Long, zone: ZoneId): Long {
        if (minuteOfDay == null) return nowMillis
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val time = java.time.LocalTime.of(
            (minuteOfDay / MINUTES_PER_HOUR).toInt(),
            (minuteOfDay % MINUTES_PER_HOUR).toInt(),
        )
        val today = ZonedDateTime.ofLocal(now.toLocalDate().atTime(time), zone, null)
        return when {
            !today.isAfter(now) -> today.toInstant().toEpochMilli()
            !today.isAfter(now.plusMinutes(SKEW_MINUTES)) -> nowMillis
            else -> ZonedDateTime.ofLocal(
                now.toLocalDate().minusDays(1).atTime(time),
                zone,
                null,
            ).toInstant().toEpochMilli()
        }
    }
}
