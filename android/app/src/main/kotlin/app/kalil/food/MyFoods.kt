package app.kalil.food

import app.kalil.core.food.FoodBasis
import app.kalil.core.food.FoodDefinition
import app.kalil.core.food.NamedPortion
import app.kalil.core.food.Nutrients
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.bank.BankFood
import app.kalil.core.model.FoodOrigin
import app.kalil.data.entity.LibraryFoodEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How much of a My food to log (US-L5/L6, G23). Every amount is computed by `:core` [FoodDefinition]. */
sealed interface FoodAmount {
    data class Grams(val grams: Double) : FoodAmount

    /** Servings (a per-portion food), or times a saved meal. */
    data class Servings(val count: Double) : FoodAmount

    /** [count] × a named portion ("2 slices"). */
    data class Portion(val name: String, val count: Double) : FoodAmount

    /** A recipe: this part of the pot (¼ = 0.25). */
    data class Share(val fraction: Double) : FoodAmount
}

/** What the My food form saves (T412): a food per 100 g or per portion, with named portions. */
data class MyFoodDraft(
    val definition: FoodDefinition,
    /** null = a new food; otherwise the row to update (its id, use count and history stay). */
    val id: String? = null,
    /** T413: a food created from a package label keeps its barcode, so the next scan finds it. */
    val barcode: String? = null,
    /** null = keep the row's star as it is (a new food: not a favorite). */
    val favorite: Boolean? = null,
)

/** The My foods filter chips (G23). Archived foods show only under [ARCHIVED]. */
enum class MyFoodFilter {
    ALL,
    FAVORITES,
    MINE,
    MEALS,
    RECIPES,
    ARCHIVED,
    ;

    fun matches(f: LibraryFoodEntity): Boolean = when (this) {
        ARCHIVED -> f.archivedAt != null
        ALL -> f.archivedAt == null
        FAVORITES -> f.archivedAt == null && f.favorite
        MINE -> f.archivedAt == null && f.origin == FoodOrigin.OWNER
        MEALS -> f.archivedAt == null && f.isMeal && f.totalGrams == null
        RECIPES -> f.archivedAt == null && f.totalGrams != null
    }
}

@Serializable
private data class StoredPortion(val name: String, val grams: Double)

/** `library_food` ↔ `:core` [FoodDefinition] (G23). Pure: no database access. */
@Suppress("TooManyFunctions") // the row ↔ definition helpers, aliases and the bank link (006) in one place
object MyFoods {
    /** A recipe logged in one tap with no last amount: a quarter of the pot, never the whole pot. */
    const val DEFAULT_RECIPE_SHARE = 0.25
    private const val HUNDRED = 100.0
    private val json = Json { ignoreUnknownKeys = true }

    fun definition(f: LibraryFoodEntity): FoodDefinition = FoodDefinition(
        name = f.name,
        basis = FoodBasis.fromStored(f.basis),
        servingGrams = f.servingGrams,
        values = Nutrients(f.kcalPerServing, f.proteinG, f.carbsG, f.fatG),
        portions = portions(f.servingsJson),
        totalGrams = f.totalGrams,
    )

    fun portions(stored: String?): List<NamedPortion> = stored?.let {
        runCatching { json.decodeFromString<List<StoredPortion>>(it) }.getOrNull()
    }.orEmpty().map { NamedPortion(it.name, it.grams) }

    fun portionsJson(portions: List<NamedPortion>): String? =
        portions.takeIf { it.isNotEmpty() }?.let { list ->
            json.encodeToString(list.map { StoredPortion(it.name.trim(), it.grams) })
        }

    /** The amount for [definition], or null when it can't be computed (unknown portion, no weight, ≤ 0). */
    fun item(definition: FoodDefinition, amount: FoodAmount): NutritionItem? = when (amount) {
        is FoodAmount.Grams -> definition.forGrams(amount.grams)
        is FoodAmount.Servings -> definition.forServings(amount.count)
        is FoodAmount.Portion -> definition.forPortion(amount.name, amount.count)
        is FoodAmount.Share -> definition.forShare(amount.fraction)
    }

