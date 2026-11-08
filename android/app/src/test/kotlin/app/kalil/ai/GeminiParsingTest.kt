package app.kalil.ai

import app.kalil.core.food.DropReason
import app.kalil.core.food.ItemFlag
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/** T041: contracts/ai-food-analysis.md › Response schema + Validation, using recorded responses. */
class GeminiParsingTest {
    private fun fixture(name: String) = File("src/test/resources/fixtures/gemini/$name").readText()

    @Test
    fun `valid response becomes a proposal with flags, Hebrew names kept`() {
        val r = GeminiProvider.parse(fixture("valid.json")) as FoodAnalysis.Proposal
        assertThat(r.items.map { it.item.name }).containsExactly("שקשוקה", "לחם").inOrder()
        assertThat(r.items[0].nameEn).isEqualTo("shakshuka")
        assertThat(r.items[1].flags).contains(ItemFlag.LOW_CONFIDENCE)
        assertThat(r.items[1].matchedLibraryId).isEqualTo("l1")
        assertThat(r.hiddenFatLikely).isTrue()
        assertThat(r.notes).isEqualTo("Possibly fried in oil")
        assertThat(r.dropped).isEmpty()
    }

    @Test
    fun `F05_B3 malformed JSON is rejected, never guessed at`() {
        assertThat(GeminiProvider.parse(fixture("malformed.json"))).isInstanceOf(FoodAnalysis.Invalid::class.java)
    }

    @Test
    fun `F05_B3 missing required field is rejected`() {
        assertThat(GeminiProvider.parse(fixture("missing-field.json"))).isInstanceOf(FoodAnalysis.Invalid::class.java)
    }

    @Test
    fun `F05_B4 notFood means no food detected`() {
        assertThat(GeminiProvider.parse(fixture("notfood.json"))).isEqualTo(FoodAnalysis.NoFood)
    }

    @Test
    fun `F05_B5 absurd kcal item is dropped with a warning, sane one kept but flagged`() {
        val r = GeminiProvider.parse(fixture("absurd.json")) as FoodAnalysis.Proposal
        assertThat(r.dropped.single().reason).isEqualTo(DropReason.KCAL_OUT_OF_RANGE)
        // 300 kcal "dressing" with macros = 22 kcal → kept but flagged for review.
        assertThat(r.items.single().flags).contains(ItemFlag.MACRO_MISMATCH)
    }

    @Test
    fun `safety-blocked or empty response is invalid`() {
        assertThat(GeminiProvider.parse(fixture("blocked.json"))).isInstanceOf(FoodAnalysis.Invalid::class.java)
        assertThat(GeminiProvider.parse("not even json")).isInstanceOf(FoodAnalysis.Invalid::class.java)
    }
}
