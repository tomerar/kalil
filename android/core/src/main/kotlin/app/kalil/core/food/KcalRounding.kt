package app.kalil.core.food

import kotlin.math.roundToInt

/**
 * Review 2 RR3 (BUG-102): a shown kcal (or grams) as a whole number, half up like the meal tray (BUG-075). A damaged
 * row's value that is not finite — NaN (+∞ plus −∞ add up to it; SQLite keeps infinities) or ±∞ itself — reads 0:
 * `roundToInt()` throws on NaN and the screen showing it would crash. A finite value beyond Int clamps to
 * `Int.MIN_VALUE..Int.MAX_VALUE` (`roundToInt`'s own rule).
 */
fun Double.roundKcal(): Int = if (isFinite()) roundToInt() else 0

/** [Double.roundKcal] for a Float (Claude's progress rows). */
fun Float.roundKcal(): Int = toDouble().roundKcal()
