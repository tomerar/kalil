package app.kalil.core.reminders

import app.kalil.core.model.MealSlot

/**
 * Onboarding "day setup" (ux-flows §9 step 5, A8; v2: 003 FR-E02): wake-up and bedtime set the quiet hours
 * (30 min before sleep → wake-up, matching the 22:30–07:00 default), and each meal must fit the awake day.
 * Problems name the meal and carry a fix the app can apply in one tap.
 */
object DaySetup {
    const val DEFAULT_WAKE = 7 * 60
    const val DEFAULT_SLEEP = 23 * 60
    private const val WIND_DOWN = 30
    private const val AFTER_WAKE = 30
    private const val MIN_AWAKE = 8 * 60
    private const val DAY = 24 * 60
    private const val HALF_DAY = 12 * 60
    private const val BEDTIME_FROM = 20 * 60 // a plausible bedtime for the AM/PM guess: 20:00 …
    private const val BEDTIME_UNTIL = 3 * 60 // … 03:00

    enum class Kind { SHORT_DAY, MEAL_BEFORE_WAKE, MEAL_AFTER_QUIET, WINDOW_ORDER }

    /** One problem: [slot] = the meal (null for SHORT_DAY); [fix] = the meal's suggested window. */
    data class DayProblem(
        val kind: Kind,
        val slot: MealSlot?,
        val fix: MealWindow? = null,
        /** SHORT_DAY: an AM/PM slip guess ("11:00 → 23:00"), or null. */
        val suggestedSleepMin: Int? = null,
    )

    fun quietHours(wakeMin: Int, sleepMin: Int) = QuietHours(Math.floorMod(sleepMin - WIND_DOWN, DAY), wakeMin)

    /**
     * 003 re-audit E-01: a reminder time (weigh-in, the water window) that would fall inside the quiet hours of this
     * day moves into it — a daily time to [AFTER_WAKE] min after waking, an interval's ends inside the awake part.
     * A schedule that already fits is returned unchanged (his own choices stay).
     */
    fun fitReminder(schedule: ReminderSchedule?, wakeMin: Int, sleepMin: Int): ReminderSchedule? {
        val quietStart = Math.floorMod(sleepMin - WIND_DOWN - wakeMin, DAY) // minutes after waking

        fun rel(m: Int) = Math.floorMod(m - wakeMin, DAY)

        fun abs(r: Int) = Math.floorMod(wakeMin + r, DAY)

        fun awake(m: Int) = rel(m) < quietStart
        return when (schedule) {
            is ReminderSchedule.Daily ->
                if (awake(
                        schedule.atMin,
                    )
                ) {
                    schedule
                } else {
                    ReminderSchedule.Daily(abs(AFTER_WAKE.coerceAtMost(quietStart)))
                }
            is ReminderSchedule.Interval -> {
                val start = if (awake(schedule.startMin)) rel(schedule.startMin) else AFTER_WAKE
                val end = if (rel(schedule.endMin) in 1..quietStart) rel(schedule.endMin) else quietStart
                if (start >= end) schedule else ReminderSchedule.Interval(schedule.everyMin, abs(start), abs(end))
            }
            else -> schedule
        }
    }

    fun problems(wakeMin: Int, sleepMin: Int, windows: List<MealWindow>): List<DayProblem> {
        val awake = Math.floorMod(sleepMin - wakeMin, DAY)
        if (awake <
            MIN_AWAKE
        ) {
            return listOf(DayProblem(Kind.SHORT_DAY, null, suggestedSleepMin = amPmGuess(wakeMin, sleepMin)))
        }
        val quietStart = awake - WIND_DOWN

        fun since(m: Int) = Math.floorMod(m - wakeMin, DAY)
        return windows.mapNotNull { w ->
            val start = since(w.startMin)
            val end = since(w.endMin)
            val kind = when {
                // Starts while he's asleep: closer to wake-up → "before you wake", else "after quiet hours".
                start >= quietStart -> if (start >
                    (quietStart + DAY) / 2
                ) {
                    Kind.MEAL_BEFORE_WAKE
                } else {
                    Kind.MEAL_AFTER_QUIET
                }
                end <= start -> Kind.WINDOW_ORDER
                end > quietStart -> Kind.MEAL_AFTER_QUIET
                else -> null
            }
            kind?.let { DayProblem(it, w.slot, fix = MealPlanSuggester.windowFor(w.slot, wakeMin, sleepMin) ?: w) }
        }
    }

    /** Every meal with a problem gets its fix; the rest stay exactly as they are (FR-E03: Continue never blocks). */
    fun applyFixes(wakeMin: Int, sleepMin: Int, windows: List<MealWindow>): List<MealWindow> {
        val fixes = problems(wakeMin, sleepMin, windows).filter { it.slot != null && it.fix != null }
            .associate { it.slot to it.fix!! }
        return windows.map { fixes[it.slot] ?: it }
    }

    private fun amPmGuess(wakeMin: Int, sleepMin: Int): Int? {
        val other = Math.floorMod(sleepMin + HALF_DAY, DAY)
        val plausible = other >= BEDTIME_FROM || other <= BEDTIME_UNTIL
        return other.takeIf { plausible && Math.floorMod(it - wakeMin, DAY) >= MIN_AWAKE }
    }
}
