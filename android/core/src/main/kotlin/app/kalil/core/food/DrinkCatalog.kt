package app.kalil.core.food

import app.kalil.core.claude.ClaudeMealParser

/** One drink type: its usual cup, how much of it counts toward the fluid goal, and its values per 100 ml. */
data class DrinkDefaults(val code: String, val defaultMl: Int, val fluidShare: Double, val per100Ml: Nutrients) {
    val kcalPerMl: Double get() = per100Ml.kcal / ML_PER_100
    val isCaloric: Boolean get() = per100Ml.kcal > 0.0

    private companion object {
        const val ML_PER_100 = 100.0
    }
}

/** The owner's change to one drink (DataStore `drinkOverrides`, `PortableSettings.drinkOverrides`); null = keep. */
data class DrinkOverride(val defaultMl: Int? = null, val fluidShare: Double? = null, val per100Ml: Nutrients? = null)

/**
 * Drink types (G12, FR-L10, US-L7): every contract code ([ClaudeMealParser.DRINKS]) counts 100 % toward the fluid
 * goal unless the owner overrides it (capped at 100 %); caloric drinks carry kcal and macros per 100 ml, which a
 * drink logged in the drinks diary turns into a linked food item (G13). Unknown codes read as `other`.
 */
class DrinkCatalog(overrides: Map<String, DrinkOverride> = emptyMap()) {
    private val drinks: Map<String, DrinkDefaults> =
        DEFAULTS.mapValues { (code, d) -> overrides[code]?.let { apply(d, it) } ?: d }

    operator fun get(raw: String?): DrinkDefaults = drinks.getValue(code(raw))

    /** How many ml of [ml] count toward the fluid goal. */
    fun fluidMl(raw: String?, ml: Double): Double = if (valid(ml)) ml * this[raw].fluidShare else 0.0

    /** kcal and macros of [ml] ml (catalog × ml / 100). */
    fun nutrients(raw: String?, ml: Double): Nutrients =
        if (valid(ml)) this[raw].per100Ml * (ml / ML_PER_100) else Nutrients.ZERO

    /** G13: the linked food item for a caloric drink logged in the drinks diary; null when it has no kcal. */
    fun foodItem(raw: String?, ml: Double, name: String): NutritionItem? {
        if (!valid(ml) || !this[raw].isCaloric) return null
        val n = nutrients(raw, ml)
        return NutritionItem(name, null, n.kcal, n.proteinG, n.carbsG, n.fatG, null)
    }

    companion object {
        const val WATER = "water"
        const val OTHER = "other"
        private const val ML_PER_100 = 100.0
        private const val MIN_ML = 1
        private const val MAX_ML = 2000

        private fun d(code: String, ml: Int, kcal: Double = 0.0, p: Double = 0.0, c: Double = 0.0, f: Double = 0.0) =
            code to DrinkDefaults(code, ml, 1.0, Nutrients(kcal, p, c, f))

        /** G12 values per 100 ml; default cups per G14 (water 250, coffee 200, tea 250), cans 330. */
        val DEFAULTS: Map<String, DrinkDefaults> = mapOf(
            d(WATER, 250),
            d("sparkling", 250),
            d("tea", 250),
            d("coffee", 200),
            d("coffee_milk", 250, kcal = 40.0, p = 2.0, c = 3.0, f = 2.0),
            d("milk", 250, kcal = 60.0, p = 3.3, c = 4.8, f = 3.0),
            d("juice", 250, kcal = 45.0, p = 0.5, c = 10.0, f = 0.1),
            d("soda", 330, kcal = 42.0, c = 10.6),
            d("diet_soda", 330),
            d("beer", 330, kcal = 43.0, p = 0.5, c = 3.6),
            d(OTHER, 250),
        )

        /** The stored code: a missing one is water (`water_entry.drink` default), an unknown one is other. */
        fun code(raw: String?): String {
            val c = raw?.trim()?.lowercase() ?: return WATER
            return if (c in DEFAULTS) c else OTHER
        }

        private fun valid(ml: Double) = ml.isFinite() && ml > 0.0

        /** Invalid fields are ignored (the default stays); a share is capped to 0…100 %. */
        private fun apply(d: DrinkDefaults, o: DrinkOverride): DrinkDefaults = d.copy(
            defaultMl = o.defaultMl?.takeIf { it in MIN_ML..MAX_ML } ?: d.defaultMl,
            fluidShare = o.fluidShare?.takeIf { !it.isNaN() }?.coerceIn(0.0, 1.0) ?: d.fluidShare,
            // CR2-01: plain water is always 0 kcal, so a water row linked to a meal is that meal's water, never a food.
            per100Ml = o.per100Ml?.takeIf { d.code != WATER && validPer100(it) } ?: d.per100Ml,
        )

        private fun validPer100(n: Nutrients): Boolean {
            val item = NutritionItem("drink", ML_PER_100, n.kcal, n.proteinG, n.carbsG, n.fatG, null)
            val r = NutritionValidator.validate(listOf(item), notFood = false) as? ValidationResult.Items
            return r != null && r.dropped.isEmpty() && n.kcal <= FoodDefinition.MAX_KCAL_PER_100G
        }
    }
}
