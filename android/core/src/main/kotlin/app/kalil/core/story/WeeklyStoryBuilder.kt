package app.kalil.core.story

import app.kalil.core.coach.WeeklyStats
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Habit { LOGGING, WATER, FASTING }

enum class Focus { ONE_MEAL_A_DAY, WATER, WORKOUTS, CALORIES, KEEP_GOING, REST }

/** One page of the Weekly Story. Numbers are null when there was no data (never a made-up zero). */
@Serializable
sealed interface StoryCard {
    @Serializable
    data class BestHabit(val habit: Habit?, val days: Int) : StoryCard

    @Serializable
    data class Calories(val daysOnTarget: Int, val daysLogged: Int, val avgKcal: Int?) : StoryCard

    @Serializable
    data class Movement(val workoutsDone: Int, val workoutsPlanned: Int, val avgSteps: Int?) : StoryCard

    @Serializable
    data class Weight(val changeKg: Double?) : StoryCard

    @Serializable
    data class Focus(val focus: app.kalil.core.story.Focus) : StoryCard
}

/** [weekEnd] = the Sunday that closed the week; [stats] = WeeklySummaryStats for Mon–Sun. */
data class StoryInput(
    val weekEnd: LocalDate,
    val stats: WeeklyStats,
    val workoutsDone: Int,
    val workoutsPlanned: Int,
    val fastsCompleted: Int,
    /** Days of the week lived in Sick, Travel or Break (FR-D09). */
    val pausedDays: Int = 0,
)

@Serializable
data class WeeklyStory(
    @Serializable(with = LocalDateText::class) val weekStart: LocalDate,
    val rough: Boolean,
    val cards: List<StoryCard>,
    /** Most of the week in a life mode: a rest story — no targets, never "rough" (pause, never shame). */
    val rest: Boolean = false,
)

/** 002 FR-D10: the Weekly Story — deterministic, Mon–Sun, shown from Monday 06:00, kind when rough. */
object WeeklyStoryBuilder {
    const val SHOW_FROM_MIN = 6 * 60
    const val ROUGH_BELOW_DAYS = 3
    private const val WATER_GOOD_DAYS = 4
    private const val REST_FROM_DAYS = 4
    private const val DAYS_IN_WEEK = 7L

    /** The Monday of the week whose story is the latest one on [today], or null before Monday 06:00. */
    fun weekToShow(today: LocalDate, minuteOfDay: Int): LocalDate? {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (today == monday && minuteOfDay < SHOW_FROM_MIN) return null
        return monday.minusWeeks(1)
    }

    fun build(i: StoryInput): WeeklyStory {
        val s = i.stats
        val rest = i.pausedDays >= REST_FROM_DAYS
        val rough = !rest && s.daysLogged < ROUGH_BELOW_DAYS
        val best = listOf(
            Habit.LOGGING to s.daysLogged,
            Habit.WATER to s.waterDaysMet,
            Habit.FASTING to i.fastsCompleted,
        )
            .filter { it.second > 0 }
            .maxByOrNull { it.second } // first wins a tie: the list order is the tie-break
        val focus = when {
            rest -> Focus.REST
            rough -> Focus.ONE_MEAL_A_DAY
            s.waterDaysMet < WATER_GOOD_DAYS -> Focus.WATER
            i.workoutsDone < i.workoutsPlanned -> Focus.WORKOUTS
            s.daysOnTarget * 2 < s.daysLogged -> Focus.CALORIES
            else -> Focus.KEEP_GOING
        }
        return WeeklyStory(
            weekStart = i.weekEnd.minusDays(DAYS_IN_WEEK - 1),
            rough = rough,
            rest = rest,
            cards = listOf(
                StoryCard.BestHabit(best?.first, best?.second ?: 0),
                StoryCard.Calories(s.daysOnTarget, s.daysLogged, s.avgKcal),
                StoryCard.Movement(i.workoutsDone, i.workoutsPlanned, s.avgSteps),
                StoryCard.Weight(s.trendChangeKg),
                StoryCard.Focus(focus),
            ),
        )
    }
}

/** ISO date text (yyyy-MM-dd) for kotlinx.serialization. */
object LocalDateText : kotlinx.serialization.KSerializer<LocalDate> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "LocalDate",
        kotlinx.serialization.descriptors.PrimitiveKind.STRING,
    )

    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: LocalDate) =
        encoder.encodeString(value.toString())

    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): LocalDate =
        LocalDate.parse(decoder.decodeString())
}
