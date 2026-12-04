package app.kalil.core.coach

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

data class CoachGoal(
    val weightKg: Double?,
    val trendKg: Double?,
    val goalKg: Double?,
    val mode: String,
    val targetKcal: Int,
    val proteinTargetG: Int,
    val floorKcal: Int,
)

data class CoachToday(
    val day: String,
    val time: String,
    val eatenKcal: Int,
    val remainingKcal: Int,
    val proteinG: Int,
    val waterMl: Int,
    val waterGoalMl: Int,
    val mealsLogged: Int,
    val fasting: String?,
    val workoutsThisWeek: String?,
    val steps: Int?,
)

/**
 * One logical day: [kcal] and [proteinG] from counted food only; [logged] by the one rule (008 FR-E60, `LoggedDay`);
 * [counted] = it has counted food — the averages use it (G8-19).
 */
data class CoachDay(
    val day: String,
    val kcal: Int,
    val proteinG: Int,
    val waterMl: Int,
    val logged: Boolean,
    val workout: Boolean,
    val steps: Int? = null,
    val counted: Boolean = logged,
)

data class CoachInput(
    val language: String,
    val goal: CoachGoal,
    val today: CoachToday,
    val days: List<CoachDay>,
    val change14Kg: Double?,
    val patterns: List<String>,
    val coachNotes: String?,
    val foodKnowledge: String?,
)

/**
 * The coach's context (T088, US7 #2, FR-062, plan.md §3): plain text built only from the owner's
 * data, the same every time for the same data, and ≤ [MAX_TOKENS]. Numbers always fit; the free
 * text (coach notes, food knowledge) is cut to the remaining budget.
 */
object CoachContextBuilder {
    const val MAX_TOKENS = 2000
    const val MAX_DAYS = 14
    private const val CHARS_PER_TOKEN = 3.0 // conservative for Hebrew; English is ~4
    private const val ELLIPSIS = "…"
    private const val NOTES_SHARE = 0.6

    fun estimateTokens(text: String): Int = ceil(text.length / CHARS_PER_TOKEN).toInt()

    fun systemPrompt(language: String): String {
        val lang = if (language == "he") "Hebrew (masculine forms)" else "English"
        return """
            You are Kalil's coach for one person who is losing weight. Answer in $lang.
            Use only the data in the context; if something isn't there, say you don't know.
            Be brief (≤ 120 words), warm and practical. Never judge or shame.
            You can only suggest: you never change targets, logs or settings, and you never
            give a calorie number below the floor (or below today's target, when that is lower).
            Medical questions → suggest a professional.
            """.trimIndent()
    }

    fun build(input: CoachInput): String {
        val numbers = numbers(input)
        val budget = MAX_TOKENS * CHARS_PER_TOKEN - numbers.length
        val notes = input.coachNotes?.trim()?.takeIf { it.isNotEmpty() }
        val food = input.foodKnowledge?.trim()?.takeIf { it.isNotEmpty() }
        val notesBudget = if (food == null) budget else budget * NOTES_SHARE
        return buildString {
            append(numbers)
            val noteText = notes?.let { cut(it, (notesBudget - HEADER).toInt()) }
            noteText?.let { append("\n## Coach notes\n").append(it).append('\n') }
            food?.let {
                val left = (MAX_TOKENS * CHARS_PER_TOKEN - length - HEADER).toInt()
                append("\n## Food knowledge\n").append(cut(it, left)).append('\n')
            }
        }
    }

    private const val HEADER = 24

    private fun cut(text: String, max: Int): String = when {
        max <= 0 -> ELLIPSIS
        text.length <= max -> text
        else -> text.take(max - 1).trimEnd() + ELLIPSIS
    }

    private fun numbers(i: CoachInput): String = buildString {
        val g = i.goal
        append("## Goal\n")
        append(
            "- mode ${g.mode}; target ${g.targetKcal} kcal/day; floor ${g.floorKcal}; protein ${g.proteinTargetG} g\n",
        )
        append("- weight: ${kg(g.weightKg)}; trend: ${kg(g.trendKg)}; goal: ${kg(g.goalKg)}")
        i.change14Kg?.let { append("; 14-day trend change ${signed(it)} kg") }
        append('\n')
        val t = i.today
        append("\n## Today ${t.day}, ${t.time}\n")
        append("- eaten ${t.eatenKcal} kcal, remaining ${t.remainingKcal} kcal; ")
        append("protein ${t.proteinG} g; meals ${t.mealsLogged}\n")
        append("- water ${t.waterMl}/${t.waterGoalMl} ml")
        t.steps?.let { append("; steps $it") }
        t.workoutsThisWeek?.let { append("; workouts this week $it") }
        append('\n')
        t.fasting?.let { append("- fasting: $it\n") }
        val days = i.days.sortedBy { it.day }.takeLast(MAX_DAYS)
        if (days.isNotEmpty()) {
            append("\n## Last 14 days\n")
            days.forEach { d ->
                append("- ${d.day}: ")
                append(
                    when {
                        d.counted -> "${d.kcal} kcal, ${d.proteinG} g protein"
                        d.logged -> "logged, no counted food yet"
                        else -> "not logged"
                    },
                )
                append(", water ${d.waterMl} ml")
                if (d.workout) append(", workout")
                append('\n')
            }
            val logged = days.filter { it.counted }
            if (logged.isNotEmpty()) {
                append(
                    "- average on logged days: ${logged.map {
                        it.kcal
                    }.average().roundToInt()} kcal (${logged.size}/${days.size} days)\n",
                )
            }
        }
        if (i.patterns.isNotEmpty()) {
            append("\n## Patterns\n")
            i.patterns.forEach { append("- ").append(it).append('\n') }
        }
    }

    private fun kg(v: Double?) = v?.let { String.format(Locale.ROOT, "%.1f kg", it) } ?: "unknown"

    private fun signed(v: Double) = String.format(Locale.ROOT, "%+.1f", v)
}
