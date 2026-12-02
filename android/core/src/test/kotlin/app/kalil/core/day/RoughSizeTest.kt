package app.kalil.core.day

import app.kalil.core.model.FoodSource
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** T544 (FR-E30, FR-E34, D-76): his own light / regular / big per meal, else the target split. */
class RoughSizeTest {
    private val day = LocalDate.of(2026, 12, 2)

    private fun lunch(daysBefore: Long, kcal: Int, source: FoodSource = FoodSource.MANUAL, counted: Boolean = true) =
        SizeSample(day.minusDays(daysBefore), MealSlot.LUNCH, kcal, source, counted)

    private fun sizes(
        samples: List<SizeSample>,
        slot: MealSlot = MealSlot.LUNCH,
        target: Int = 2000,
        paused: Set<LocalDate> = emptySet(),
    ) = RoughSize.sizes(slot, day, samples, target, paused).associate { it.size to it.kcal }

    @Test
    fun `F43_G1 his p25, p50 and p75 over the 28 days before, at least 5 days`() {
        // 20 lunches: 9 at 520, 2 at 640, 9 at 780 → p25 520, p50 640, p75 780 (linear between closest ranks).
        val samples = (1L..9L).map { lunch(it, 520) } + listOf(lunch(10, 640), lunch(11, 640)) +
            (12L..20L).map { lunch(it, 780) }
        assertThat(sizes(samples)).containsExactly(Size.LIGHT, 520, Size.REGULAR, 640, Size.BIG, 780).inOrder()
    }

    @Test
    fun `F43_G2 fewer than 5 days - the day's target split (dinner 0_30, light 0_7, big 1_4)`() {
        val three = (1L..3L).map { SizeSample(day.minusDays(it), MealSlot.DINNER, 900, FoodSource.MANUAL, true) }
        assertThat(sizes(three, MealSlot.DINNER)).containsExactly(Size.LIGHT, 420, Size.REGULAR, 600, Size.BIG, 840)
    }

    @Test
    fun `n = 4 uses the target, n = 5 uses his history`() {
        val four = (1L..4L).map { lunch(it, 1000) }
        assertThat(sizes(four)[Size.REGULAR]).isEqualTo(700) // 0.35 × 2000
        assertThat(sizes(four + lunch(5, 1000))[Size.REGULAR]).isEqualTo(1000)
    }

    @Test
    fun `F43_B1 an all-equal history keeps 10 percent steps - 450, 500, 550`() {
        assertThat(sizes((1L..10L).map { lunch(it, 500) }))
            .containsExactly(Size.LIGHT, 450, Size.REGULAR, 500, Size.BIG, 550).inOrder()
    }

    @Test
    fun `F43_E1 a 2,400 outlier - every size within 50 to 2,500 and rounded to 10`() {
        val samples = (1L..7L).map { lunch(it, 2400) } + lunch(8, 613)
        val s = sizes(samples)
        assertThat(s.values.all { it in 50..2500 && it % 10 == 0 }).isTrue()
        assertThat(s[Size.BIG]).isEqualTo(2500)
        // G8-17: the clamp wins; an equal size chip is dropped.
        val top = sizes((1L..6L).map { lunch(it, 2600) })
        assertThat(top.keys).containsExactly(Size.LIGHT, Size.REGULAR)
        val tiny = sizes((1L..6L).map { lunch(it, 40) })
        assertThat(tiny.keys).containsExactly(Size.REGULAR, Size.BIG)
        assertThat(tiny[Size.REGULAR]).isEqualTo(50)
    }

    @Test
    fun `F43_E2 E3 estimates, uncounted entries, paused days and days outside 28 are left out`() {
        val real = (1L..5L).map { lunch(it, 600) }
        val noise = listOf(
            lunch(6, 3000, FoodSource.ESTIMATE),
            lunch(7, 3000, counted = false), // a pending photo
            lunch(8, 3000), // a Sick day
            lunch(29, 3000), // too old
            lunch(0, 3000), // the day itself
            SizeSample(day.minusDays(9), MealSlot.DINNER, 3000, FoodSource.MANUAL, true), // another meal
        )
        val s = sizes(real + noise, paused = setOf(day.minusDays(8)))
        assertThat(s).containsExactly(Size.LIGHT, 540, Size.REGULAR, 600, Size.BIG, 660).inOrder()
    }

    @Test
    fun `a day's entries in one slot are summed into that day's meal`() {
        val split = (1L..5L).flatMap { listOf(lunch(it, 300), lunch(it, 300)) }
        assertThat(sizes(split)[Size.REGULAR]).isEqualTo(600)
    }

    @Test
    fun `each slot's share of the target, OTHER like SNACK`() {
        val shares = mapOf(
            MealSlot.BREAKFAST to 500,
            MealSlot.LUNCH to 700,
            MealSlot.DINNER to 600,
            MealSlot.SNACK to 200,
            MealSlot.OTHER to 200,
        )
        shares.forEach { (slot, regular) -> assertThat(sizes(emptyList(), slot)[Size.REGULAR]).isEqualTo(regular) }
        // A target change mid-window: only the day's target is used, and only for the defaults.
        assertThat(sizes(emptyList(), MealSlot.LUNCH, target = 1800)[Size.REGULAR]).isEqualTo(630)
    }
}
