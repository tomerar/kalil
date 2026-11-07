package app.kalil.ui.add

import app.kalil.core.food.NutritionItem
import app.kalil.core.model.MealSlot

/** Sample states for previews and screenshot tests. */
object ReviewSamples {
    val proposed = ReviewUiState(
        phase = ReviewPhase.PROPOSED,
        slot = MealSlot.LUNCH,
        items = listOf(
            ReviewItem(
                NutritionItem("Rice", 200.0, 260.0, 5.0, 56.0, 1.0, 0.8),
                lowConfidence = false,
                matchedLibraryId = null,
            ),
            ReviewItem(
                NutritionItem("Chicken thigh", 150.0, 310.0, 38.0, 0.0, 17.0, 0.4),
                lowConfidence = true,
                matchedLibraryId = null,
            ),
        ),
    )
    val waiting = ReviewUiState(phase = ReviewPhase.WAITING, description = "2 eggs and a slice of bread")
}
