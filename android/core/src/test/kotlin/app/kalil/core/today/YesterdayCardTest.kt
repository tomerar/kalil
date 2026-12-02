package app.kalil.core.today

import app.kalil.core.day.DayKind
import app.kalil.core.day.DayReading
import app.kalil.core.day.DayStateKind
import app.kalil.core.day.PendingPhoto
import app.kalil.core.habits.FastState
import app.kalil.core.habits.WindowSpec
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T546 (FR-E50, FR-E52): the yesterday card is Today's hero in the morning. */
class YesterdayCardTest {
    private val breakfast = WindowSpec(MealSlot.BREAKFAST, 480, 570)
    private val lunch = WindowSpec(MealSlot.LUNCH, 750, 840)
    private val photo = PendingPhoto("e1", MealSlot.LUNCH, 1L, photoMissing = false)

    private fun reading(open: List<MealSlot> = listOf(MealSlot.DINNER), photos: Int = 0, state: DayStateKind? = null) =
        DayReading(DayKind.OPEN, state, open, emptySet(), List(photos) { photo })

    @Test
    fun `F44_G3 08_30 with yesterday's dinner open - the hero asks to finish yesterday, before meal actions`() {
        val card = TodayRules.yesterdayCard(reading(), nowMin = 8 * 60 + 30, dismissed = false)
        assertThat(card).isEqualTo(NextAction.Yesterday(listOf(MealSlot.DINNER), 0))
        val action = TodayRules.nextAction(
            listOf(breakfast, lunch),
            emptySet(),
            nowMin = 510,
            anyEntryToday = false,
            yesterday = card,
        )
        assertThat(action).isEqualTo(card)
        // Photos only: still the card, with the count.
        assertThat(TodayRules.yesterdayCard(reading(emptyList(), photos = 2), 600, false))
            .isEqualTo(NextAction.Yesterday(emptyList(), 2))
    }

    @Test
    fun `a fast event comes first, SuggestLifeMode wins over it`() {
        val card = NextAction.Yesterday(listOf(MealSlot.DINNER), 0)
        val fast = TodayRules.nextAction(
            listOf(breakfast),
            emptySet(),
            510,
            anyEntryToday = true,
            sources = NextSources(fast = FastState.Eating(closesInMin = 10)),
            yesterday = card,
        )
        assertThat(fast).isInstanceOf(NextAction.FastClosesSoon::class.java)
        val quiet = TodayRules.nextAction(
            listOf(breakfast),
            emptySet(),
            510,
            false,
            suggestLifeMode = true,
            yesterday = card,
        )
        assertThat(quiet).isEqualTo(NextAction.SuggestLifeMode)
    }

    @Test
    fun `F44_B1 F44_B2 12_01 no card, 11_59 shown - a state, dismissed or nothing open, no card`() {
        assertThat(TodayRules.yesterdayCard(reading(), 12 * 60 + 1, false)).isNull()
        assertThat(TodayRules.yesterdayCard(reading(), 12 * 60 - 1, false)).isNotNull()
        assertThat(TodayRules.yesterdayCard(reading(), 3 * 60, false)).isNull() // before the day start
        assertThat(TodayRules.yesterdayCard(reading(state = DayStateKind.PARTIAL), 600, false)).isNull()
        assertThat(TodayRules.yesterdayCard(reading(), 600, dismissed = true)).isNull()
        assertThat(TodayRules.yesterdayCard(reading(emptyList()), 600, false)).isNull()
        assertThat(TodayRules.yesterdayCard(null, 600, false)).isNull()
    }
}
