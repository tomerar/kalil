package app.kalil.core.health

import java.time.LocalDate
import java.time.ZoneId

/**
 * 012 FR-W31: last night's sleep for logical day D, in minutes. The night = the union of every sleep session that ends
 * between D−1 18:00 and D 14:00 local (both edges included), so two apps writing the same night count once, minus the
 * awake / out-of-bed / awake-in-bed stages. Under 60 min (a nap, a watch taken off) or nothing → null (unknown).
 * Computed in real elapsed time, so a DST night is 7 h or 9 h when the watch says so. Never stored in Room (FR-W33).
 */
object SleepNight {
    // Health Connect's SleepSessionRecord.STAGE_TYPE_* values, copied (:core has no Android deps).
    private const val STAGE_AWAKE = 1
    private const val STAGE_OUT_OF_BED = 3
    private const val STAGE_AWAKE_IN_BED = 7
    private val AWAKE_STAGES = setOf(STAGE_AWAKE, STAGE_OUT_OF_BED, STAGE_AWAKE_IN_BED)

    /** The night's window, D−1 18:00 … D 14:00 (public so the app's read window follows it, T634 PT-11). */
    const val WINDOW_START_HOUR = 18 // on D−1
    const val WINDOW_END_HOUR = 14 // on D
    private const val MIN_MINUTES = 60
    private const val MS_PER_MINUTE = 60_000L

    /** [startMs, endMs) epoch millis. */
    data class Interval(val startMs: Long, val endMs: Long)

    /** True for the stage types that are not sleep. */
    fun isAwakeStage(stage: Int): Boolean = stage in AWAKE_STAGES

    fun of(sessions: List<Interval>, awake: List<Interval>, day: LocalDate, zone: ZoneId): Int? {
        val from = day.minusDays(1).atTime(WINDOW_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        val to = day.atTime(WINDOW_END_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        val night = union(sessions.filter { it.endMs > it.startMs && it.endMs in from..to })
        val awakeInside = union(awake.flatMap { a -> night.mapNotNull { a.clipTo(it) } })
        val minutes = (night.sumOf { it.length() } - awakeInside.sumOf { it.length() }) / MS_PER_MINUTE
        return minutes.toInt().takeIf { it >= MIN_MINUTES }
    }

    private fun Interval.length() = endMs - startMs

    private fun Interval.clipTo(other: Interval): Interval? =
        Interval(maxOf(startMs, other.startMs), minOf(endMs, other.endMs)).takeIf { it.endMs > it.startMs }

    /** Sorted, non-overlapping intervals covering the same time. */
    private fun union(intervals: List<Interval>): List<Interval> {
        val merged = ArrayList<Interval>()
        for (i in intervals.filter { it.endMs > it.startMs }.sortedBy { it.startMs }) {
            val last = merged.lastOrNull()
            if (last != null && i.startMs <= last.endMs) {
                merged[merged.lastIndex] = Interval(last.startMs, maxOf(last.endMs, i.endMs))
            } else {
                merged += i
            }
        }
        return merged
    }
}
