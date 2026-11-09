package app.kalil.core.food

/** kcal and macros for some amount of food. */
data class Nutrients(val kcal: Double, val proteinG: Double, val carbsG: Double, val fatG: Double) {
    operator fun times(f: Double) = Nutrients(kcal * f, proteinG * f, carbsG * f, fatG * f)

    operator fun plus(o: Nutrients) = Nutrients(kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG, fatG + o.fatG)

    companion object {
        val ZERO = Nutrients(0.0, 0.0, 0.0, 0.0)

        fun of(item: NutritionItem) = Nutrients(item.kcal, item.proteinG, item.carbsG, item.fatG)
    }
}

/** `library_food.basis` (G23): values per 100 g, or per one serving of `servingGrams`. Legacy null = per serving. */
enum class FoodBasis(val stored: String) {
    PER_100G("per100g"),
    PER_SERVING("perServing"),
    ;

    companion object {
        fun fromStored(s: String?): FoodBasis = entries.firstOrNull { it.stored == s } ?: PER_SERVING
    }
}

/** A named portion (`servingsJson` `[{"name","grams"}]`), e.g. "Slice" = 30 g. */
data class NamedPortion(val name: String, val grams: Double)

/** Result of [FoodDefinition.check]: a [drop] reason or [badPortions] block saving; [macroMismatch] only warns. */
data class FoodCheck(val drop: DropReason?, val badPortions: List<NamedPortion>, val macroMismatch: Boolean) {
    val ok: Boolean get() = drop == null && badPortions.isEmpty()
}

/**
 * A My food (T411, G23, US-L5/L6) — the pure part of `library_food`. [values] are per 100 g ([FoodBasis.PER_100G],
 * [servingGrams] = 100), per one serving of [servingGrams] ([FoodBasis.PER_SERVING]; grams may be unknown), or —
 * for a recipe ([totalGrams] != null) — for the whole cooked recipe, where a share = grams / [totalGrams].
 * Every logged amount is built on [PortionMath.scale].
 */
data class FoodDefinition(
    val name: String,
    val basis: FoodBasis,
    val servingGrams: Double?,
    val values: Nutrients,
    val portions: List<NamedPortion> = emptyList(),
    val totalGrams: Double? = null,
) {
    val isRecipe: Boolean get() = totalGrams != null

    /** How many grams [values] describe; null when a per-serving food has no weight. */
    val referenceGrams: Double?
        get() = when {
            totalGrams != null -> totalGrams
            basis == FoodBasis.PER_100G -> HUNDRED
            else -> servingGrams
        }?.takeIf { it > 0.0 && it.isFinite() }

    /** One serving's grams (null = unknown weight). */
    private val oneServingGrams: Double?
        get() = if (basis == FoodBasis.PER_100G && totalGrams == null) HUNDRED else servingGrams

    /** Values per 100 g, or null when the weight is unknown. */
    fun per100g(): Nutrients? = perGrams(HUNDRED)

    /** Values for [grams] g, or null when the weight is unknown or [grams] isn't a positive number. */
    fun perGrams(grams: Double): Nutrients? = forGrams(grams)?.let(Nutrients::of)

    /** The same food with values per [newBasis]; null when the weight is unknown. Portions stay. */
    fun withBasis(newBasis: FoodBasis, servingGrams: Double? = this.servingGrams): FoodDefinition? {
        val grams = if (newBasis == FoodBasis.PER_100G) HUNDRED else servingGrams ?: return null
        val v = perGrams(grams) ?: return null
        return copy(basis = newBasis, servingGrams = grams, values = v, totalGrams = null)
    }

    /** An item for [grams] g (a recipe share by grams too). */
    fun forGrams(grams: Double): NutritionItem? {
        val ref = referenceGrams ?: return null
        if (!positive(grams)) return null
        return PortionMath.scale(reference(ref), grams)
    }

    /** An item for [count] servings; weightless servings scale the values with no grams. */
    fun forServings(count: Double): NutritionItem? {
        if (!positive(count)) return null
        val g = oneServingGrams
        if (g != null && referenceGrams != null) return forGrams(g * count)
        if (isRecipe) return null
        val v = values * count
        return NutritionItem(name, null, v.kcal, v.proteinG, v.carbsG, v.fatG, null)
    }

    /** The named portion matching [name] (trimmed, case-insensitive). */
    fun portion(name: String): NamedPortion? = portions.firstOrNull { key(it.name) == key(name) }

    /** An item for [count] × the named portion [name]; null for an unknown portion. */
    fun forPortion(name: String, count: Double): NutritionItem? {
        val p = portion(name) ?: return null
        if (!positive(count)) return null
        return forGrams(p.grams * count)
    }

    /** A recipe: [fraction] of the pot (¼ = 0.25). Any other food: [fraction] servings. */
    fun forShare(fraction: Double): NutritionItem? {
        val total = totalGrams ?: return forServings(fraction)
        return if (positive(fraction)) forGrams(total * fraction) else null
    }

    /**
     * Ranges from [NutritionValidator] on the reference amount (a recipe per 100 g, so a big pot is fine), the
     * serving weight, the energy density (≤ [MAX_KCAL_PER_100G]) and the named portions (blank, duplicate, weight).
     */
    fun check(): FoodCheck {
        val probe = if (isRecipe) forGrams(HUNDRED) ?: reference(HUNDRED) else reference(referenceGrams)
        val dropped = (NutritionValidator.validate(listOf(probe), notFood = false) as? ValidationResult.Items)
            ?.dropped?.firstOrNull()?.reason
        val drop = dropped ?: weightProblem()
        val seen = mutableSetOf<String>()
        val bad = portions.filter { p ->
            val dup = !seen.add(key(p.name))
            p.name.isBlank() || dup || !positive(p.grams) || p.grams > NutritionValidator.MAX_GRAMS_PER_ITEM
        }
        val mismatch = NutritionValidator.macroMismatch(values.kcal, values.proteinG, values.carbsG, values.fatG)
        return FoodCheck(drop, bad, mismatch)
    }

    private fun weightProblem(): DropReason? {
        val gramsBad = listOfNotNull(servingGrams, totalGrams).any { !positive(it) }
        if (gramsBad) return DropReason.GRAMS_OUT_OF_RANGE
        val density = per100g()?.kcal ?: return null
        return if (density > MAX_KCAL_PER_100G) DropReason.KCAL_OUT_OF_RANGE else null
    }

    private fun reference(grams: Double?) =
        NutritionItem(name, grams, values.kcal, values.proteinG, values.carbsG, values.fatG, null)

    companion object {
        /** Pure fat ≈ 900 kcal per 100 g — no food is denser. */
        const val MAX_KCAL_PER_100G = 900.0
        private const val HUNDRED = 100.0

        /** A recipe from its ingredients and the total cooked weight (G23); null without both. */
        fun recipe(name: String, ingredients: List<NutritionItem>, totalCookedGrams: Double): FoodDefinition? {
            if (ingredients.isEmpty() || !positive(totalCookedGrams)) return null
            val sum = ingredients.fold(Nutrients.ZERO) { acc, i -> acc + Nutrients.of(i) }
            return FoodDefinition(name, FoodBasis.PER_SERVING, totalCookedGrams, sum, totalGrams = totalCookedGrams)
        }

        private fun positive(x: Double) = x.isFinite() && x > 0.0

        private fun key(name: String) = name.trim().lowercase()
    }
}
