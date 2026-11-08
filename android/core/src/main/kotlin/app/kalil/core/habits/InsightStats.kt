package app.kalil.core.habits

import app.kalil.core.model.CheckInReason
import java.time.DayOfWeek
import kotlin.math.roundToInt

/** One off-schedule eating moment (with or without a check-in reason). */
data class OffScheduleEvent(
    val dayIndex: Int,
    val dayOfWeek: DayOfWeek,
    val minuteOfDay: Int,
    val reason: CheckInReason?,
)

data class Insights(
    val events: Int,
    /** Share at/after 21:00, including the small hours before the day start. */
    val afterNinePmPercent: Int,
    val topReason: CheckInReason?,
    val topReasonPercent: Int,
    val weekdayPerDay: Double,
    val weekendPerDay: Double,
    val busiestHour: Int,
)

/** FR-032: deterministic pattern stats once ≥ 7 days of data exist — facts, never judgments. */
object InsightStats {
    const val MIN_DAYS = 7
    private const val LATE_MIN = 21 * 60
    private const val PERCENT = 100.0
    private const val HOUR = 60

    /** The owner lives in Israel: the weekend is Friday + Saturday. */
    val DEFAULT_WEEKEND = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)

    /** [loggedDays]: the weekday of every day that has any food logged (one per day). */
    fun compute(
        events: List<OffScheduleEvent>,
        loggedDays: List<DayOfWeek>,
        weekend: Set<DayOfWeek> = DEFAULT_WEEKEND,
        dayStartMin: Int = FastingPlan.DEFAULT_DAY_START,
    ): Insights? {
        if (loggedDays.size < MIN_DAYS || events.isEmpty()) return null
        val reasons = events.mapNotNull { it.reason }
        val top = reasons.groupingBy { it }.eachCount().maxByOrNull { it.value }
        val (weekendEvents, weekdayEvents) = events.partition { it.dayOfWeek in weekend }

        val weekendDays = loggedDays.count { it in weekend }

        fun perDay(count: Int, days: Int): Double = if (days == 0) 0.0 else count.toDouble() / days
        return Insights(
            events = events.size,
            afterNinePmPercent = (
                events.count {
                    it.minuteOfDay >= LATE_MIN || it.minuteOfDay < dayStartMin
                } * PERCENT /
                    events.size
            ).roundToInt(),
            topReason = top?.key,
            topReasonPercent = top?.let { (it.value * PERCENT / events.size).roundToInt() } ?: 0,
            weekdayPerDay = perDay(weekdayEvents.size, loggedDays.size - weekendDays),
            weekendPerDay = perDay(weekendEvents.size, weekendDays),
            busiestHour = events.groupingBy { it.minuteOfDay / HOUR }.eachCount().maxBy { it.value }.key,
        )
    }
}
