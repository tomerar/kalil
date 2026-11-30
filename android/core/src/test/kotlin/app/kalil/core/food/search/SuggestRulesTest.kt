package app.kalil.core.food.search

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T527 (FR-M19, A-12): one suggestion source — the craving sheet and the meal notification. */
class SuggestRulesTest {
    private fun c(id: String, kcal: Double) = SuggestRules.Candidate(id, kcal)

    @Test
    fun `F39_M1 the craving sheet shows his usual snacks that fit what is left, by their usual amount`() {
        // a recipe whose pot is 2000 kcal and whose usual share is 300 kcal fits 400 left
        val usual = listOf(c("soup", 300.0), c("cake", 450.0), c("apple", 76.0))
        val favorites = listOf(c("fav-bar", 200.0))
        assertThat(SuggestRules.craving(usual, favorites, left = 400)).containsExactly("soup", "apple").inOrder()
    }

    @Test
    fun `F39_M1 with no usual snack that fits - the favorites that fit, smallest first`() {
        val usual = listOf(c("cake", 450.0))
        val favorites = listOf(c("big", 380.0), c("bar", 200.0), c("huge", 900.0))
        assertThat(SuggestRules.craving(usual, favorites, left = 400)).containsExactly("bar", "big").inOrder()
    }

    @Test
    fun `at most three, nothing when nothing fits`() {
        val usual = (1..6).map { c("u$it", 10.0 * it) }
        assertThat(SuggestRules.craving(usual, emptyList(), left = 1000)).hasSize(SuggestRules.CRAVING_SHOWN)
        assertThat(SuggestRules.craving(listOf(c("x", 500.0)), listOf(c("y", 600.0)), left = 100)).isEmpty()
    }

    @Test
    fun `F39_M2 the notification logs the top usual food of the slot, else the 1_5_0 favorite`() {
        assertThat(SuggestRules.notification(usualTop = "toast", favorite = "fav")).isEqualTo("toast")
        assertThat(SuggestRules.notification(usualTop = null, favorite = "fav")).isEqualTo("fav")
        assertThat(SuggestRules.notification(usualTop = null, favorite = null)).isNull()
    }
}
