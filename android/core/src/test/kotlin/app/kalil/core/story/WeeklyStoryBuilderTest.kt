package app.kalil.core.story

import app.kalil.core.coach.WeeklyStats
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 002 FR-D10 / F18: five deterministic cards for Mon–Sun, a kind rough-week variant. */
class WeeklyStoryBuilderTest {
    private val sunday = LocalDate.of(2026, 11, 8)
    private val good = WeeklyStats(
        daysLogged = 6,
        avgKcal = 1980,
        daysOnTarget = 5,
        avgProteinG = 120,
        waterDaysMet = 3,
        workouts = "3/3",
        avgSteps = 8400,
        trendChangeKg = -0.4,
    )

    private fun build(stats: WeeklyStats, done: Int = 3, planned: Int = 3, fasts: Int = 0) =
        WeeklyStoryBuilder.build(StoryInput(sunday, stats, done, planned, fasts))

    @Test
    fun `F18_G1 the week just ended is Mon-Sun, shown from Monday 06-00`() {
        assertThat(WeeklyStoryBuilder.weekToShow(LocalDate.of(2026, 11, 9), minuteOfDay = 6 * 60))
            .isEqualTo(LocalDate.of(2026, 11, 2))
        assertThat(WeeklyStoryBuilder.weekToShow(LocalDate.of(2026, 11, 9), minuteOfDay = 5 * 60 + 59)).isNull()
        // Later in the week the same story is still the latest one.
        assertThat(WeeklyStoryBuilder.weekToShow(LocalDate.of(2026, 11, 12), minuteOfDay = 60))
            .isEqualTo(LocalDate.of(2026, 11, 2))
    }

    @Test
    fun `F18_G1 five cards in a fixed order - best habit, calories, movement, weight, one focus`() {
        val story = build(good)
        assertThat(story.weekStart).isEqualTo(LocalDate.of(2026, 11, 2))
        assertThat(story.rough).isFalse()
        assertThat(story.cards).containsExactly(
            StoryCard.BestHabit(Habit.LOGGING, days = 6),
            StoryCard.Calories(daysOnTarget = 5, daysLogged = 6, avgKcal = 1980),
            StoryCard.Movement(workoutsDone = 3, workoutsPlanned = 3, avgSteps = 8400),
            StoryCard.Weight(changeKg = -0.4),
            StoryCard.Focus(Focus.WATER), // the weakest habit: water on 3 of 7 days
        ).inOrder()
        // Deterministic: same input, same story.
        assertThat(build(good)).isEqualTo(story)
    }

    @Test
    fun `F18_B1 under 3 logged days - the rough-week variant, the smallest next step`() {
        val story = build(good.copy(daysLogged = 2, daysOnTarget = 1, waterDaysMet = 0), done = 0)
        assertThat(story.rough).isTrue()
        assertThat(story.cards).hasSize(5)
        assertThat(story.cards.last()).isEqualTo(StoryCard.Focus(Focus.ONE_MEAL_A_DAY))
    }

    @Test
    fun `best habit ties go to the first in a fixed order, fasting counts, nothing at all is null`() {
        assertThat(build(good.copy(daysLogged = 4, waterDaysMet = 4)).cards.first())
            .isEqualTo(StoryCard.BestHabit(Habit.LOGGING, days = 4))
        assertThat(build(good.copy(daysLogged = 4, waterDaysMet = 2), fasts = 6).cards.first())
            .isEqualTo(StoryCard.BestHabit(Habit.FASTING, days = 6))
        val empty = WeeklyStats(0, null, 0, null, 0, "0/0", null, null)
        assertThat(build(empty, done = 0, planned = 0).cards.first()).isEqualTo(StoryCard.BestHabit(null, days = 0))
    }

    @Test
    fun `focus - water met, workouts short, then calories, else keep going`() {
        assertThat(build(good.copy(waterDaysMet = 6), done = 1).cards.last()).isEqualTo(StoryCard.Focus(Focus.WORKOUTS))
        assertThat(build(good.copy(waterDaysMet = 6, daysOnTarget = 2)).cards.last())
            .isEqualTo(StoryCard.Focus(Focus.CALORIES))
        assertThat(build(good.copy(waterDaysMet = 6)).cards.last()).isEqualTo(StoryCard.Focus(Focus.KEEP_GOING))
    }

    @Test
    fun `no weigh-ins - the weight card says so (null), never a made-up zero`() {
        assertThat(build(good.copy(trendChangeKg = null)).cards[3]).isEqualTo(StoryCard.Weight(changeKg = null))
    }

    @Test
    fun `stored as JSON and read back unchanged (weekly_story cardsJson)`() {
        val story = build(good)
        val json = kotlinx.serialization.json.Json.encodeToString(WeeklyStory.serializer(), story)
        assertThat(kotlinx.serialization.json.Json.decodeFromString(WeeklyStory.serializer(), json)).isEqualTo(story)
    }

    @Test
    fun `a week mostly in Sick, Travel or Break - the rest variant, never rough, the focus is rest`() {
        val sick = WeeklyStoryBuilder.build(
            StoryInput(sunday, good.copy(daysLogged = 1, daysOnTarget = 0), 0, 1, 0, pausedDays = 5),
        )
        assertThat(sick.rest).isTrue()
        assertThat(sick.rough).isFalse()
        assertThat(sick.cards.last()).isEqualTo(StoryCard.Focus(Focus.REST))
        assertThat(build(good).rest).isFalse()
    }
}
