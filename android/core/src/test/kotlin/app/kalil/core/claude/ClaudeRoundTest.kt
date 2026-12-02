package app.kalil.core.claude

import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** 008 T550 (FR-E27, FR-E28, A-3, D-77): the Claude round's refs and text, and a share that holds several blocks. */
class ClaudeRoundTest {
    private fun block(ref: String?, name: String, kcal: Int, slot: String = "lunch") =
        "```kalil\n{\"kalil\":\"meal\",\"v\":1,${ref?.let { "\"ref\":\"$it\"," }.orEmpty()}\"slot\":\"$slot\"," +
            "\"items\":[{\"name\":\"$name\",\"grams\":200,\"kcal\":$kcal,\"proteinG\":10,\"carbsG\":20," +
            "\"fatG\":5,\"confidence\":0.8}]}\n```"

    @Test
    fun `F42_G4 a round ref is photo- and 6 of a-z0-9, fresh each time, never ex-`() {
        val random = Random(7)
        val refs = List(200) { ClaudeRound.ref(random) }
        refs.forEach {
            assertThat(it).matches("photo-[a-z0-9]{6}")
            assertThat(it).doesNotContain("ex-")
            assertThat(ClaudeRound.isRound(it)).isTrue()
        }
        assertThat(refs.toSet().size).isAtLeast(199)
        assertThat(ClaudeRound.isRound("k7q2xz")).isFalse()
        assertThat(ClaudeRound.isRound(null)).isFalse()
    }

    @Test
    fun `F42_G4 the round text - instructions when not set up, one line per photo, then the ask`() {
        val photos = listOf(
            ClaudeRound.Photo("ארוחת צהריים", "13:10", "photo-k7q2xz"),
            ClaudeRound.Photo("ארוחת ערב", "19:40", "photo-a1b2c3"),
        )
        val ask = "ענה בבלוק kalil נפרד לכל תמונה, עם ה-ref שלה"
        assertThat(ClaudeRound.text(null, photos, ask)).isEqualTo(
            "1 · ארוחת צהריים · 13:10 · ref photo-k7q2xz\n2 · ארוחת ערב · 19:40 · ref photo-a1b2c3\n$ask",
        )
        assertThat(ClaudeRound.text("KALIL-INSTRUCTIONS v12345678\nrules", photos, ask))
            .startsWith("KALIL-INSTRUCTIONS v12345678\nrules\n\n1 · ארוחת צהריים")
        assertThat(ClaudeRound.line(2, photos[1])).isEqualTo("2 · ארוחת ערב · 19:40 · ref photo-a1b2c3")
    }

    @Test
    fun `F42_M1 three ref blocks - three photo meals in order, a correction (same ref twice) - the last wins`() {
        val text = listOf(
            block("photo-aaaaaa", "Rice", 300),
            block("photo-bbbbbb", "Soup", 200, "dinner"),
            block("photo-aaaaaa", "Rice and chicken", 520),
            block("photo-cccccc", "Apple", 90, "snack"),
        ).joinToString("\n\nטקסט\n\n")
        val r = ClaudeMealParser.parseAll(text) { ClaudeRound.isRound(it) }
        assertThat(r.photos.map { it.ref }).containsExactly("photo-aaaaaa", "photo-bbbbbb", "photo-cccccc").inOrder()
        assertThat(r.photos.first().items.single().item.name).isEqualTo("Rice and chicken")
        assertThat(r.photos[1].slot).isEqualTo(MealSlot.DINNER)
        assertThat(r.rest).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `F42_M1 blocks with no matching ref keep the 1-6 rule - the last of them is the meal`() {
        val text = listOf(
            block(null, "Toast", 150),
            block("photo-aaaaaa", "Rice", 300),
            block("k7q2xz", "Pasta", 600),
        ).joinToString("\n")
        val r = ClaudeMealParser.parseAll(text) { it == "photo-aaaaaa" }
        assertThat(r.photos.map { it.ref }).containsExactly("photo-aaaaaa")
        assertThat((r.rest as ClaudeMealParse.Meal).items.single().item.name).isEqualTo("Pasta")
    }

    @Test
    fun `F42_B2 a photo ref Kalil doesn't hold (already finished, deleted) imports like 1-6`() {
        val r = ClaudeMealParser.parseAll(block("photo-zzzzzz", "Rice", 300)) { false }
        assertThat(r.photos).isEmpty()
        assertThat((r.rest as ClaudeMealParse.Meal).ref).isEqualTo("photo-zzzzzz")
    }

    @Test
    fun `parseAll of one block equals parse, and the instructions are never a meal`() {
        val one = block(null, "Toast", 150)
        assertThat(ClaudeMealParser.parseAll(one) { true }.rest).isEqualTo(ClaudeMealParser.parse(one))
        val instructions = "KALIL-INSTRUCTIONS v1234abcd\n" + block("photo-aaaaaa", "Rice", 300)
        val r = ClaudeMealParser.parseAll(instructions) { true }
        assertThat(r.photos).isEmpty()
        assertThat(r.rest).isEqualTo(ClaudeMealParse.NoBlock)
        assertThat(ClaudeMealParser.parseAll("no block here") { true }.rest).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `F42_M4 R7 three unfenced photo blocks (fences stripped) - three photos, like the 1-6 parser tolerates`() {
        val bare = listOf(
            block("photo-aaaaaa", "Rice", 300),
            block("photo-bbbbbb", "Soup", 200, "dinner"),
            block("photo-cccccc", "Apple", 90, "snack"),
        ).map { it.removePrefix("```kalil\n").removeSuffix("\n```") }
        val r = ClaudeMealParser.parseAll(bare.joinToString("\n\nטקסט סה\"כ\n\n")) { ClaudeRound.isRound(it) }
        assertThat(r.photos.map { it.ref }).containsExactly("photo-aaaaaa", "photo-bbbbbb", "photo-cccccc").inOrder()
        assertThat(r.rest).isEqualTo(ClaudeMealParse.NoBlock)
        // Mixed: one fenced, two bare — all three; a bare non-photo block is still the 1.6 "rest".
        val other = bare[0].replace("photo-aaaaaa", "k7q2xz")
        val mixed = listOf(block("photo-aaaaaa", "Rice", 300), bare[1], bare[2], other)
        val m = ClaudeMealParser.parseAll(mixed.joinToString("\n")) { ClaudeRound.isRound(it) }
        assertThat(m.photos.map { it.ref }).containsExactly("photo-aaaaaa", "photo-bbbbbb", "photo-cccccc").inOrder()
        assertThat((m.rest as ClaudeMealParse.Meal).ref).isEqualTo("k7q2xz")
    }

    @Test
    fun `a broken photo block is left out, the others still import`() {
        val text = block("photo-aaaaaa", "Rice", 300) + "\n```kalil\n{\"kalil\":\"meal\",\"ref\":\"photo-bbbbbb\",\n```"
        val r = ClaudeMealParser.parseAll(text) { ClaudeRound.isRound(it) }
        assertThat(r.photos.map { it.ref }).containsExactly("photo-aaaaaa")
    }
}
