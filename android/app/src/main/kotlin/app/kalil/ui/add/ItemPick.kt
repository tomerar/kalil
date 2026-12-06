package app.kalil.ui.add

import app.kalil.core.food.FoodBasis
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.food.FoodAmount
import app.kalil.food.MyFoods
import app.kalil.ui.components.ItemSource
import app.kalil.ui.components.typedDecimal
import app.kalil.ui.library.AmountDraft

/**
 * 007 T522 (FR-M02, A-7): a picked food in an item form — its amount choices, the values for an amount from its
 * definition, and the linear rescale once he typed a value (CR-17). Pure (no database).
 */
object ItemPick {
    /** The grams unit of an item's amount chips. */
    const val UNIT_G = "g"

    /** The food's named portions, then one serving (a per-serving food or a meal), then grams when it has a weight. */
    fun units(f: LibraryFoodEntity): List<String> {
        val def = MyFoods.definition(f)
        val serving = (def.basis != FoodBasis.PER_100G || f.isMeal) && f.totalGrams == null
        val weighed = def.referenceGrams != null || def.basis == FoodBasis.PER_100G
        return def.portions.map { it.name } +
            listOfNotNull(MyFoods.UNIT_SERVING.takeIf { serving }, UNIT_G.takeIf { weighed })
    }

    fun amount(qty: Double, unit: String): FoodAmount = when (unit) {
        UNIT_G -> FoodAmount.Grams(qty)
        MyFoods.UNIT_SERVING -> FoodAmount.Servings(qty)
        else -> FoodAmount.Portion(unit, qty)
    }

    /** (qty, unit) of [amount] as the chips show it; a recipe share has none. */
    fun of(amount: FoodAmount): Pair<Double, String>? = when (amount) {
        is FoodAmount.Grams -> amount.grams to UNIT_G
        is FoodAmount.Servings -> amount.count to MyFoods.UNIT_SERVING
        is FoodAmount.Portion -> amount.count to amount.name
        is FoodAmount.Share -> null
    }

    /** [form] filled from [f] at [amount]: name, amount, grams and values; null when the amount can't be computed. */
    fun fill(
        form: ItemForm,
        f: LibraryFoodEntity,
        amount: FoodAmount,
        source: ItemSource,
        pickId: String?,
        bankId: String?,
    ): ItemForm? {
        val (qty, unit) = of(amount) ?: return null
        val item = MyFoods.item(MyFoods.definition(f), amount) ?: return null
        return form.copy(
            name = f.name,
            grams = item.grams?.let(AmountDraft::fmt).orEmpty(),
            kcal = AmountDraft.fmt(item.kcal),
            protein = AmountDraft.fmt(item.proteinG),
            carbs = AmountDraft.fmt(item.carbsG),
            fat = AmountDraft.fmt(item.fatG),
            pickId = pickId,
            bankId = bankId,
            qty = AmountDraft.fmt(qty),
            unit = unit,
            units = units(f),
            source = source,
            typed = false,
        )
    }

    /**
     * A-7: a new amount of a picked food — from its definition while the values are its own; once he typed a value,
     * those values scale linearly with the amount (CR-17). Null = the amount can't be computed (kept as typed).
     */
    fun rescale(form: ItemForm, f: LibraryFoodEntity, qty: Double, unit: String): ItemForm? {
        val def = MyFoods.definition(f)
        val next = MyFoods.item(def, amount(qty, unit)) ?: return null
        if (!form.typed) {
            return fill(form, f, amount(qty, unit), form.source ?: ItemSource.MINE, form.pickId, form.bankId)
                ?.copy(name = form.name)
        }
        val before = form.qty.num()?.let { q -> form.unit?.let { MyFoods.item(def, amount(q, it)) } }
        val k = before?.let { next.kcal / it.kcal }?.takeIf { it.isFinite() && it > 0 } ?: return null

        fun String.times(k: Double) = num()?.let { AmountDraft.fmt(it * k) } ?: this
        return form.copy(
            qty = AmountDraft.fmt(qty),
            unit = unit,
            grams = next.grams?.let(AmountDraft::fmt) ?: form.grams.times(k),
            kcal = form.kcal.times(k),
            protein = form.protein.times(k),
            carbs = form.carbs.times(k),
            fat = form.fat.times(k),
        )
    }

    /**
     * 007 A-18: a swap keeps the amount — [f]'s values for [grams] when it has a weight, else for its usual amount.
     */
    fun swapItem(f: LibraryFoodEntity, grams: Double?): app.kalil.core.food.NutritionItem? {
        val def = MyFoods.definition(f)
        val weighed = def.referenceGrams != null || def.basis == FoodBasis.PER_100G
        val amount = grams?.takeIf { it > 0 && weighed }?.let { FoodAmount.Grams(it) } ?: MyFoods.usual(f)
        return MyFoods.item(def, amount)?.copy(name = f.name)
    }

    private fun String.num(): Double? = typedDecimal(this).takeIf { it.isNotEmpty() }?.toDoubleOrNull()
}
