package app.kalil.core.coach

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T087 (US7 #2, FR-062): a compact, deterministic context — same data, same text, ≤ 2k tokens. */
class CoachContextBuilderTest {
    private val days = (1..14).map { d ->
        val day = java.time.LocalDate.of(2026, 10, 24).plusDays(d - 1L).toString()
        CoachDay(day, 1800 + d * 10, 110, 2000, logged = d % 5 != 0, workout = d % 3 == 0)
    }

    private val input = CoachInput(
        language = "en",
        goal = CoachGoal(
            weightKg = 92.4,
            trendKg = 92.9,
            goalKg = 85.0,
            mode = "LOSS",
            targetKcal = 1950,
            proteinTargetG = 140,
            floorKcal = 1500,
        ),
        today = CoachToday(
            day = "2026-11-07",
            time = "13:05",
            eatenKcal = 1130,
            remainingKcal = 820,
            proteinG = 85,
            waterMl = 1250,
            waterGoalMl = 2500,
            mealsLogged = 2,
            fasting = "INTERMITTENT 12:00-20:00, eating",
            workoutsThisWeek = "2/3",
            steps = 6240,
        ),
        days = days,
        change14Kg = -0.8,
        patterns = listOf("Late eating after 21:00: 30% of off-schedule moments", "Top reason: bored (40%)"),
        coachNotes = "Focus this week: protein at breakfast.",
        foodKnowledge = "Shakshuka at home ≈ 2 eggs + 1 tbsp oil.",
    )

    @Test
    fun `deterministic and contains every section`() {
        val a = CoachContextBuilder.build(input)
        assertThat(CoachContextBuilder.build(input)).isEqualTo(a)
        listOf("Goal", "Today", "Last 14 days", "Patterns", "Coach notes", "Food knowledge").forEach {
            assertThat(a).contains(it)
        }
        assertThat(a).contains("remaining 820 kcal")
        assertThat(a).contains("Focus this week: protein at breakfast.")
        assertThat(a).contains("Shakshuka")
    }

    @Test
    fun `F11_E1 fits the 2k-token budget even with huge notes - notes are cut, numbers never`() {
        val huge = input.copy(coachNotes = "word ".repeat(5_000), foodKnowledge = "food ".repeat(5_000))
        val text = CoachContextBuilder.build(huge)
        assertThat(CoachContextBuilder.estimateTokens(text)).isAtMost(CoachContextBuilder.MAX_TOKENS)
        assertThat(text).contains("remaining 820 kcal")
        assertThat(text).contains("…")
    }

    @Test
    fun `only the last 14 days, oldest first, unlogged days marked`() {
        val many = input.copy(days = days + days.map { it.copy(day = it.day.replace("2026-1", "2026-0")) })
        val text = CoachContextBuilder.build(many)
        assertThat(text.lines().count { it.startsWith("- 20") }).isEqualTo(CoachContextBuilder.MAX_DAYS)
        assertThat(text).contains("not logged")
    }

    @Test
    fun `missing data is said plainly, never invented`() {
        val bare = input.copy(
            goal = input.goal.copy(weightKg = null, trendKg = null, goalKg = null),
            today = input.today.copy(fasting = null, steps = null),
            days = emptyList(),
            change14Kg = null,
            patterns = emptyList(),
            coachNotes = null,
            foodKnowledge = null,
        )
        val text = CoachContextBuilder.build(bare)
        assertThat(text).contains("weight: unknown")
        assertThat(text).doesNotContain("Coach notes")
        assertThat(text).doesNotContain("null")
    }

    @Test
    fun `the rules tell the model it can only suggest, in the owner's language`() {
        val he = CoachContextBuilder.systemPrompt("he")
        assertThat(he).contains("Hebrew")
        assertThat(he).contains("never change")
        assertThat(CoachContextBuilder.systemPrompt("en")).contains("English")
    }
}
