package app.kalil.core.coach

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The weekly summary's numbers (US7 #1). Null = no data, never a made-up zero.
 * Stored as JSON in weekly_summary.statsJson: new fields must have defaults (review L8).
 */
@kotlinx.serialization.Serializable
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
        floorKcal: Int = 0,
    ): WeeklyStats {
        // 008 G8-19: days logged by the one rule (FR-E60); the averages over days with counted food only.
        val logged = days.filter { it.counted }
        val steps = days.mapNotNull { it.steps }
        return WeeklyStats(
            daysLogged = days.count { it.logged },
            avgKcal = logged.takeIf { it.isNotEmpty() }?.map { it.kcal }?.average()?.roundToInt(),
            // On target = between the floor and the target; a tiny partial log isn't "on target" (review L6).
            daysOnTarget = logged.count { it.kcal in floorKcal..targetKcal },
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
        append("- Days within target (floor to target): ${s.daysOnTarget}\n")
        append("- Average protein: ${s.avgProteinG?.let { "$it g" } ?: "-"}\n")
        append("- Water goal met: ${s.waterDaysMet}/7 days\n")
        append("- Workouts: ${s.workouts}\n")
        append("- Average steps: ${s.avgSteps ?: "-"}\n")
        append("- Weight trend change: ${s.trendChangeKg?.let { String.format(Locale.ROOT, "%+.1f kg", it) } ?: "-"}\n")
        // "## Narrative" belongs to Claude (data-repo-layout.md); the app's AI text has its own heading (review M1).
        narrative?.trim()?.takeIf { it.isNotEmpty() }?.let { append("\n## Notes\n\n").append(it).append('\n') }
    }

    /** "2026-W45" for the week starting Sunday [weekStart] (ISO week of its Monday) — data-repo layout. */
    fun isoWeekName(weekStart: java.time.LocalDate): String {
        val monday = weekStart.plusDays(1)
        val week = monday.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val year = monday.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR)
        return String.format(Locale.ROOT, "%d-W%02d", year, week)
    }

    /** Asks for the optional narrative: worked / slipped / one focus (US7 #1), numbers only from [stats]. */
    fun narrativePrompt(language: String): String {
        val lang = if (language == "he") "Hebrew (masculine forms)" else "English"
        return """
            Write the owner's weekly review in $lang, at most 120 words, warm and specific, never judging:
            1) what worked, 2) where it slipped, 3) one focus for next week. Use only the numbers given;
            don't invent any. You can't change targets — only suggest.
            """.trimIndent()
    }

    private const val TENTHS = 10.0
}
