package app.kalil.core.med

/** FR-MA41: the mark sheet's „מתי“ chips. */
enum class WhenChip {
    /** „עכשיו, 10:03“. */
    NOW,

    /** „במועד, 10:00“ — only once the due has passed. */
    ON_TIME,

    /** „שעה אחרת“ — a time on the day of the mark. */
    OTHER,

    /** LATE: „ביום המועד, 10:00“. */
    DUE_DAY,

    /** LATE: „היום, עכשיו 09:00“. */
    TODAY_NOW,

    /** LATE: „יום ושעה אחרים“. */
    OTHER_DAY,
}

/**
 * 016 T731 (FR-MA41, A-17): the mark sheet's time — the chips it offers, the one preselected, each chip's instant and
 * the picker's bounds. The real time is kept (a late mark stays on its own day); it is never in the future and never
 * before [floor]. Pure; the schedule never moves because of a mark.
 */
object MarkTime {
    /** FirstDose's week back: a mark is at most this many days before the due it answers. */
    const val WEEK_BACK_DAYS = 6L
    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MILLIS = 24 * 60 * MINUTE_MILLIS

    fun chips(late: Boolean, target: DueDose, now: Long): List<WhenChip> = if (late) {
        listOf(WhenChip.DUE_DAY, WhenChip.TODAY_NOW, WhenChip.OTHER_DAY)
    } else {
        listOfNotNull(WhenChip.NOW, WhenChip.ON_TIME.takeIf { target.at <= now }, WhenChip.OTHER)
    }

    /** The picture of record: in LATE the due day (it usually happened then); otherwise now. */
    fun preselected(late: Boolean): WhenChip = if (late) WhenChip.DUE_DAY else WhenChip.NOW

    /** The chip's instant; null = the picker decides (OTHER, OTHER_DAY). */
    fun timeOf(chip: WhenChip, target: DueDose, now: Long): Long? = when (chip) {
        WhenChip.NOW, WhenChip.TODAY_NOW -> now
        WhenChip.ON_TIME, WhenChip.DUE_DAY -> target.at
        WhenChip.OTHER, WhenChip.OTHER_DAY -> null
    }

    /**
     * A-17: the earliest time a mark for [target] may have — the later of the due − [WEEK_BACK_DAYS] and a minute after
     * [previousAt] (the previous due's `takenAt`, or its due when it was never taken).
     */
    fun floor(target: DueDose, previousAt: Long?): Long {
        val week = target.at - WEEK_BACK_DAYS * DAY_MILLIS
        return previousAt?.let { maxOf(week, it + MINUTE_MILLIS) } ?: week
    }

    /** A picked time, kept between [floor] and [now]; never in the future (now wins over a floor after it). */
    fun clamp(at: Long, floor: Long, now: Long): Long = at.coerceIn(minOf(floor, now), now)
}
