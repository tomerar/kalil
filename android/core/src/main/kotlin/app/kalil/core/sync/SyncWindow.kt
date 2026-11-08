package app.kalil.core.sync

/**
 * When the app pushes to kalil-data (contracts/data-repo-layout.md › Sync schedule): changes are
 * debounced during the day (07:00–23:00) and held until 07:00 at night; `state/now.json` is
 * refreshed at :50 so Claude's run at :00 (07:00–23:00) sees fresh state. Minutes of day in,
 * delays in minutes out.
 */
object SyncWindow {
    const val DEBOUNCE_MINUTES = 5
    const val DAY_START = 7 * 60
    const val DAY_END = 23 * 60
    private const val DAY = 24 * 60
    private const val HOUR = 60
    private const val STATE_MINUTE = 50
    private const val FIRST_STATE = DAY_START - (HOUR - STATE_MINUTE)
    private const val LAST_STATE = DAY_END - (HOUR - STATE_MINUTE)

    fun pushDelayMinutes(minuteOfDay: Int): Int {
        if (minuteOfDay in DAY_START until DAY_END) return DEBOUNCE_MINUTES
        val untilStart = (DAY_START - minuteOfDay + DAY) % DAY
        return maxOf(untilStart, DEBOUNCE_MINUTES)
    }

    fun minutesUntilStatePush(minuteOfDay: Int): Int {
        var next = minuteOfDay - minuteOfDay % HOUR + STATE_MINUTE
        if (next <= minuteOfDay) next += HOUR
        if (next > LAST_STATE) next = FIRST_STATE + DAY
        if (next < FIRST_STATE) next = FIRST_STATE
        return next - minuteOfDay
    }

    /** Claude's hourly run (07:00–23:00 at :00): minute of day of the next run; > 1440 = tomorrow. */
    fun nextClaudeRunMinute(minuteOfDay: Int): Int {
        val next = (minuteOfDay / HOUR + 1) * HOUR
        return when {
            next < DAY_START -> DAY_START
            next > DAY_END -> DAY_START + DAY
            else -> next
        }
    }

    /** Claude runs hourly 07:00–23:00. */
    const val REVIEW_LATE_MINUTES = 3 * 60

    /**
     * R10: the hourly review stopped (plan limit, task disabled). Late = more than 3 h since the last
     * run, or never, while it should be running (09:00–23:00, so the first runs of the day count).
     */
    fun reviewLate(lastRunAt: Long?, nowMillis: Long, minuteOfDay: Int, setUpAt: Long? = null): Boolean {
        if (minuteOfDay !in DAY_START + REVIEW_GRACE until DAY_END) return false
        val since = lastRunAt ?: setUpAt ?: return false
        return nowMillis - since > REVIEW_LATE_MINUTES * MILLIS_PER_MINUTE
    }

    private const val REVIEW_GRACE = 2 * 60
    private const val MILLIS_PER_MINUTE = 60_000L
}
