package app.kalil.ui.today

import app.kalil.core.model.MealSlot
import app.kalil.core.today.NextAction
import app.kalil.core.today.SlotState
import app.kalil.core.today.TodayRules
import app.kalil.ui.components.EntryBadge

/** Sample states for previews and screenshot tests. */
object TodaySamples {
    val lunchtime = TodayUiState(
        loading = false,
        day = "2026-11-07",
        energy = TodayRules.energy(1950, 1130),
        proteinG = 85,
        proteinTargetG = 140,
        logRing = 0.5f,
        waterRing = 0.5f,
        waterMl = 1250,
        waterGoalMl = 2500,
        weightKg = 92.4,
        nextAction = NextAction.SnapMeal(MealSlot.LUNCH),
        meals = listOf(
            MealSectionUi(
                MealSlot.BREAKFAST,
                480,
                570,
                SlotState.LOGGED,
                520,
                listOf(EntryUi("e1", "Shakshuka + 2 slices bread", 520, 24, 48, 26, null, EntryBadge.AI)),
            ),
            MealSectionUi(MealSlot.LUNCH, 750, 840, SlotState.NOW, 0, emptyList()),
            MealSectionUi(MealSlot.SNACK, 990, 1050, SlotState.UPCOMING, 0, emptyList()),
            MealSectionUi(MealSlot.DINNER, 1140, 1230, SlotState.UPCOMING, 0, emptyList()),
        ),
    )

    val overTarget = lunchtime.copy(energy = TodayRules.energy(1950, 2100), nextAction = NextAction.None)

    val emptyDay = TodayUiState(
        loading = false,
        day = "2026-11-07",
        energy = TodayRules.energy(1950, 0),
        proteinTargetG = 140,
        waterGoalMl = 2500,
        nextAction = NextAction.SnapFirstMeal,
        meals = lunchtime.meals.map { it.copy(state = SlotState.UPCOMING, kcal = 0, entries = emptyList()) },
    )
}
