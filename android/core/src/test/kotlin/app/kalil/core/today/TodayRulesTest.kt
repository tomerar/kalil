package app.kalil.core.today

import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class TodayRulesTest {
    private val lunch = WindowSpec(MealSlot.LUNCH, 750, 840) // 12:30–14:00
    private val dinner = WindowSpec(MealSlot.DINNER, 1140, 1230) // 19:00–20:30
    private val breakfast = WindowSpec(MealSlot.BREAKFAST, 480, 570)

    @Test
    fun `energy balance - remaining, over target is a positive overage not a negative remaining`() {
        val under = TodayRules.energy(targetKcal = 1950, eatenKcal = 1130)
        assertThat(under.remainingKcal).isEqualTo(820)
        assertThat(under.overKcal).isEqualTo(0)
        assertThat(under.progress).isWithin(1e-6f).of(1130f / 1950f)
        val over = TodayRules.energy(targetKcal = 1950, eatenKcal = 2100)
        assertThat(over.remainingKcal).isEqualTo(0)
        assertThat(over.overKcal).isEqualTo(150)
        assertThat(over.progress).isGreaterThan(1f)
    }

    @Test
    fun `slot state - logged, missed only after the window ends, upcoming otherwise`() {
        assertThat(TodayRules.slotState(lunch, nowMin = 900, hasEntries = true)).isEqualTo(SlotState.LOGGED)
        assertThat(TodayRules.slotState(lunch, nowMin = 841, hasEntries = false)).isEqualTo(SlotState.MISSED)
        assertThat(TodayRules.slotState(lunch, nowMin = 800, hasEntries = false)).isEqualTo(SlotState.NOW)
        assertThat(TodayRules.slotState(lunch, nowMin = 600, hasEntries = false)).isEqualTo(SlotState.UPCOMING)
    }

    @Test
    fun `next action - empty day asks for the first meal`() {
        val a = TodayRules.nextAction(
            listOf(breakfast, lunch, dinner),
            loggedSlots = emptySet(),
            nowMin = 420,
            anyEntryToday = false,
        )
        assertThat(a).isEqualTo(NextAction.SnapFirstMeal)
    }

    @Test
    fun `next action - after 2 quiet days an empty day offers a life mode first, a logged day never`() {
        val all = listOf(breakfast, lunch, dinner)
        assertThat(TodayRules.nextAction(all, emptySet(), 420, anyEntryToday = false, suggestLifeMode = true))
            .isEqualTo(NextAction.SuggestLifeMode)
        assertThat(
            TodayRules.nextAction(all, setOf(MealSlot.BREAKFAST), 420, anyEntryToday = true, suggestLifeMode = true),
        )
            .isNotEqualTo(NextAction.SuggestLifeMode)
    }

    @Test
    fun `next action - a current window without food comes first`() {
        val a = TodayRules.nextAction(
            listOf(breakfast, lunch, dinner),
            setOf(MealSlot.BREAKFAST),
            nowMin = 780,
            anyEntryToday = true,
        )
        assertThat(a).isEqualTo(NextAction.SnapMeal(MealSlot.LUNCH))
    }

    @Test
    fun `next action - otherwise the most recent missed window, gently`() {
        val a = TodayRules.nextAction(
            listOf(breakfast, lunch, dinner),
            setOf(MealSlot.BREAKFAST),
            nowMin = 900,
            anyEntryToday = true,
        )
        assertThat(a).isEqualTo(NextAction.LogMissed(MealSlot.LUNCH))
    }

    @Test
    fun `next action - all good means none`() {
        val a = TodayRules.nextAction(
            listOf(breakfast, lunch),
            setOf(MealSlot.BREAKFAST, MealSlot.LUNCH),
            nowMin = 900,
            anyEntryToday = true,
        )
        assertThat(a).isEqualTo(NextAction.None)
    }

    @Test
    fun `BUG-078 P5-04 a closed day (D-94) asks for no meal - water and Claude still can`() {
        val all = listOf(breakfast, lunch, dinner)
        // 14:00, lunch window open, nothing logged for lunch: an open day asks for lunch.
        assertThat(TodayRules.nextAction(all, setOf(MealSlot.BREAKFAST), 800, anyEntryToday = true))
            .isEqualTo(NextAction.SnapMeal(MealSlot.LUNCH))
        assertThat(
            TodayRules.nextAction(all, setOf(MealSlot.BREAKFAST), 800, anyEntryToday = true, dayClosed = true),
        ).isEqualTo(NextAction.None)
        assertThat(TodayRules.nextAction(all, setOf(MealSlot.BREAKFAST), 900, anyEntryToday = true, dayClosed = true))
            .isEqualTo(NextAction.None)
        assertThat(TodayRules.nextAction(all, emptySet(), 420, anyEntryToday = false, dayClosed = true))
            .isEqualTo(NextAction.None)
        assertThat(
            TodayRules.nextAction(
                all,
                emptySet(),
                420,
                anyEntryToday = false,
                suggestLifeMode = true,
                dayClosed = true,
            ),
        ).isEqualTo(NextAction.SuggestLifeMode) // F1-62 (R6, D191-10): the suggestion is not a meal ask
        // The kitchen is closed: an eating window closing soon is no news either.
        val eating = NextSources(fast = app.kalil.core.habits.FastState.Eating(closesInMin = 20))
        assertThat(TodayRules.nextAction(all, all.map { it.slot }.toSet(), 800, true, sources = eating))
            .isInstanceOf(NextAction.FastClosesSoon::class.java)
        val logged = all.map { it.slot }.toSet()
        assertThat(TodayRules.nextAction(all, logged, 800, true, sources = eating, dayClosed = true))
            .isEqualTo(NextAction.None)
        // Only food locks (D-94): water behind pace still shows.
        assertThat(
            TodayRules.nextAction(
                all,
                setOf(MealSlot.BREAKFAST),
                900,
                anyEntryToday = true,
                sources = NextSources(0, 2500),
                dayClosed = true,
            ),
        ).isEqualTo(NextAction.DrinkWater(0, 2500))
    }

    @Test
    fun `BUG-096 R6 D191-10 a closed day still suggests a life mode - both fast heads-ups stay hidden`() {
        val all = listOf(breakfast, lunch, dinner)
        val logged = all.map { it.slot }.toSet()
        // A fasted, closed day may still suggest a life mode: it asks for no meal.
        assertThat(
            TodayRules.nextAction(
                all,
                emptySet(),
                420,
                anyEntryToday = false,
                suggestLifeMode = true,
                dayClosed = true,
            ),
        ).isEqualTo(NextAction.SuggestLifeMode)
        // Both heads-ups invite eating („זמן טוב למה שתכננת“) — a closed day locks food, so neither shows.
        for (fast in listOf(app.kalil.core.habits.FastState.Eating(20), app.kalil.core.habits.FastState.Open(20))) {
            assertThat(TodayRules.nextAction(all, logged, 800, true, sources = NextSources(fast = fast)))
                .isInstanceOf(NextAction.FastClosesSoon::class.java)
            assertThat(
                TodayRules.nextAction(all, logged, 800, true, sources = NextSources(fast = fast), dayClosed = true),
            )
                .isEqualTo(NextAction.None)
        }
    }

    @Test
    fun `protein progress is capped for display but keeps the number`() {
        assertThat(TodayRules.fraction(85.0, 140)).isWithin(1e-6f).of(85f / 140f)
        assertThat(TodayRules.fraction(200.0, 140)).isEqualTo(1f)
        assertThat(TodayRules.fraction(10.0, 0)).isEqualTo(0f)
    }

    @Test
    fun `next action - in a life mode without meal nags, the card stays calm`() {
        val all = listOf(breakfast, lunch, dinner)
        assertThat(TodayRules.nextAction(all, emptySet(), 420, anyEntryToday = false, mealNudges = false))
            .isEqualTo(NextAction.None)
        assertThat(TodayRules.nextAction(all, setOf(MealSlot.BREAKFAST), 900, anyEntryToday = true, mealNudges = false))
            .isEqualTo(NextAction.None)
    }

    @Test
    fun `003 T319 the craving chip shows in the afternoon and evening, through the night until 04-00`() {
        assertThat(TodayRules.cravingChip(13 * 60 + 59)).isFalse()
        assertThat(TodayRules.cravingChip(14 * 60)).isTrue()
        assertThat(TodayRules.cravingChip(23 * 60 + 30)).isTrue()
        assertThat(TodayRules.cravingChip(1 * 60)).isTrue() // a late night is still "evening"
        assertThat(TodayRules.cravingChip(4 * 60)).isFalse() // the new logical day starts
        assertThat(TodayRules.cravingChip(9 * 60)).isFalse()
    }
}
