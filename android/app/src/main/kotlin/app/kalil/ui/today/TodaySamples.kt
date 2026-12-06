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
        weightTrendKg = 92.6,
        weightTrendWeek = -0.4,
        nextAction = NextAction.SnapMeal(MealSlot.LUNCH),
        greeting = app.kalil.core.today.DayPart.AFTERNOON,
        consistency = app.kalil.day.ConsistencyUi(
            app.kalil.core.day.WeekCount(3, 3, lastWeek = false),
            List(8) { i ->
                app.kalil.core.day.WeekBar(
                    java.time.LocalDate.of(2026, 9, 20).plusWeeks(i.toLong()),
                    listOf(5, 7, 6, 4, 7, 6, 5, 3)[i],
                    if (i == 3) 2 else 0,
                    if (i == 7) 3 else 7,
                    inProgress = i == 7,
                )
            },
        ),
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

    /**
     * 012 T629 (FR-W50, ux §13.5, 011 mockup 4): a 4-item Claude lunch — one row per item under „מ-Claude · 13:06“;
     * breakfast stays one row (a one-item meal reads as on 1.9.1).
     */
    val itemRows = lunchtime.copy(
        meals = lunchtime.meals.map { m ->
            if (m.slot != MealSlot.LUNCH) {
                m
            } else {
                m.copy(
                    state = SlotState.LOGGED,
                    kcal = 610,
                    entries = listOf(
                        EntryUi(
                            "l1",
                            "Hummus + Pita + Salad + Falafel",
                            610,
                            22,
                            70,
                            28,
                            null,
                            EntryBadge.CLAUDE,
                            time = "13:06",
                            itemCount = 4,
                            group = GroupKind.CLAUDE,
                            items = listOf(
                                ItemUi("i1", "Hummus", 180, 8, 14, 10, grams = 100.0),
                                ItemUi("i2", "Pita", 160, 5, 32, 1, qty = 1.0, unit = "piece", grams = 60.0),
                                ItemUi("i3", "Israeli salad", 70, 2, 9, 3, grams = 150.0),
                                ItemUi("i4", "Falafel", 200, 7, 15, 14, qty = 4.0, unit = "piece", grams = 80.0),
                            ),
                        ),
                    ),
                )
            }
        },
    )

    val overTarget = lunchtime.copy(energy = TodayRules.energy(1950, 2100), nextAction = NextAction.None)

    /**
     * FT3-12: tomorrow as he sees it — today's breakfast copied there (planned), nothing drunk yet, every meal still
     * ahead, and "Same as today" under lunch (FT3-02).
     */
    val tomorrow = lunchtime.copy(
        day = "2026-11-08",
        dayOffset = -1,
        energy = TodayRules.energy(1950, 520),
        proteinG = 24,
        logRing = 0f,
        waterRing = 0f,
        waterMl = 0,
        nextAction = NextAction.None,
        meals = listOf(
            MealSectionUi(
                MealSlot.BREAKFAST,
                480,
                570,
                SlotState.UPCOMING,
                520,
                listOf(EntryUi("p1", "Shakshuka + 2 slices bread", 520, 24, 48, 26, null, EntryBadge.PLANNED)),
            ),
            MealSectionUi(MealSlot.LUNCH, 750, 840, SlotState.UPCOMING, 0, emptyList(), yesterdayIds = listOf("e2")),
            MealSectionUi(MealSlot.SNACK, 990, 1050, SlotState.UPCOMING, 0, emptyList()),
            MealSectionUi(MealSlot.DINNER, 1140, 1230, SlotState.UPCOMING, 0, emptyList()),
        ),
    )

    /** DR-28 / DR-B02: lunch logged, water behind pace on the card, an unread Claude note in the spotlight. */
    val claudeNote = lunchtime.copy(
        energy = TodayRules.energy(1950, 1650),
        waterMl = 500,
        waterRing = 0.2f,
        nextAction = NextAction.DrinkWater(500, 2500),
        claudeNote = ClaudeNoteUi("m1", "Protein is on track", "Nice — 85 g by lunch. A yogurt tonight closes it."),
        meals = lunchtime.meals.map {
            if (it.slot != MealSlot.LUNCH) {
                it
            } else {
                it.copy(
                    state = SlotState.LOGGED,
                    kcal = 1130,
                    entries = listOf(EntryUi("e2", "Chicken salad", 1130, 61, 40, 30, null, EntryBadge.NONE)),
                )
            }
        },
    )

    /** T414a–c: the drinks sheet — water, a latte (its calories also in food) and tea; the last 7 days. */
    val drinks = lunchtime.copy(
        waterMl = 1250,
        waterEntries = listOf(
            WaterItem("a", "08:10", 250, minute = 490),
            WaterItem("b", "10:30", 250, "coffee_milk", kcal = 100, minute = 630),
            WaterItem("c", "13:05", 750, minute = 785),
        ),
        lastDrink = app.kalil.core.food.DrinkLogRef("water", 750, 1),
        fluidWeek = listOf(2100, 2600, 1800, 2400, 2500, 1900, 1250),
    )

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
