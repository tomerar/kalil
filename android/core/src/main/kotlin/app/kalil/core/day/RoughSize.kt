package app.kalil.core.day

import app.kalil.core.food.NutritionValidator
import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

enum class Size { LIGHT, REGULAR, BIG }

/** One entry's counted kcal in a slot on a day; [counted] = NONE/CONFIRMED (a pending photo is not). */
data class SizeSample(
    val day: LocalDate,
    val slot: MealSlot,
    val kcal: Int,
    val source: FoodSource,
    val counted: Boolean,
)

data class SizeChip(val size: Size, val kcal: Int)

/**
 * FR-E30 (D-76): his own light / regular / big for a meal — p25 / p50 / p75 of that slot over the 28 days before the
 * day (n ≥ 5), else the day's target split. Estimates never feed it (FR-E34); Sick/Break days are left out.
 * Rounded to 10, clamped 50…2500, ≥ 10 % steps from regular outward; the clamp wins and an equal chip is dropped
 * (G8-17).
 */
object RoughSize {
    const val WINDOW_DAYS = 28L
    const val MIN_DAYS = 5
    const val MIN_KCAL = 50
    const val MAX_KCAL = NutritionValidator.MAX_KCAL_PER_ITEM.toInt()
    private const val STEP_DOWN = 0.9
    private const val STEP_UP = 1.1
    private const val LIGHT = 0.7
    private const val BIG = 1.4
    private const val P25 = 0.25
    private const val P50 = 0.5
    private const val P75 = 0.75

    private const val SHARE_BREAKFAST = 0.25
    private const val SHARE_LUNCH = 0.35
    private const val SHARE_DINNER = 0.30
    private const val SHARE_SMALL = 0.10
    private const val TEN = 10

    fun share(slot: MealSlot): Double = when (slot) {
        MealSlot.BREAKFAST -> SHARE_BREAKFAST
        MealSlot.LUNCH -> SHARE_LUNCH
        MealSlot.DINNER -> SHARE_DINNER
        MealSlot.SNACK, MealSlot.OTHER -> SHARE_SMALL
    }

    fun sizes(
        slot: MealSlot,
        day: LocalDate,
        history: List<SizeSample>,
        targetKcal: Int,
        paused: Set<LocalDate> = emptySet(),
    ): List<SizeChip> {
        val from = day.minusDays(WINDOW_DAYS)
        val perDay = history
            .filter {
                it.slot == slot &&
                    it.counted &&
                    it.source != FoodSource.ESTIMATE &&
                    it.day >= from &&
                    it.day < day &&
                    it.day !in paused
            }
            .groupBy { it.day }
            .map { (_, s) -> s.sumOf { it.kcal }.toDouble() }
            .sorted()
        val (light, regular, big) = if (perDay.size >= MIN_DAYS) {
            Triple(percentile(perDay, P25), percentile(perDay, P50), percentile(perDay, P75))
        } else {
            val reg = share(slot) * targetKcal
            Triple(reg * LIGHT, reg, reg * BIG)
        }
        val reg = clamp(round10(regular))
        val lo = clamp(minOf(round10(light), floor10(reg * STEP_DOWN)))
        val hi = clamp(maxOf(round10(big), ceil10(reg * STEP_UP)))
        return buildList {
            if (lo < reg) add(SizeChip(Size.LIGHT, lo))
            add(SizeChip(Size.REGULAR, reg))
            if (hi > reg) add(SizeChip(Size.BIG, hi))
        }
    }

    /** Linear interpolation between closest ranks over a sorted list. */
    private fun percentile(sorted: List<Double>, p: Double): Double {
        val pos = (sorted.size - 1) * p
        val i = floor(pos).toInt()
        val j = minOf(i + 1, sorted.lastIndex)
        return sorted[i] + (sorted[j] - sorted[i]) * (pos - i)
    }

    private fun round10(v: Double) = (v / TEN).roundToInt() * TEN

    private fun floor10(v: Double) = floor(v / TEN + EPS).toInt() * TEN

    private fun ceil10(v: Double) = ceil(v / TEN - EPS).toInt() * TEN

    private fun clamp(v: Int) = v.coerceIn(MIN_KCAL, MAX_KCAL)

    private const val EPS = 1e-9
}
