package app.kalil.core.food

import java.time.LocalDate

/**
 * One cup on the Drinks card (G14, backup `settings.cups`): his usual size of one drink. A blank [name] shows the
 * drink's own name (in the app's language).
 */
data class Cup(
    val id: String,
    val name: String,
    val drink: String,
    val ml: Int,
    val order: Int = 0,
    val hidden: Boolean = false,
)

/** One logged drink as the cup rules see it: its code, size and moment (epoch millis). */
data class DrinkLogRef(val drink: String, val ml: Int, val at: Long)

/**
 * The drinks diary rules (T414a–e, G13, G14, US-L7): his cups (cleaned, ordered, at most six), "+ אחרון" (+ last),
 * the two usual cups for the notification and widget, the possible-duplicate check and the 7-day sparkline.
 */
object DrinkCups {
    const val MAX_CUPS = 6
    const val MIN_ML = 1
    const val MAX_ML = 2000
    const val MAX_NAME = 24
    const val USUAL_COUNT = 2

    /** How far back "his most used cups" look (G14 uses the same 14 days for meal times). */
    const val USUAL_DAYS = 14L

    /** T414b: the same drink again within this window asks "log again?" instead of silently doubling. */
    const val DUPLICATE_WINDOW_MS = 3 * 60_000L
    private const val WEEK = 7

    /** G14 defaults: water 250, water 500, coffee 200, tea 250. */
    val DEFAULTS: List<Cup> = listOf(
        Cup("water_250", "", DrinkCatalog.WATER, 250, 0),
        Cup("water_500", "", DrinkCatalog.WATER, 500, 1),
        Cup("coffee_200", "", "coffee", 200, 2),
        Cup("tea_250", "", "tea", 250, 3),
    )

    /**
     * Saved cups as the app uses them: none → the defaults; ordered by `order` and renumbered 0…n; unknown drink →
     * other; size clamped to 1…2000 ml; name trimmed to 24 characters; one cup per id; at most six.
     */
    fun sanitize(cups: List<Cup>?): List<Cup> {
        if (cups.isNullOrEmpty()) return DEFAULTS
        return cups.sortedBy { it.order }.distinctBy { it.id }.take(MAX_CUPS).mapIndexed { i, c ->
            c.copy(
                name = c.name.trim().take(MAX_NAME),
                drink = DrinkCatalog.code(c.drink),
                ml = c.ml.coerceIn(MIN_ML, MAX_ML),
                order = i,
            )
        }
    }

    /** The cups shown on the card, in his order. */
    fun visible(cups: List<Cup>?): List<Cup> = sanitize(cups).filterNot { it.hidden }

    /** Moves cup [id] by [delta] places (−1 = earlier); out of range = unchanged. */
    fun move(cups: List<Cup>, id: String, delta: Int): List<Cup> {
        val list = sanitize(cups).toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in list.indices) return list
        list.add(to, list.removeAt(from))
        return list.mapIndexed { i, c -> c.copy(order = i) }
    }

    /** "+ אחרון": the newest drink he logged; none yet → his first shown cup (or a glass of water). */
    fun last(recent: List<DrinkLogRef>, cups: List<Cup>?): DrinkLogRef? = recent.maxByOrNull { it.at }
        ?: visible(cups).firstOrNull()?.let { DrinkLogRef(it.drink, it.ml, 0) }
        ?: DrinkLogRef(DrinkCatalog.WATER, DrinkCatalog.DEFAULTS.getValue(DrinkCatalog.WATER).defaultMl, 0)

    /** T414e: his two most-used shown cups (same drink and size in [recent]); ties keep his order. */
    fun usual(cups: List<Cup>?, recent: List<DrinkLogRef>, count: Int = USUAL_COUNT): List<Cup> {
        val uses = recent.groupingBy { DrinkCatalog.code(it.drink) to it.ml }.eachCount()
        return visible(cups).sortedWith(compareByDescending<Cup> { uses[it.drink to it.ml] ?: 0 }.thenBy { it.order })
            .take(count)
    }

    /**
     * CR2-04 (G15): while fasting, the first of [cups] that keeps the fast — its kcal at most [fastBreakKcal]
     * ([app.kalil.core.habits.FastLog.breaks]); null = none does (the caller offers a glass of water).
     */
    fun keepsFast(cups: List<Cup>, catalog: DrinkCatalog, fastBreakKcal: Int): Cup? = cups.firstOrNull { cup ->
        val kcal = Math.round(catalog.nutrients(cup.drink, cup.ml.toDouble()).kcal).toInt()
        !app.kalil.core.habits.FastLog.breaks(kcal, fastBreakKcal)
    }

    /** T414b: the same drink type was logged within [DUPLICATE_WINDOW_MS] of [at]. */
    fun isPossibleDuplicate(recent: List<DrinkLogRef>, drink: String, at: Long): Boolean {
        val code = DrinkCatalog.code(drink)
        return recent.any { DrinkCatalog.code(it.drink) == code && kotlin.math.abs(it.at - at) <= DUPLICATE_WINDOW_MS }
    }

    /** DR-31: the 7 days ending on [lastDay], oldest first; a day without drinks is 0. */
    fun week(totals: Map<LocalDate, Int>, lastDay: LocalDate): List<Int> =
        (WEEK - 1 downTo 0).map { totals[lastDay.minusDays(it.toLong())] ?: 0 }
}
