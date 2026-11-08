package app.kalil.core.lifemode

import app.kalil.core.habits.Adherence
import app.kalil.core.layout.LifeMode
import app.kalil.core.model.ReminderType
import app.kalil.core.target.DayIntake
import java.time.LocalDate

/**
 * One stretch in a life mode, in logical days. [ended] = the day the owner went back to Normal
 * (that day is Normal again); [plannedEnd] = the last day the owner planned, inclusive.
 */
data class LifeModePeriod(val mode: LifeMode, val start: LocalDate, val plannedEnd: LocalDate?, val ended: LocalDate?)

/** What a mode changes (002 FR-D09). */
data class LifeModeEffects(
    private val reminders: Set<ReminderType>,
    val showTargets: Boolean,
    val streaksPaused: Boolean,
    val excludeFromTdee: Boolean,
    /** Fasting reminders and workout nudges stop (Sick, Break). Travel keeps them optional. */
    val fastingWorkoutsPaused: Boolean,
) {
    fun allows(type: ReminderType): Boolean = type in reminders

    /** Today's NextActionCard asks for meals only in Normal (Travel: no meal-window nags; Sick/Break: rest). */
    val mealNudges: Boolean get() = ReminderType.MEAL in reminders && !streaksPaused
}

/** Life modes (002 FR-D09, D-36): kindness without corrupting the algorithm — pause, never shame. */
object LifeModeRules {
    private val ALL = ReminderType.entries.toSet()
    private val WATER = setOf(ReminderType.WATER)

    fun effects(mode: LifeMode): LifeModeEffects = when (mode) {
        LifeMode.NORMAL -> LifeModeEffects(ALL, true, false, false, false)
        LifeMode.SICK, LifeMode.BREAK -> LifeModeEffects(WATER, false, true, true, true)
        LifeMode.TRAVEL -> LifeModeEffects(ALL - ReminderType.MEAL, true, true, true, false)
    }

    /** The mode on [day]: a mode started mid-day covers that whole day; the latest-started period wins. */
    fun modeOn(day: LocalDate, periods: List<LifeModePeriod>): LifeMode =
        periods.filter { covers(it, day) }.maxByOrNull { it.start }?.mode ?: LifeMode.NORMAL

    /** The mode today: same as [modeOn] — a planned end in the past means Normal again (F17 B1). */
    fun current(periods: List<LifeModePeriod>, today: LocalDate): LifeMode = modeOn(today, periods)

    /** The planned end has passed: the app records the period as ended (on its next resume). */
    fun expired(p: LifeModePeriod, today: LocalDate): Boolean =
        p.ended == null && p.plannedEnd != null && today > p.plannedEnd

    /** Adaptive TDEE uses only days lived in Normal (FR-D09, D-36). */
    fun countedForTdee(days: List<DayIntake>, periods: List<LifeModePeriod>): List<DayIntake> =
        days.filter { !effects(modeOn(it.day, periods)).excludeFromTdee }

    /** A week with any day in a mode that pauses streaks. */
    fun pausesStreak(week: List<LocalDate>, periods: List<LifeModePeriod>): Boolean =
        week.any { effects(modeOn(it, periods)).streaksPaused }

    /**
     * Week streak (FR-051) with pauses: [weeks] oldest → newest; weeks whose index is in [paused] are
     * skipped — they neither break the streak nor add to it.
     */
    fun weekStreak(weeks: List<Adherence>, paused: Set<Int>, current: Adherence): Int {
        val past = weeks.withIndex().filter { it.index !in paused }.map { it.value }
            .asReversed().takeWhile { it.met }.size
        return past + if (current.met) 1 else 0
    }

    /**
     * NextActionCard offers a life mode (US-D8 #1) after 2 whole days with nothing logged — only in Normal,
     * and only for someone who logged before (a new user isn't "quiet").
     */
    fun suggestAfterQuietDays(loggedDays: Set<LocalDate>, today: LocalDate, mode: LifeMode): Boolean {
        val quiet = (1L..QUIET_DAYS).map { today.minusDays(it) }
        return mode == LifeMode.NORMAL &&
            quiet.none { it in loggedDays } &&
            loggedDays.any { it < today.minusDays(QUIET_DAYS) }
    }

    private const val QUIET_DAYS = 2L

    private fun covers(p: LifeModePeriod, day: LocalDate): Boolean =
        day >= p.start &&
            (p.ended == null || day < p.ended) &&
            (p.plannedEnd == null || day <= p.plannedEnd)
}
