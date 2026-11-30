package app.kalil.core.food.bank

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 006 T500 (A-16, A-17, A-18): the bank as `:core` reads it. */
class BankCsvTest {
    @Test
    fun `T500 the real bank parses - every food has he and en names and portions, per 100 g`() {
        val foods = BankFixture.foods
        assertThat(foods.size).isAtLeast(200)
        foods.forEach { f ->
            assertThat(f.nameHe).isNotEmpty()
            assertThat(f.nameEn).isNotEmpty()
            assertThat(f.portions).isNotEmpty()
            f.portions.forEach {
                assertThat(it.nameHe).isNotEmpty()
                assertThat(it.nameEn).isNotEmpty()
                assertThat(it.grams).isGreaterThan(0.0)
            }
            assertThat(f.sourceDate).matches("\\d{4}-\\d{2}(-\\d{2})?")
        }
    }

    @Test
    fun `T500 apple - 52 kcal per 100 g, a medium apple is 147 g, Israeli source, snack rank 1`() {
        val apple = BankFixture.byId("apple")
        assertThat(apple.nameHe).isEqualTo("תפוח")
        assertThat(apple.kcal).isEqualTo(52.0)
        assertThat(apple.portions.first()).isEqualTo(BankPortion("יחידה בינונית", "medium", 147.0))
        assertThat(apple.source).isEqualTo("moh:63101000")
        assertThat(apple.link).isEqualTo("bank:apple")
        assertThat(apple.coldRank(MealSlot.SNACK)).isEqualTo(1)
        assertThat(apple.fits(MealSlot.LUNCH)).isFalse()
    }

    @Test
    fun `T500 every meal has a cold-start order, each rank once (A-18)`() {
        listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACK).forEach { slot ->
            val ranks = BankFixture.foods.mapNotNull { it.coldRank(slot) }
            assertThat(ranks).containsNoDuplicates()
            assertThat(ranks.size).isAtLeast(6)
            assertThat(ranks).contains(1)
        }
    }

    @Test
    fun `T500 the JSON asset shape decodes to the same food as the CSV`() {
        val json = """[{"id":"apple","he":"תפוח","en":"Apple","al":["תפוחים","apples"],"g":"fruit-veg",""" +
            """"m":["breakfast","snack"],"k":52,"p":0.3,"c":11.4,"f":0.2,"pt":[{"he":"יחידה בינונית","en":"medium",""" +
            """"g":147},{"he":"יחידה קטנה","en":"small","g":120},{"he":"יחידה גדולה","en":"large","g":186}],""" +
            """"src":"moh:63101000","d":"2021-10-06","cr":{"snack":1}}]"""
        val decoded = FoodBankAsset.decode(json).single()
        val csv = BankFixture.byId("apple")
        assertThat(decoded.copy(aliases = csv.aliases)).isEqualTo(csv)
    }

    @Test
    fun `T511 a byte-order mark at the start is dropped like buildSrc does - the first header is id`() {
        val rows = BankCsv.parse("\uFEFFid,name_he\r\napple,תפוח\r\n")
        assertThat(rows.first()).containsExactly("id", "name_he").inOrder()
        val withBom = "\uFEFF" + BankFixture.file.readText().removePrefix("\uFEFF")
        assertThat(BankCsv.foods(withBom).first().id).isEqualTo(BankFixture.foods.first().id)
    }

    @Test
    fun `T500 RFC 4180 - quoted commas and doubled quotes`() {
        assertThat(BankCsv.parse("a,b\r\n\"x, y\",\"q \"\"z\"\"\"\n"))
            .isEqualTo(listOf(listOf("a", "b"), listOf("x, y", "q \"z\"")))
    }
}
