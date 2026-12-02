package app.kalil.core.today

/** Part of the day for Today's greeting (design-system v2 §J). */
enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }

/** DR-32: the time-of-day greeting, from the local hour. */
object Greeting {
    private const val HOURS = 24
    private const val MORNING_FROM = 5
    private const val AFTERNOON_FROM = 12
    private const val EVENING_FROM = 17
    private const val NIGHT_FROM = 22

    fun forHour(hour: Int): DayPart = when (Math.floorMod(hour, HOURS)) {
        in MORNING_FROM until AFTERNOON_FROM -> DayPart.MORNING
        in AFTERNOON_FROM until EVENING_FROM -> DayPart.AFTERNOON
        in EVENING_FROM until NIGHT_FROM -> DayPart.EVENING
        else -> DayPart.NIGHT
    }
}
