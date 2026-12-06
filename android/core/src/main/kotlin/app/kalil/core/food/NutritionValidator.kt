package app.kalil.core.food

import kotlin.math.abs

/** One food item as proposed by Claude (or an old ≤ 1.2 analysis), before the owner confirms it. */
data class NutritionItem(
    val name: String,
    val grams: Double?,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val confidence: Double?,
)

enum class ItemFlag { MACRO_MISMATCH, LOW_CONFIDENCE }

enum class DropReason {
    NOT_A_NUMBER,
    KCAL_OUT_OF_RANGE,
    GRAMS_OUT_OF_RANGE,
    NEGATIVE_VALUE,
    INVALID_CONFIDENCE,
    BLANK_NAME,

    /** 010 FR-L53: protein, carbs or fat above [NutritionValidator.MAX_MACRO_G] in one item. */
    MACRO_OUT_OF_RANGE,
}

data class ValidatedItem(val item: NutritionItem, val flags: Set<ItemFlag>)

data class DroppedItem(val item: NutritionItem, val reason: DropReason)

sealed interface ValidationResult {
    /** "No food detected" (notFood == true or no items at all). */
    data object NoFood : ValidationResult

    /** Kept items (possibly flagged for review) + dropped items to show as a warning. */
    data class Items(val items: List<ValidatedItem>, val dropped: List<DroppedItem>) : ValidationResult
}

/**
 * Deterministic sanity checks for Claude meals, Claude proposals and manual items
 * (contracts/claude-meal-share.md › Validation, Constitution II). Never guesses a value.
 */
object NutritionValidator {
    const val MAX_KCAL_PER_ITEM = 2500.0
    const val MAX_GRAMS_PER_ITEM = 2000.0
    const val MAX_MACRO_G = 1000.0
    const val MACRO_TOLERANCE = 0.25
    const val LOW_CONFIDENCE_BELOW = 0.5
    private const val KCAL_PER_G_PROTEIN = 4.0
    private const val KCAL_PER_G_CARBS = 4.0
    private const val KCAL_PER_G_FAT = 9.0

    fun validate(items: List<NutritionItem>, notFood: Boolean): ValidationResult {
        if (notFood || items.isEmpty()) return ValidationResult.NoFood
        val kept = mutableListOf<ValidatedItem>()
        val dropped = mutableListOf<DroppedItem>()
        for (item in items) {
            val reason = dropReason(item)
            if (reason != null) dropped += DroppedItem(item, reason) else kept += ValidatedItem(item, flags(item))
        }
        return ValidationResult.Items(kept, dropped)
    }

    /** kcal implied by macros: 4P + 4C + 9F. */
    fun macroKcal(proteinG: Double, carbsG: Double, fatG: Double): Double =
        KCAL_PER_G_PROTEIN * proteinG + KCAL_PER_G_CARBS * carbsG + KCAL_PER_G_FAT * fatG

    private fun dropReason(i: NutritionItem): DropReason? = when {
        i.name.isBlank() -> DropReason.BLANK_NAME
        listOfNotNull(i.kcal, i.proteinG, i.carbsG, i.fatG, i.grams, i.confidence).any { !it.isFinite() } ->
            DropReason.NOT_A_NUMBER
        else -> rangeReason(i)
    }

    /** The finite-number checks, in the contract's order (split out of [dropReason] for readability). */
    private fun rangeReason(i: NutritionItem): DropReason? = when {
        i.proteinG < 0 || i.carbsG < 0 || i.fatG < 0 -> DropReason.NEGATIVE_VALUE
        i.kcal < 0 || i.kcal > MAX_KCAL_PER_ITEM -> DropReason.KCAL_OUT_OF_RANGE
        maxOf(i.proteinG, i.carbsG, i.fatG) > MAX_MACRO_G -> DropReason.MACRO_OUT_OF_RANGE
        i.grams != null && (i.grams < 0 || i.grams > MAX_GRAMS_PER_ITEM) -> DropReason.GRAMS_OUT_OF_RANGE
        i.confidence != null && i.confidence !in 0.0..1.0 -> DropReason.INVALID_CONFIDENCE
        else -> null
    }

    /** 010 FR-L53 (F1-24): one logged item above the per-item caps — its kcal, or any one macro. */
    fun overItemCap(kcal: Double, proteinG: Double, carbsG: Double, fatG: Double): Boolean =
        kcal > MAX_KCAL_PER_ITEM || maxOf(proteinG, carbsG, fatG) > MAX_MACRO_G

    /**
     * kcal and macros disagree by more than 25 % (contract: keep, but flag). Only checked when some
     * macro is given — a kcal-only manual item is fine.
     */
    fun macroMismatch(kcal: Double, proteinG: Double, carbsG: Double, fatG: Double): Boolean =
        proteinG + carbsG + fatG > 0 && abs(kcal - macroKcal(proteinG, carbsG, fatG)) > MACRO_TOLERANCE * kcal

    private fun flags(i: NutritionItem): Set<ItemFlag> = buildSet {
        // DR-24: only when macros are given (P+C+F > 0) — a 2-kcal black coffee is never "mismatched".
        if (i.proteinG + i.carbsG + i.fatG > 0 &&
            abs(i.kcal - macroKcal(i.proteinG, i.carbsG, i.fatG)) > MACRO_TOLERANCE * i.kcal
        ) {
            add(ItemFlag.MACRO_MISMATCH)
        }
        if (i.confidence != null && i.confidence < LOW_CONFIDENCE_BELOW) add(ItemFlag.LOW_CONFIDENCE)
    }
}

/**
 * AI item confidence as the owner sees it (002 US-D4 #3): high = no badge; medium = "check portion";
 * low = "please edit".
 */
enum class Confidence {
    HIGH,
    MEDIUM,
    LOW,
    ;

    companion object {
        const val MEDIUM_BELOW = 0.8

        fun of(confidence: Double?): Confidence = when {
            confidence == null || confidence >= MEDIUM_BELOW -> HIGH
            confidence >= NutritionValidator.LOW_CONFIDENCE_BELOW -> MEDIUM
            else -> LOW
        }
    }
}
