package app.kalil.core.notify

import app.kalil.core.reminders.MealWindow
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * SM-T-14 (T447c): when a widget's content changes with no data change — the logical day starts (yesterday's
 * numbers would stay until the next 30-minute update) or a meal window opens or closes (the next action moves).
 */
object WidgetEdges {
    private const val HOUR_MIN = 60
    private const val DAY_MIN = 24 * HOUR_MIN
    private const val DAYS_AHEAD = 2L

    /** The first edge after [now] on the wall clock (a DST gap moves forward, as [AlarmPlan.resolve]). */
    fun next(now: Long, zone: ZoneId, dayStartHour: Int, windows: List<MealWindow>): Long {
        val times = (windows.flatMap { listOf(it.startMin, it.endMin) } + dayStartHour * HOUR_MIN)
            .map { Math.floorMod(it, DAY_MIN) }.distinct()
            .map { LocalTime.of(it / HOUR_MIN, it % HOUR_MIN) }
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return (0L..DAYS_AHEAD).asSequence()
            .flatMap { d -> times.asSequence().map { today.plusDays(d).atTime(it) } }
            .mapNotNull { AlarmPlan.resolve(it, zone, now) }
            .min()
    }
}
