package app.kalil.core.ai

/**
 * Client-side AI rate limit (FR-061, contract: 4/min, 60/day, configurable). Deterministic: the
 * caller passes time and logical day. Denied attempts consume nothing.
 */
class AiRateLimiter(
    private val perMinute: Int = DEFAULT_PER_MINUTE,
    private val perDay: Int = DEFAULT_PER_DAY,
) {
    sealed interface Decision {
        data object Allowed : Decision

        /** [daily]: the day's budget is used up (retry tomorrow); else retry at [retryAtMillis]. */
        data class Denied(val retryAtMillis: Long, val daily: Boolean) : Decision
    }

    private val recent = ArrayDeque<Long>()
    private var day: String? = null
    private var dayCount = 0

    @Synchronized
    fun tryAcquire(nowMillis: Long, logicalDay: String): Decision {
        if (logicalDay != day) {
            day = logicalDay
            dayCount = 0
        }
        while (recent.isNotEmpty() && nowMillis - recent.first() >= WINDOW_MILLIS) recent.removeFirst()
        return when {
            dayCount >= perDay -> Decision.Denied(nowMillis + WINDOW_MILLIS, daily = true)
            recent.size >= perMinute -> Decision.Denied(recent.first() + WINDOW_MILLIS, daily = false)
            else -> {
                recent.addLast(nowMillis)
                dayCount++
                Decision.Allowed
            }
        }
    }

    companion object {
        const val DEFAULT_PER_MINUTE = 4
        const val DEFAULT_PER_DAY = 60
        private const val WINDOW_MILLIS = 60_000L
    }
}
