package app.kalil.core.food

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T414a/b/c/e (G13, G14, L7, L11): the drink cups and the drinks diary rules. */
class DrinkCupsTest {
    private val min = 60_000L

    @Test
    fun `T414a G14 no saved cups gives the defaults water 250, water 500, coffee 200, tea 250`() {
        val cups = DrinkCups.sanitize(null)
        assertThat(cups.map { it.drink to it.ml })
            .containsExactly("water" to 250, "water" to 500, "coffee" to 200, "tea" to 250).inOrder()
        assertThat(cups.map { it.order }).containsExactly(0, 1, 2, 3).inOrder()
        assertThat(DrinkCups.sanitize(emptyList())).isEqualTo(cups)
    }

    @Test
    fun `T414a L11 his cups are cleaned - unknown drink is other, sizes clamped, at most six, order kept`() {
        val raw = listOf(
            Cup("b", "  Mug  ", "COFFEE", 300, order = 5),
            Cup("a", "Bottle", "kombucha", 9000, order = 1),
            Cup("a", "Dup id", "water", 100, order = 2),
            Cup("c", "x".repeat(40), "tea", 0, order = 3),
        ) + (1..6).map { Cup("n$it", "", "water", 200, order = 10 + it) }
        val cups = DrinkCups.sanitize(raw)
        assertThat(cups).hasSize(DrinkCups.MAX_CUPS)
        assertThat(cups[0]).isEqualTo(Cup("a", "Bottle", "other", DrinkCups.MAX_ML, order = 0))
        assertThat(cups[1].ml).isEqualTo(DrinkCups.MIN_ML)
        assertThat(cups[1].name).hasLength(DrinkCups.MAX_NAME)
        assertThat(cups[2]).isEqualTo(Cup("b", "Mug", "coffee", 300, order = 2))
        assertThat(cups.map { it.id }.toSet()).hasSize(cups.size)
    }

    @Test
    fun `T414a a hidden cup stays saved but is not shown`() {
        val cups = DrinkCups.DEFAULTS.map { if (it.ml == 500) it.copy(hidden = true) else it }
        assertThat(DrinkCups.visible(cups).map { it.ml }).containsExactly(250, 200, 250).inOrder()
        assertThat(DrinkCups.sanitize(cups)).hasSize(4)
    }

    @Test
    fun `T414a reordering moves one cup and renumbers`() {
        val moved = DrinkCups.move(DrinkCups.DEFAULTS, DrinkCups.DEFAULTS[2].id, -1)
        assertThat(moved.map { it.drink to it.ml })
            .containsExactly("water" to 250, "coffee" to 200, "water" to 500, "tea" to 250).inOrder()
        assertThat(moved.map { it.order }).containsExactly(0, 1, 2, 3).inOrder()
        assertThat(DrinkCups.move(DrinkCups.DEFAULTS, DrinkCups.DEFAULTS[0].id, -1)).isEqualTo(DrinkCups.DEFAULTS)
    }

    @Test
    fun `F26_G1 T414a + last repeats the newest drink, else his first cup`() {
        val logs = listOf(DrinkLogRef("tea", 250, 10 * min), DrinkLogRef("coffee_milk", 180, 20 * min))
        assertThat(DrinkCups.last(logs, DrinkCups.DEFAULTS)).isEqualTo(DrinkLogRef("coffee_milk", 180, 20 * min))
        assertThat(DrinkCups.last(emptyList(), DrinkCups.DEFAULTS)!!.let { it.drink to it.ml })
            .isEqualTo("water" to 250)
        assertThat(DrinkCups.last(emptyList(), DrinkCups.DEFAULTS.map { it.copy(hidden = true) })!!.ml)
            .isEqualTo(DrinkCatalog.DEFAULTS.getValue("water").defaultMl)
    }

    @Test
    fun `T414e the two usual cups are his most used, ties by his order`() {
        val logs = List(3) { DrinkLogRef("coffee", 200, it * min) } + DrinkLogRef("water", 500, 9 * min) +
            DrinkLogRef("water", 500, 10 * min) + DrinkLogRef("juice", 250, 11 * min)
        assertThat(DrinkCups.usual(DrinkCups.DEFAULTS, logs).map { it.drink to it.ml })
            .containsExactly("coffee" to 200, "water" to 500).inOrder()
        assertThat(DrinkCups.usual(DrinkCups.DEFAULTS, emptyList()).map { it.drink to it.ml })
            .containsExactly("water" to 250, "water" to 500).inOrder()
        val hidden = DrinkCups.DEFAULTS.map { if (it.drink == "coffee") it.copy(hidden = true) else it }
        assertThat(DrinkCups.usual(hidden, logs).map { it.drink to it.ml })
            .containsExactly("water" to 500, "water" to 250).inOrder()
    }

    @Test
    fun `T414b L11 the same drink within a few minutes is a possible duplicate, another drink or later is not`() {
        val logs = listOf(DrinkLogRef("coffee", 200, 100 * min))
        assertThat(DrinkCups.isPossibleDuplicate(logs, "coffee", 102 * min)).isTrue()
        assertThat(DrinkCups.isPossibleDuplicate(logs, "COFFEE", 100 * min - DrinkCups.DUPLICATE_WINDOW_MS)).isTrue()
        assertThat(DrinkCups.isPossibleDuplicate(logs, "tea", 101 * min)).isFalse()
        assertThat(DrinkCups.isPossibleDuplicate(logs, "coffee", 100 * min + DrinkCups.DUPLICATE_WINDOW_MS + 1))
            .isFalse()
    }

    @Test
    fun `T414c DR-31 the 7-day sparkline is oldest first and a day without drinks is 0`() {
        val day = LocalDate.parse("2026-11-07")
        val week = DrinkCups.week(mapOf(day to 1500, day.minusDays(2) to 2000, day.minusDays(9) to 999), day)
        assertThat(week).containsExactly(0, 0, 0, 0, 2000, 0, 1500).inOrder()
    }
}
