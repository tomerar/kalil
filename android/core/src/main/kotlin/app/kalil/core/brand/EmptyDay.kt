package app.kalil.core.brand

/** 014 FR-V41 (ux-flows §12): the three pages of an empty Food day, each with its LARGE bubble's [mood]. */
enum class EmptyBand(val mood: BubbleMood) {
    /** The day start – 10:59: „יום חדש, דף נקי“ · „צלם ארוחה“ · „כמו אתמול בבוקר“. */
    MORNING(BubbleMood.MORNING),

    /** 11:00 – the close-day time: „מה אכלת היום?“ · „צלם ארוחה“ · „+ הוסף“. */
    NOON(BubbleMood.COMPANION),

    /** The close-day time – the next day start, and any earlier day: „אפשר בקירוב“ · „הערכה גסה“ · „+ הוסף“. */
    EVENING(BubbleMood.SLEEPY),
}

/** The rule (test-first, `EmptyDayTest`). */
object EmptyDay {
    /**
     * The page for an empty day at [minuteOfDay], or null for none: a day ahead ([dayOffset] < 0, a plan) and a day
     * that already has a state ([hasState]: closed, fasted, sick, a break) say what they are elsewhere. Today uses the
     * header bubble's bands (A-16, [BubbleMoods.of]: minutes from [dayStartHour], close-day off → 21:00); an earlier
     * day is over, so it gets the evening page (P12: a rough guess beats an empty day).
     */
    fun of(minuteOfDay: Int, dayStartHour: Int, closeDayMinute: Int?, dayOffset: Int, hasState: Boolean): EmptyBand? =
        when {
            dayOffset < 0 || hasState -> null
            dayOffset > 0 -> EmptyBand.EVENING
            else -> when (BubbleMoods.of(minuteOfDay, dayStartHour, closeDayMinute, null)) {
                BubbleMood.MORNING -> EmptyBand.MORNING
                BubbleMood.SLEEPY -> EmptyBand.EVENING
                else -> EmptyBand.NOON
            }
        }
}
