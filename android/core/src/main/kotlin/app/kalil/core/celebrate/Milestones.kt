package app.kalil.core.celebrate

import java.time.LocalDate

enum class Milestone { RING_CLOSED, FAST_COMPLETED, WEEK_PLAN_MET, NEW_LOW }

/** One earned moment; [key] is stored once celebrated so it never plays twice. */
data class Earned(val kind: Milestone, val key: String)

/**
 * What happened, as Today sees it. [rings] = log, water, move (0..1); [fastCompletedId] = a fast that ended
 * as planned; [weekMet] = the week (its first day) whose workout plan is met; [newLowKg] = today's trend
 * reached a new low.
 */
data class MilestoneFacts(
    val day: LocalDate,
    val rings: List<Float>,
    val fastCompletedId: String? = null,
    val weekMet: LocalDate? = null,
    val newLowKg: Double? = null,
)

/**
 * 002 US-D8 #3: earned celebrations only — the first ring closed today, a fast completed, the week's plan,
 * a new low.
 */
object Milestones {
    private const val CLOSED = 1f

    fun due(f: MilestoneFacts, celebrated: Set<String>): List<Earned> = listOfNotNull(
        Earned(Milestone.RING_CLOSED, "ring:${f.day}").takeIf { f.rings.any { it >= CLOSED } },
        f.fastCompletedId?.let { Earned(Milestone.FAST_COMPLETED, "fast:$it") },
        f.weekMet?.let { Earned(Milestone.WEEK_PLAN_MET, "week:$it") },
        f.newLowKg?.let { Earned(Milestone.NEW_LOW, "low:${f.day}") },
    ).filter { it.key !in celebrated }

    /** Today's trend when a real weigh-in today brought it to its lowest ever (the chart's "lowest so far"). */
    fun newLow(trend: List<app.kalil.core.trend.TrendPoint>, today: LocalDate): Double? {
        val last = trend.lastOrNull()?.takeIf { it.day == today && !it.interpolated } ?: return null
        val before = trend.dropLast(1).takeIf { it.isNotEmpty() } ?: return null
        return last.trendKg.takeIf { it < before.minOf { p -> p.trendKg } }
    }
}
