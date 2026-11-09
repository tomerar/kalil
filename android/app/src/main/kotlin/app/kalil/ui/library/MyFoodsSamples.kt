package app.kalil.ui.library

import app.kalil.core.model.FoodOrigin
import app.kalil.data.entity.LibraryFoodEntity

/** Sample My foods for previews and screenshot tests (English test data; labels come from resources). */
object MyFoodsSamples {
    private fun food(
        id: String,
        name: String,
        kcal: Double,
        block: LibraryFoodEntity.() -> LibraryFoodEntity = { this },
    ) =
        LibraryFoodEntity(id, 0, 0, null, name, kcalPerServing = kcal, proteinG = 0.0, carbsG = 0.0, fatG = 0.0).block()

    val foods: List<LibraryFoodEntity> = listOf(
        food("1", "Cottage cheese 5%", 95.0) {
            copy(basis = "per100g", servingGrams = 100.0, favorite = true, origin = FoodOrigin.OWNER)
        },
        food("2", "Whole-wheat bread", 250.0) {
            copy(basis = "per100g", servingGrams = 100.0, servingsJson = """[{"name":"Slice","grams":30.0}]""")
        },
        food("3", "Protein bar", 200.0) { copy(basis = "perServing", servingGrams = 40.0, origin = FoodOrigin.OWNER) },
        food("4", "Shakshuka + bread", 490.0) { copy(isMeal = true, favorite = true, origin = FoodOrigin.OWNER) },
        food("5", "Lentil soup", 2100.0) {
            copy(isMeal = true, totalGrams = 2000.0, servingGrams = 2000.0, origin = FoodOrigin.OWNER)
        },
    )

    val recipeForm = MyFoodEditUiState(
        form = MyFoodForm(
            kind = MyFoodKind.RECIPE,
            name = "Lentil soup",
            parts = listOf(
                PartForm("Lentils", "500", "1750", "125", "300", "5"),
                PartForm("Onion", "200", "80", "2", "18", "0"),
                PartForm("Olive oil", "30", "270", "0", "0", "30"),
            ),
            cookedGrams = "2000",
        ),
        total = app.kalil.core.food.Nutrients(2100.0, 127.0, 318.0, 35.0),
        totalPer100 = app.kalil.core.food.Nutrients(105.0, 6.35, 15.9, 1.75),
    )

    val foodForm = MyFoodEditUiState(
        form = MyFoodForm(
            name = "Whole-wheat bread",
            kcal = "250",
            protein = "9",
            carbs = "47",
            fat = "3",
            portions = listOf(PortionForm("Slice", "30")),
        ),
    )

    val labelForm = MyFoodEditUiState(form = MyFoodForm(barcode = "7290000066318"))
}
