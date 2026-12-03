package app.kalil.core.target

import kotlin.math.roundToInt

/** A target after the safety rule: [atMaintenance] = the floor is at or above maintenance (the kind line shows). */
data class Safe(val targetKcal: Int, val floored: Boolean, val atMaintenance: Boolean)

/**
 * 010 D-91 (Constitution IV 1.3.0, FR-L20, A-7): the ONE precedence rule for every calorie target —
 * `target = min(max(raw, floor), maintenance)`. The floor protects nutrition; the maintenance cap guarantees a target
 * never makes him gain while losing. When `floor >= maintenance` the target is maintenance and the app says so kindly.
 * [maintenanceKcal] null = not known (the floor alone, as before).
 */
object SafeTarget {
    /** New profiles: max(1,200, BMR) rounded to 50, inside the settable range (A-8: a stored floor never changes). */
    const val MIN_DEFAULT_FLOOR = 1200
    const val FLOOR_MIN = 1000
    const val FLOOR_MAX = 3000
    const val FLOOR_STEP = 50

    /** Below this, a second warning (A-7). */
    const val FLOOR_WARN_BELOW = 1200

    fun of(rawKcal: Int, floorKcal: Int, maintenanceKcal: Int?): Safe {
        val floored = maxOf(rawKcal, floorKcal)
        val cap = maintenanceKcal?.takeIf { it > 0 } ?: return Safe(floored, rawKcal < floorKcal, false)
        val target = minOf(floored, cap)
        return Safe(target, rawKcal < floorKcal && target == floorKcal, floorKcal >= cap)
    }

    fun defaultFloor(bmrKcal: Double): Int =
        round50(maxOf(MIN_DEFAULT_FLOOR.toDouble(), bmrKcal)).coerceIn(FLOOR_MIN, FLOOR_MAX)

    /** A floor he sets: inside 1,000–3,000, in steps of 50. */
    fun clampFloor(kcal: Int): Int = round50(kcal.toDouble()).coerceIn(FLOOR_MIN, FLOOR_MAX)

    private fun round50(v: Double): Int = (v / FLOOR_STEP).roundToInt() * FLOOR_STEP
}
