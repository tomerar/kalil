package app.kalil.core.brand

/**
 * 014 FR-V13 (D-104, amends D-100; plan §5): what the header bubble shows. A time band of the logical day, or a
 * one-shot action — never a value. [COMPANION] is not a picture: the UI maps it to the screen's own kind (Today and
 * Food FOOD, Progress PROGRESS, More SETTINGS; an area screen always shows its own kind).
 */
enum class BubbleMood { MORNING, COMPANION, SLEEPY, NICE_JOB, CLOSED, THINKING }

/**
 * The one-shot actions the bubble answers (FR-V13). SC-V5: none carries a number — a save with weight up or down,
 * calories under or over, is the same [Saved].
 */
sealed interface BubbleEvent {
    /** A logging save (food, water, weigh-in, workout): NICE_JOB for [BubbleMoods.HOP_MILLIS]. */
    data object Saved : BubbleEvent

    /** The day was closed: CLOSED. */
    data object DayClosed : BubbleEvent

    /** Claude is reading: THINKING. */
    data object ClaudeReading : BubbleEvent

    companion object {
        val ALL: List<BubbleEvent> get() = listOf(Saved, DayClosed, ClaudeReading)
    }
}

/** The rule (test-first, `BubbleMoodTest`). */
object BubbleMoods {
    /** Close-day off (A-16): SLEEPY starts at 21:00. */
    const val DEFAULT_CLOSE_MINUTE = 21 * 60

    /** FR-V13: the NICE_JOB hop after a save lasts 1.8 s. */
    const val HOP_MILLIS = 1_800L

    /** FR-V13: the companion band starts at 11:00. */
    private const val COMPANION_FROM = 11 * 60
    private const val DAY = 24 * 60
    private const val HOUR = 60

    /**
     * The mood at [minuteOfDay] (local clock, 0…1439). An [event] wins; otherwise the band, in minutes from the
     * logical day's start ([dayStartHour], as `CloseDay.absorbs`): day start – 10:59 MORNING, 11:00 – the close-day
     * time ([closeDayMinute], null = off → 21:00) COMPANION, then SLEEPY until the next day start. A close-day time at
     * or before 11:00 (relative) leaves no COMPANION band (A-16). The greeting text is not this (`Greeting.forHour`).
     */
    fun of(minuteOfDay: Int, dayStartHour: Int, closeDayMinute: Int?, event: BubbleEvent?): BubbleMood =
        when (event) {
            BubbleEvent.Saved -> BubbleMood.NICE_JOB
            BubbleEvent.DayClosed -> BubbleMood.CLOSED
            BubbleEvent.ClaudeReading -> BubbleMood.THINKING
            null -> band(minuteOfDay, dayStartHour, closeDayMinute ?: DEFAULT_CLOSE_MINUTE)
        }

    private fun band(minute: Int, dayStartHour: Int, close: Int): BubbleMood {
        fun rel(m: Int) = Math.floorMod(m - dayStartHour * HOUR, DAY)
        val now = rel(minute)
        val companion = rel(COMPANION_FROM)
        val sleepy = rel(close)
        return when {
            sleepy <= companion -> if (now < sleepy) BubbleMood.MORNING else BubbleMood.SLEEPY
            now < companion -> BubbleMood.MORNING
            now < sleepy -> BubbleMood.COMPANION
            else -> BubbleMood.SLEEPY
        }
    }
}
