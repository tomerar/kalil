@file:Suppress("MagicNumber") // sample data for previews and screenshots

package app.kalil.ui.add

import app.kalil.core.food.bank.BankFood
import app.kalil.core.food.bank.BankPortion
import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.food.BankFoods
import app.kalil.food.FoodAmount

/** 006: sample Add food states for previews and screenshot tests, in the language shown ([hebrew]). */
object AddFoodSamples {
    private fun mine(id: String, he: String, en: String, kcal: Double, hebrew: Boolean, fav: Boolean = false) =
        LibraryFoodEntity(
            id,
            0,
            0,
            null,
            if (hebrew) he else en,
            kcalPerServing = kcal,
            proteinG = 0.0,
            carbsG = 0.0,
            fatG = 0.0,
            favorite = fav,
            basis = "per100g",
            servingGrams = 100.0,
        )

    private fun bank(id: String, he: String, en: String, kcal: Double, portion: BankPortion) = BankFood(
        id,
        he,
        en,
        group = "fruit-veg",
        meals = listOf("breakfast", "snack"),
        kcal = kcal,
        proteinG = 0.0,
        carbsG = 0.0,
        fatG = 0.0,
        portions = listOf(portion),
        source = "moh:1",
        sourceDate = "2022-10-26",
    )

    /** 006 T506: Today's usual-now chips for lunch (two of his foods' names, one basic). */
    fun todayChips(hebrew: Boolean): app.kalil.ui.today.UsualChipsUi = app.kalil.ui.today.UsualChipsUi(
        app.kalil.core.model.MealSlot.LUNCH,
        listOf(
            app.kalil.ui.today.UsualChip(
                "m1",
                if (hebrew) "אורז לבן מבושל" else "Cooked white rice",
                234,
                app.kalil.food.UsualFood.Basic(apple),
            ),
            app.kalil.ui.today.UsualChip(
                "m2",
                if (hebrew) "חזה עוף צלוי" else "Roasted chicken breast",
                248,
                app.kalil.food.UsualFood.Basic(apple),
            ),
            app.kalil.ui.today.UsualChip(apple.link, apple.name(hebrew), 76, app.kalil.food.UsualFood.Basic(apple)),
        ),
    )

    private val apple = bank("apple", "תפוח", "Apple", 52.0, BankPortion("יחידה בינונית", "medium", 147.0))
    private val orange = bank("orange", "תפוז", "Orange", 47.0, BankPortion("יחידה בינונית", "medium", 186.0))
    private val potato =
        bank("potato-baked", "תפוח אדמה אפוי", "Baked potato", 93.0, BankPortion("יחידה בינונית", "medium", 173.0))

    private fun portion(hebrew: Boolean) = if (hebrew) "יחידה בינונית" else "medium"

    /** Lunch: usual now (two of his, two basics), a favorite and a recent. */
    fun hub(hebrew: Boolean): AddFoodUiState {
        val rice = mine("m1", "אורז לבן מבושל", "Cooked white rice", 130.0, hebrew)
        val chicken = mine("m2", "חזה עוף צלוי", "Roasted chicken breast", 165.0, hebrew)
        val cottage = mine("m3", "קוטג׳ 5%", "Cottage cheese 5%", 95.0, hebrew, fav = true)
        val bread = mine("m4", "לחם מחיטה מלאה", "Whole wheat bread", 250.0, hebrew)
        val usual = listOf(
            FoodPick.Library(rice),
            FoodPick.Library(chicken),
            FoodPick.Bank(apple, BankFoods.transient(apple, hebrew)),
            FoodPick.Bank(orange, BankFoods.transient(orange, hebrew)),
        )
        return AddFoodUiState(
            repeat = app.kalil.food.RepeatYesterday(
                app.kalil.core.model.MealSlot.LUNCH,
                "2026-11-30",
                listOf("y1", "y2"),
                3,
                482.0,
            ),
            usual = usual,
            favorites = listOf(cottage),
            recents = listOf(bread),
            amounts = mapOf(
                "m1" to PickAmount(FoodAmount.Grams(180.0), 234.0),
                "m2" to PickAmount(FoodAmount.Grams(150.0), 248.0),
                "m3" to PickAmount(FoodAmount.Grams(100.0), 95.0),
                "m4" to PickAmount(FoodAmount.Portion(if (hebrew) "פרוסה" else "slice", 2.0), 150.0),
                apple.link to PickAmount(FoodAmount.Portion(portion(hebrew), 1.0), 76.0),
                orange.link to PickAmount(FoodAmount.Portion(portion(hebrew), 1.0), 87.0),
            ),
        )
    }

    /** "תפ" typed: his promoted apple under "שלך", basics under "בסיסי", and "עוד". */
    fun search(hebrew: Boolean): AddFoodUiState {
        val his = BankFoods.transient(apple, hebrew).copy(useCount = 3)
        val basics = listOf(orange, potato).map { FoodPick.Bank(it, BankFoods.transient(it, hebrew)) }
        return AddFoodUiState(
            query = if (hebrew) "תפ" else "ap",
            results = listOf(his),
            bank = basics,
            moreBank = 3,
            amounts = mapOf(
                his.id to PickAmount(FoodAmount.Portion(portion(hebrew), 1.0), 76.0),
                orange.link to PickAmount(FoodAmount.Portion(portion(hebrew), 1.0), 87.0),
                potato.link to PickAmount(FoodAmount.Portion(portion(hebrew), 1.0), 161.0),
            ),
        )
    }
}
