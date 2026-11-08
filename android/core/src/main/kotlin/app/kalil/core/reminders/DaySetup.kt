package app.kalil.core.reminders

/**
 * Onboarding "day setup" (ux-flows §9 step 5, A8): wake-up and bedtime set the quiet hours
 * (30 min before sleep → wake-up, matching the 22:30–07:00 default), and meal windows must fit the awake day.
 */
object DaySetup {
    const val DEFAULT_WAKE = 7 * 60
    const val DEFAULT_SLEEP = 23 * 60
    private const val WIND_DOWN = 30
    private const val MIN_AWAKE = 8 * 60
    private const val DAY = 24 * 60

    enum class Problem { SHORT_DAY, WINDOW_ORDER, WINDOW_OUTSIDE_DAY }

    fun quietHours(wakeMin: Int, sleepMin: Int) = QuietHours(Math.floorMod(sleepMin - WIND_DOWN, DAY), wakeMin)

    fun check(wakeMin: Int, sleepMin: Int, windows: List<MealWindow>): Set<Problem> {
        val awake = Math.floorMod(sleepMin - wakeMin, DAY)
        val problems = mutableSetOf<Problem>()
        if (awake < MIN_AWAKE) problems += Problem.SHORT_DAY

        fun sinceWake(m: Int) = Math.floorMod(m - wakeMin, DAY)
        windows.forEach { w ->
            val start = sinceWake(w.startMin)
            val end = sinceWake(w.endMin)
            when {
                end <= start -> problems += Problem.WINDOW_ORDER
                end > awake - WIND_DOWN -> problems += Problem.WINDOW_OUTSIDE_DAY // quiet hours start then
            }
        }
        return problems
    }
}