    /**
     * The amount the amount step starts with and a one-tap log uses (G23): the last amount (lastQty = servings,
     * lastGrams = grams), else the first named portion, else one serving / 100 g / a quarter of a recipe.
     */
    fun usual(f: LibraryFoodEntity, lastUnit: String? = null): FoodAmount {
        val portions = portions(f.servingsJson)
        // T407: "2 slices" re-logs as 2 slices — the unit comes from the last logged item ([lastUnit]).
        val lastPortion = lastUnit?.let { u -> portions.firstOrNull { it.name == u } }
        return when {
            f.lastQty != null && lastPortion != null -> FoodAmount.Portion(lastPortion.name, f.lastQty)
            f.lastQty != null && f.lastGrams == null -> FoodAmount.Servings(f.lastQty)
            f.lastGrams != null -> FoodAmount.Grams(f.lastGrams)
            f.totalGrams != null -> FoodAmount.Share(DEFAULT_RECIPE_SHARE)
            f.isMeal -> FoodAmount.Servings(1.0)
            portions.isNotEmpty() -> FoodAmount.Portion(portions.first().name, 1.0)
            FoodBasis.fromStored(f.basis) == FoodBasis.PER_100G -> FoodAmount.Grams(HUNDRED)
            else -> FoodAmount.Servings(1.0)
        }
    }

    /**
     * What the row remembers after a log (G23): servings as lastQty; a named portion as its count and its grams (the
     * unit is read back from the logged item, see [usual]); everything else as lastGrams.
     */
    fun remembered(amount: FoodAmount, grams: Double?): Pair<Double?, Double?> = when (amount) {
        is FoodAmount.Servings -> amount.count to null
        is FoodAmount.Portion -> amount.count to grams
        else -> null to grams
    }

    /** T407: the count and unit an amount is logged with ("2 slice", "1.5 serving"); by weight or share = none. */
    fun counted(amount: FoodAmount): Pair<Double, String>? = when (amount) {
        is FoodAmount.Portion -> amount.count to amount.name
        is FoodAmount.Servings -> amount.count to UNIT_SERVING
        is FoodAmount.Grams, is FoodAmount.Share -> null
    }

    /** `aliasesJson` (A-5, A-16): a JSON array of names. */
    fun aliases(stored: String?): List<String> = stored?.let {
        runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
    }.orEmpty()

    fun aliasesJson(names: List<String>): String =
        json.encodeToString(names.map { it.trim() }.filter { it.isNotEmpty() }.distinct())

    /** [stored] with [alias] added (none when blank, already there, or [name] itself). */
    fun withAlias(stored: String, alias: String?, name: String): String {
        val a = alias?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name.trim(), ignoreCase = true) } ?: return stored
        val list = aliases(stored)
        return if (list.any { it.equals(a, ignoreCase = true) }) stored else aliasesJson(list + a)
    }

    /** 006 A-4/A-5: the bank id a promoted row links ("bank:apple" → "apple"); null = not from the bank. */
    fun bankLink(f: LibraryFoodEntity): String? =
        aliases(f.aliasesJson).firstOrNull { it.startsWith(BankFood.LINK_PREFIX) }?.removePrefix(BankFood.LINK_PREFIX)

    /** 006 A-10 / T511: the keys a dismissal of [f] may be stored under — its id and the bank food it links. */
    fun dismissKeys(f: LibraryFoodEntity): List<String> = listOfNotNull(f.id, bankLink(f))

    /** The names search and the screens may show (never the `bank:` link token, A-5). */
    fun visibleAliases(f: LibraryFoodEntity): List<String> =
        aliases(f.aliasesJson).filterNot { it.startsWith(BankFood.LINK_PREFIX) }

    /** The unit code of a serving (food_item.unit, G5). */
    const val UNIT_SERVING = "serving"
}
