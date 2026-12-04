package app.kalil.core.claude

import app.kalil.core.food.DropReason
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.ValidationResult
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * T594 (010 FR-L53, K-29, A-27): a shared or pasted text is someone else's input. 100,000 crafted characters (the
 * share and clipboard cap) must parse fast — 1.8.0 rescanned to the end for every unclosed bare `"kalil":"meal"`
 * (quadratic) — and a macro above 1,000 g in one item is impossible, so it is dropped, never saved.
 */
class T594ParserLimitsTest {
    private val real = """
        Lunch.
        ```kalil
        {"kalil":"meal","v":1,"slot":"lunch","items":[{"name":"Rice","grams":150,"kcal":195,"proteinG":4,"carbsG":42,"fatG":0.5,"confidence":0.8}]}
        ```
    """.trimIndent()

    private fun timed(block: () -> Unit): Long {
        repeat(2) { block() } // warm-up (JIT)
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000
    }

    @Test
    fun `A-27 100k of unclosed bare blocks parses in under 200 ms`() {
        val crafted = "{\"kalil\":\"meal\",\"items\":[".repeat(4_000).take(100_000)
        assertThat(timed { ClaudeMealParser.parse(crafted) }).isLessThan(200)
        assertThat(timed { ClaudeMealParser.parseAll(crafted) { false } }).isLessThan(200)
    }

    @Test
    fun `A-27 100k of nested blocks that all close parses in under 200 ms`() {
        val open = "{\"kalil\":\"meal\",\"x\":".repeat(2_500)
        val crafted = open + "1" + "}".repeat(2_500)
        assertThat(crafted.length).isAtMost(100_000)
        assertThat(timed { ClaudeMealParser.parse(crafted) }).isLessThan(200)
        assertThat(timed { ClaudeMealParser.parseAll(crafted) { false } }).isLessThan(200)
    }

    @Test
    fun `a real block after crafted noise still imports`() {
        val noise = "{\"kalil\":\"meal\" ".repeat(3_000)
        val r = ClaudeMealParser.parse(noise + "\n" + real)
        assertThat(r).isInstanceOf(ClaudeMealParse.Meal::class.java)
        assertThat((r as ClaudeMealParse.Meal).items.single().item.name).isEqualTo("Rice")
    }

    @Test
    fun `FR-L53 a macro above 1000 g in one item is dropped`() {
        val huge =
            NutritionItem(
                "Paste",
                grams = 100.0,
                kcal = 400.0,
                proteinG = 5000.0,
                carbsG = 0.0,
                fatG = 0.0,
                confidence = null,
            )
        val ok =
            NutritionItem(
                "Oats",
                grams = 100.0,
                kcal = 389.0,
                proteinG = 17.0,
                carbsG = 66.0,
                fatG = 7.0,
                confidence = null,
            )
        val r = NutritionValidator.validate(listOf(huge, ok), notFood = false) as ValidationResult.Items
        assertThat(r.dropped.map { it.reason }).containsExactly(DropReason.MACRO_OUT_OF_RANGE)
        assertThat(r.items.map { it.item.name }).containsExactly("Oats")
    }
}
