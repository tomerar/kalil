package app.kalil.core.reminders

import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import kotlin.math.abs

/** One food entry as the learner sees it; [normalMode] = the entry's day was in Normal life mode. */
data class MealSample(
    val slot: MealSlot,
    val loggedAt: Long,
    val offsetMinutes: Int,
    val createdAt: Long,
    val copiedFromId: String? = null,
    val deleted: Boolean = false,
    val normalMode: Boolean = true,
)

/** "You usually eat lunch at 14:00 — move it?": [suggested] = [current] shifted to start at [usualMin]. */
data class MoveSuggestion(
    val slot: MealSlot,
    val usualMin: Int,
    val current: MealWindow,
    val suggested: MealWindow,
    val samples: Int,
)

/**
 * Learns his real meal times (G14, US-L9, FR-L12): the median local wall time (from the stored offset) of the first
 * entry per logical day and slot over the last 14 days. Only live entries he logged while eating count: not copies,
 * not planned entries (`loggedAt > createdAt`, B8), not ones logged more than 30 min later, only Normal-mode days.
 */
object MealTimeLearner {
    const val MIN_SAMPLES = 7
    const val LOOKBACK_DAYS = 14L
    const val SHIFT_MIN = 45
    const val MAX_LOG_DELAY_MIN = 30L
    const val ASK_AGAIN_DAYS = 14L
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24 * 60 * MINUTE_MS
    private const val DAY_MIN = 24 * 60
    private const val HALF_DAY_MIN = DAY_MIN / 2

    /** Does this entry teach anything at [now]? */
    fun learns(s: MealSample, now: Long): Boolean {
        val live = !s.deleted && s.copiedFromId == null && s.normalMode
        val whileEating = s.createdAt - s.loggedAt in 0..MAX_LOG_DELAY_MIN * MINUTE_MS // planned: loggedAt > createdAt
        val recent = s.loggedAt in now - LOOKBACK_DAYS * DAY_MS..now
        return live && whileEating && recent
    }

    /** Median minute of day for [window]'s slot, or null with fewer than [MIN_SAMPLES] days. */
    fun usualMinute(samples: List<MealSample>, window: MealWindow, now: Long): Int? =
        medianDelta(samples, window, now)?.let { Math.floorMod(window.startMin + it.first, DAY_MIN) }

    /** Windows whose usual time is ≥ [SHIFT_MIN] from their start, skipping slots he said "no" to lately. */
    fun suggestions(
        samples: List<MealSample>,
        windows: List<MealWindow>,
        now: Long,
        declinedAt: Map<MealSlot, Long> = emptyMap(),
    ): List<MoveSuggestion> = windows.mapNotNull { w ->
        val declined = declinedAt[w.slot]?.let { now - it < ASK_AGAIN_DAYS * DAY_MS } ?: false
        val (delta, count) = medianDelta(samples, w, now)?.takeIf { !declined } ?: return@mapNotNull null
        if (abs(delta) < SHIFT_MIN) return@mapNotNull null
        val start = Math.floorMod(w.startMin + delta, DAY_MIN)
        val end = Math.floorMod(w.endMin + delta, DAY_MIN)
        MoveSuggestion(w.slot, start, w, MealWindow(w.slot, start, end), count)
    }

    /**
     * Median shift from the window start in minutes (−720…720, so meals around midnight stay close) and the sample
     * count; an even count averages the middle two.
     */
    private fun medianDelta(samples: List<MealSample>, w: MealWindow, now: Long): Pair<Int, Int>? {
        val deltas = samples.asSequence()
            .filter { it.slot == w.slot && learns(it, now) }
            .groupBy { LogicalDay.of(it.loggedAt, it.offsetMinutes) }
            .values.map { day -> day.minBy { it.loggedAt } }
            .map { delta(LogicalDay.minuteOfDay(it.loggedAt, it.offsetMinutes) - w.startMin) }
            .sorted()
        if (deltas.size < MIN_SAMPLES) return null
        val mid = deltas.size / 2
        val median = if (deltas.size % 2 == 1) deltas[mid] else Math.floorDiv(deltas[mid - 1] + deltas[mid], 2)
        return median to deltas.size
    }

    private fun delta(d: Int) = Math.floorMod(d + HALF_DAY_MIN, DAY_MIN) - HALF_DAY_MIN
}
