package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 011 T609 (FR-H31, ux §13.4): the meal tray's line and the "+" ×N marks, from what the flow added. */
class MealTrayTest {
    private val adds = listOf(
        MealTray.Add("bread", "e1"),
        MealTray.Add("apple", "e2"),
        MealTray.Add("bread", "e3"),
    )

    @Test
    fun `the line counts live items and rounds their kcal once`() {
        val live = listOf(MealTray.Item("e1", "Bread", 80.4), MealTray.Item("e2", "Apple", 52.3))
        assertThat(MealTray.summary(live)).isEqualTo(MealTray.Summary(count = 2, kcal = 133))
    }

    @Test
    fun `an empty flow has no line`() {
        assertThat(MealTray.summary(emptyList())).isNull()
    }

    @Test
    fun `a food added twice shows x2, a removed one no longer counts`() {
        assertThat(MealTray.times(adds, live = setOf("e1", "e2", "e3"))).isEqualTo(mapOf("bread" to 2, "apple" to 1))
        assertThat(MealTray.times(adds, live = setOf("e1", "e2"))).isEqualTo(mapOf("bread" to 1, "apple" to 1))
        assertThat(MealTray.times(adds, live = emptySet())).isEmpty()
    }

    @Test
    fun `adds survive a round trip through saved state`() {
        val saved = MealTray.encode(adds)
        assertThat(MealTray.decode(saved)).isEqualTo(adds)
        assertThat(MealTray.decode(null)).isEmpty()
        assertThat(MealTray.decode(arrayListOf("broken"))).isEmpty()
    }
}
