package app.kalil.core.food.search

import app.kalil.core.food.bank.BankFood
import app.kalil.core.logicalday.LogicalDay
import app.kalil.core.model.MealSlot
import kotlin.math.abs
import kotlin.math.pow

/**
 * One food in one logged entry, as "usual now" sees it (006 A-3): [foodId] is his library row — the item's
 * `libraryFoodId`, else the live row `learn()`'s name rule resolves to (items with no row are never passed in).
 */
data class UsualLog(
    val foodId: String,
    val entryId: String,
    val logicalDay: String,
    val slot: MealSlot,
    val loggedAt: Long,
    val tzOffsetMin: Int,
    val createdAt: Long,
    /** A copy / duplicate / "כמו אתמול" (G19): it counts at its source's hour ([sourceLoggedAt]), A-8. */
    val copiedFromId: String? = null,
    val sourceLoggedAt: Long? = null,
    val sourceTzOffsetMin: Int? = null,
    /** Added to an earlier day (it sits at noon of that day): frequency only, A-8. */
    val backfilled: Boolean = false,
)

/** A "usual now" row: one of his foods (with its score), or a bank basic filling an empty place (cold start). */
sealed interface UsualPick {
    data class Food(val foodId: String, val score: Double) : UsualPick

    data class Bank(val food: BankFood) : UsualPick
}

/**
 * 006 T502 (FR-B05, A-3, A-8, A-9, Q-2): what he usually eats around now. Each of his foods logged in the last 60 days
 * scores Σ closeness × recency over its logs — one hit per entry and food (a saved meal is one food):
 * - closeness = max(slot matches ? 0.5 : 0, 1 within 90 min of now → 0 at 180 min), on local wall time from each
 *   entry's own offset (as MealTimeLearner); a copy counts at its source's hour; a planned entry (logged ahead), one
 *   logged more than 30 min after eating, or a back-filled one counts for frequency only (0.5 when the slot matches);
 * - recency = ½^(days ago / 14).
 * Sick/Break days don't count. Shown from 0.25, top [SHOWN], dismissed foods never. With fewer than 7 logging days the
 * empty places are filled with bank basics for the slot in the bank's curated `coldRank` order.
 */
object UsualNow {
    const val SHOWN = 6
    const val MIN_SCORE = 0.25
    const val LOOKBACK_DAYS = 60
    const val COLD_START_DAYS = 7
    private const val NEAR_MIN = 90.0
    private const val FAR_MIN = 180.0
    private const val SLOT_MATCH = 0.5
    private const val HALF_LIFE_DAYS = 14.0
    private const val MAX_LOG_DELAY_MIN = 30L
    private const val PLANNED_GRACE_MS = 60_000L
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 86_400_000L
    private const val DAY_MIN = 24 * 60
    private const val HALF = 0.5

    /** Now, as the score sees it: the moment, the phone's offset, and the slot (the chip he chose, else now's window). */
    data class Now(val at: Long, val offsetMin: Int, val slot: MealSlot)

    /** A-9: max(slot match ? 0.5 : 0, linear 1 at ≤ 90 min → 0 at ≥ 180 min), minutes across midnight. */
    fun closeness(eatenAt: Long, offsetMin: Int, slot: MealSlot, now: Now): Double {
        val a = LogicalDay.minuteOfDay(eatenAt, offsetMin)
        val b = LogicalDay.minuteOfDay(now.at, now.offsetMin)
        val d = abs(a - b).let { minOf(it, DAY_MIN - it) }.toDouble()
        val time = ((FAR_MIN - d) / (FAR_MIN - NEAR_MIN)).coerceIn(0.0, 1.0)
        return maxOf(if (slot == now.slot) SLOT_MATCH else 0.0, time)
    }

    /** ½ per 14 days. */
    fun recency(days: Double): Double = HALF.pow(days.coerceAtLeast(0.0) / HALF_LIFE_DAYS)

    private fun frequencyOnly(l: UsualLog): Boolean {
        if (l.copiedFromId != null) return false // a copy is placed at its source's hour on purpose
        val planned = l.loggedAt > l.createdAt + PLANNED_GRACE_MS
        val later = l.createdAt - l.loggedAt > MAX_LOG_DELAY_MIN * MINUTE_MS
        return l.backfilled || planned || later
    }

    /** Each food's score now (0 never listed). */
    fun scores(logs: List<UsualLog>, now: Now, excludedDays: Set<String> = emptySet()): Map<String, Double> {
        val from = now.at - LOOKBACK_DAYS * DAY_MS
        return logs.asSequence()
            .filter { it.loggedAt in from..now.at && it.logicalDay !in excludedDays }
            .distinctBy { it.entryId to it.foodId }
            .map { l ->
                val close = if (frequencyOnly(l)) {
                    if (l.slot == now.slot) SLOT_MATCH else 0.0
                } else {
                    closeness(l.sourceLoggedAt ?: l.loggedAt, l.sourceTzOffsetMin ?: l.tzOffsetMin, l.slot, now)
                }
                l.foodId to close * recency((now.at - l.loggedAt) / DAY_MS.toDouble())
            }
            .filter { it.second > 0.0 }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, v) -> v.sum() }
    }

    /**
     * The rows to show, best first: his foods scoring ≥ [MIN_SCORE] (never [dismissed]), then — with fewer than
     * [COLD_START_DAYS] logging days — bank basics for the slot ([bankOwned] = bank ids he already has as a row).
     */
    @Suppress("LongParameterList") // the score's inputs, all plain data
    fun pick(
        logs: List<UsualLog>,
        now: Now,
        loggingDays: Int,
        excludedDays: Set<String> = emptySet(),
        dismissed: Set<String> = emptySet(),
        bank: List<BankFood> = emptyList(),
        bankOwned: Set<String> = emptySet(),
        limit: Int = SHOWN,
    ): List<UsualPick> {
        val mine = scores(logs, now, excludedDays)
            .filter { (id, s) -> s >= MIN_SCORE && id !in dismissed }
            .entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { UsualPick.Food(it.key, it.value) }
        if (loggingDays >= COLD_START_DAYS || mine.size >= limit) return mine
        val fill = bank.asSequence()
            .filter { it.coldRank(now.slot) != null && it.id !in dismissed && it.id !in bankOwned }
            .sortedBy { it.coldRank(now.slot) }
            .take(limit - mine.size)
            .map { UsualPick.Bank(it) }
        return mine + fill
    }
}
