package app.kalil.core.claude

/** 003 T351: when a meal from Claude was eaten, from the block's local "HH:MM" (contracts/claude-meal-share.md). */
object ClaudeMealTime {
    private const val MS_PER_MINUTE = 60_000L
    private const val MINUTES_PER_DAY = 24 * 60
    private const val SKEW_MINUTES = 15

    /**
     * [minuteOfDay] null → [nowMillis]. A time up to 15 min ahead is clock skew → now; further ahead it was
     * yesterday (he ate at 23:40 and shares at 00:30). The zone is the phone's ([offsetMin]).
     */
    fun eatenAt(minuteOfDay: Int?, nowMillis: Long, offsetMin: Int): Long {
        if (minuteOfDay == null) return nowMillis
        val localNow = nowMillis + offsetMin * MS_PER_MINUTE
        val nowMinute = Math.floorMod(localNow / MS_PER_MINUTE, MINUTES_PER_DAY.toLong()).toInt()
        val ahead = minuteOfDay - nowMinute
        return when {
            ahead <= 0 -> nowMillis - (nowMinute - minuteOfDay) * MS_PER_MINUTE - localNow % MS_PER_MINUTE
            ahead <= SKEW_MINUTES -> nowMillis
            else -> nowMillis + (ahead - MINUTES_PER_DAY) * MS_PER_MINUTE - localNow % MS_PER_MINUTE
        }
    }
}
