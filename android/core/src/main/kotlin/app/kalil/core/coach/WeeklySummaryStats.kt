package app.kalil.core.coach

import java.util.Locale
import kotlin.math.roundToInt

/** The weekly summary's numbers (US7 #1). Null = no data, never a made-up zero. */
data class WeeklyStats(
    val daysLogged: Int,
    val avgKcal: Int?,
    val daysOnTarget: Int,
    val avgProteinG: Int?,
    val waterDaysMet: Int,
    val workouts: String,
    val avgSteps: Int?,
    val trendChangeKg: Double?,
)

/** T090 (FR-063): deterministic weekly stats + the Markdown pushed to `summaries/weekly/`. */
object WeeklySummaryStats {
    @Suppress("LongParameterList") // one input per number on the summary
    fun compute(
        days: List<CoachDay>,
        waterGoalMl: Int,
        targetKcal: Int,
        workoutsDone: Int,
        workoutsPlanned: Int,
        trendStartKg: Double?,
        trendEndKg: Double?,
    ): WeeklyStats {
        val logged = days.filter { it.logged }
        val steps = days.mapNotNull { it.steps }
        return WeeklyStats(
            daysLogged = logged.size,
            avgKcal = logged.takeIf { it.isNotEmpty() }?.map { it.kcal }?.average()?.roundToInt(),
            daysOnTarget = logged.count { it.kcal <= targetKcal },
            avgProteinG = logged.takeIf { it.isNotEmpty() }?.map { it.proteinG }?.average()?.roundToInt(),
            waterDaysMet = days.count { waterGoalMl > 0 && it.waterMl >= waterGoalMl },
            workouts = "$workoutsDone/$workoutsPlanned",
            avgSteps = steps.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            trendChangeKg = if (trendStartKg != null && trendEndKg != null) {
                ((trendEndKg - trendStartKg) * TENTHS).roundToInt() / TENTHS
            } else {
                null
            },
        )
    }

    /** English Markdown (read by Claude and the owner in the repo); the app shows its own localized card. */
    fun markdown(weekStart: String, s: WeeklyStats, narrative: String?): String = buildString {
        append("# Week of $weekStart\n\n## Numbers (app)\n\n")
        append("- Days logged: ${s.daysLogged}/7\n")
        append("- Average intake on logged days: ${s.avgKcal?.let { "$it kcal" } ?: "-"}\n")
        append("- Days at or under target: ${s.daysOnTarget}\n")
        append("- Average protein: ${s.avgProteinG?.let { "$it g" } ?: "-"}\n")
        append("- Water goal met: ${s.waterDaysMet}/7 days\n")
        append("- Workouts: ${s.workouts}\n")
        append("- Average steps: ${s.avgSteps ?: "-"}\n")
        append("- Weight trend change: ${s.trendChangeKg?.let { String.format(Locale.ROOT, "%+.1f kg", it) } ?: "-"}\n")
        narrative?.trim()?.takeIf { it.isNotEmpty() }?.let { append("\n## Narrative\n\n").append(it).append('\n') }
    }

    private const val TENTHS = 10.0
}
