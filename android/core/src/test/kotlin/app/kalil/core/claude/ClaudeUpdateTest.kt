package app.kalil.core.claude

import app.kalil.core.food.DrinkLogRef
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/** T420b (G9, G10, D-59, B19, G13): the pure rules behind update-by-ref, duplicates and the drink link. */
class ClaudeUpdateTest {
    private val skill = File("../../skills/kalil-meal/SKILL.md").readText()
    private val blocks = Regex("```kalil\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
        .findAll(skill).map { it.groupValues[1] }.toList()

    /** The SKILL.md example with its `ex-` ref swapped for a real one (examples are ignored, D-59). */
    private fun real(block: String, ref: String = "apples-k7q2xz") =
        ClaudeMealParser.parse("```kalil\n${block.replace(Regex("\"ex-[a-z]+-\\d+\""), "\"$ref\"")}```")
            as ClaudeMealParse.Meal

    private val apples get() = blocks.first { "ex-apples-000001" in it && "\"qty\":4" in it }
    private val correction get() = blocks.first { "ex-apples-000001" in it && "\"qty\":2" in it }

    @Test
    fun `T420b B19 names are normalised - trim, lowercase, collapse whitespace, strip niqqud and punctuation`() {
        assertThat(ClaudeUpdate.normalise("  תַּפּוּחַ   Pink-Lady! ")).isEqualTo("תפוח pinklady")
        assertThat(ClaudeUpdate.normalise("קוטג׳ 5%")).isEqualTo("קוטג 5")
        assertThat(ClaudeUpdate.normalise("Latte")).isEqualTo(ClaudeUpdate.normalise("latte."))
    }

    @Test
    fun `T420b B19 Jaccard on normalised name sets`() {
        assertThat(ClaudeUpdate.jaccard(listOf("שקשוקה", "לחם"), listOf("שַׁקְשׁוּקָה", "לחם"))).isEqualTo(1.0)
        assertThat(ClaudeUpdate.jaccard(listOf("שקשוקה", "לחם"), listOf("שקשוקה"))).isEqualTo(0.5)
        assertThat(ClaudeUpdate.jaccard(listOf("חומוס", "פיתה", "טחינה"), listOf("סלט"))).isEqualTo(0.0)
        assertThat(ClaudeUpdate.jaccard(emptyList(), emptyList())).isEqualTo(0.0)
    }

    @Test
    fun `T420b G10 D-59 default - replace only when names overlap and he did not edit it since import`() {
        val before = listOf("תפוח Pink Lady")
        assertThat(ClaudeUpdate.default(before, before, editedAfterImport = false))
            .isEqualTo(ClaudeUpdate.Action.REPLACE)
        assertThat(ClaudeUpdate.default(before, before, editedAfterImport = true))
            .isEqualTo(ClaudeUpdate.Action.KEEP_MINE)
        assertThat(ClaudeUpdate.default(before, listOf("פאד תאי"), editedAfterImport = false))
            .isEqualTo(ClaudeUpdate.Action.ADD_NEW)
        // Exactly 0.5 is enough (G10: Jaccard ≥ 0.5).
        assertThat(ClaudeUpdate.default(listOf("a", "b"), listOf("a"), editedAfterImport = false))
            .isEqualTo(ClaudeUpdate.Action.REPLACE)
    }

    @Test
    fun `T420b G10 the SKILL_md correction pair - same ref, different fingerprint, replace by default`() {
        val first = real(apples)
        val fixed = real(correction)
        assertThat(first.ref).isEqualTo("apples-k7q2xz")
        assertThat(fixed.ref).isEqualTo(first.ref)
        assertThat(fixed.fingerprint).isNotEqualTo(first.fingerprint)
        val names = { m: ClaudeMealParse.Meal -> m.items.map { it.item.name } }
        assertThat(ClaudeUpdate.default(names(first), names(fixed), editedAfterImport = false))
            .isEqualTo(ClaudeUpdate.Action.REPLACE)
    }

    @Test
    fun `T420b G9 the fingerprint ignores the ref - the same meal under a new ref is a possible duplicate`() {
        val a = real(apples, "apples-k7q2xz")
        val b = real(apples, "apples-zz9911")
        assertThat(b.ref).isNotEqualTo(a.ref)
        assertThat(b.fingerprint).isEqualTo(a.fingerprint)
        // A 1.3 block (no ref at all) keeps the fingerprint it had: the legacy set still matches (B13).
        val legacy = ClaudeMealParser.parse("```kalil\n${apples.replace(",\"ref\":\"ex-apples-000001\"", "")}```")
            as ClaudeMealParse.Meal
        assertThat(legacy.fingerprint).isEqualTo(a.fingerprint)
    }

    @Test
    fun `T420b G10 edited after import is updatedAt later than importedAt`() {
        assertThat(ClaudeUpdate.editedAfterImport(updatedAt = 10, importedAt = 10)).isFalse()
        assertThat(ClaudeUpdate.editedAfterImport(updatedAt = 11, importedAt = 10)).isTrue()
        assertThat(ClaudeUpdate.editedAfterImport(updatedAt = 11, importedAt = null)).isTrue()
    }

    @Test
    fun `T420b G13 a hand-logged drink of the same type within 30 min is offered for linking`() {
        val at = 1_000_000_000L
        val min = 60_000L
        val recent = listOf(
            "w1" to DrinkLogRef("coffee_milk", 250, at - 29 * min),
            "w2" to DrinkLogRef("tea", 250, at - 5 * min),
            "w3" to DrinkLogRef("coffee_milk", 250, at - 31 * min),
        )
        assertThat(ClaudeUpdate.linkableDrink(recent, "coffee_milk", at)).isEqualTo("w1")
        assertThat(ClaudeUpdate.linkableDrink(recent, "juice", at)).isNull()
        // The nearest one wins; later (he logged it after eating) counts too.
        val two = recent + ("w4" to DrinkLogRef("coffee_milk", 300, at + 2 * min))
        assertThat(ClaudeUpdate.linkableDrink(two, "coffee_milk", at)).isEqualTo("w4")
    }

    @Test
    fun `T420b G13 a linked drink keeps its ml in step with the item's amount`() {
        // A drinks-diary item counts in ml: the amount is the volume.
        assertThat(ClaudeUpdate.scaledMl(250.0, 250.0, null, "ml", 400.0, null)).isEqualTo(400.0)
        // A Claude latte (1 cup = 450 ml) doubled to 2 cups.
        assertThat(ClaudeUpdate.scaledMl(450.0, 1.0, null, "cup", 2.0, null)).isEqualTo(900.0)
        // By weight when there is no count.
        assertThat(ClaudeUpdate.scaledMl(300.0, null, 300.0, null, null, 150.0)).isEqualTo(150.0)
        // No amount to compare (typed kcal only): the volume is kept — a corrected kcal is not a smaller drink.
        assertThat(ClaudeUpdate.scaledMl(300.0, null, null, null, null, null)).isEqualTo(300.0)
        assertThat(ClaudeUpdate.scaledMl(null, 1.0, null, "cup", 2.0, null)).isNull()
    }
}
