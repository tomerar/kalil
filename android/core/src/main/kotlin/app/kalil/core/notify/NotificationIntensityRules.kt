package app.kalil.core.notify

import app.kalil.core.model.NotificationIntensity
import kotlin.math.ceil

/**
 * DR-02 (FR-086): Calm / Normal / Intense scale how often reminders come. Intense (the default) uses the owner's
 * own settings; Normal keeps two thirds of the prompts, Calm one third.
 */
object NotificationIntensityRules {
    const val DEFAULT_CLAUDE_LIMIT = 6
    const val MAX_CLAUDE_LIMIT = 10
    private const val NORMAL_SHARE = 2 / 3.0
    private const val CALM_SHARE = 1 / 3.0

    private fun share(intensity: NotificationIntensity): Double = when (intensity) {
        NotificationIntensity.INTENSE -> 1.0
        NotificationIntensity.NORMAL -> NORMAL_SHARE
        NotificationIntensity.CALM -> CALM_SHARE
    }

    /** Fewer prompts = a longer interval (90 min → 135 Normal, 270 Calm). 0 or less (off) stays as is. */
    fun waterIntervalMin(baseMin: Int, intensity: NotificationIntensity): Int =
        if (baseMin <= 0) baseMin else Math.round(baseMin / share(intensity)).toInt()

    /** Micro-workout prompts per day (FR-054); at least one while they are on. */
    fun microWorkoutsPerDay(count: Int, intensity: NotificationIntensity): Int =
        if (count <= 0) 0 else scaled(count, intensity)

    /** Claude notifications per rolling hour (FR-083), the owner's 1–10 scaled; at least one. */
    fun claudeHourlyLimit(limit: Int, intensity: NotificationIntensity): Int =
        scaled(limit.coerceIn(1, MAX_CLAUDE_LIMIT), intensity)

    private fun scaled(count: Int, intensity: NotificationIntensity): Int =
        ceil(count * share(intensity)).toInt().coerceAtLeast(1)
}
