package app.kalil.core.food.search

import app.kalil.core.food.bank.BankFixture
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T522 (FR-M01, A-6): the item name autocomplete — the one search, ≤ 5 rows, his foods first, from 2 letters. */
class FoodSuggestTest {
    private val now = 1_800_000_000_000L
    private val mine = listOf(SearchFood("a1", "תפוח של הבית", useCount = 3, lastUsedAt = now))
    private val search = FoodSearch(mine, BankFixture.foods)

    @Test
    fun `F37_G1 one letter suggests nothing, two letters suggest his food first then the bank`() {
        assertThat(search.suggest("ת", now)).isEmpty()
        val hits = search.suggest("תפ", now)
        assertThat(hits.first()).isEqualTo(FoodSearch.Hit.Mine("a1"))
        assertThat(hits.filterIsInstance<FoodSearch.Hit.Bank>().map { it.food.id }).contains("apple")
        assertThat(hits.size).isAtMost(FoodSearch.SUGGESTED)
    }

    @Test
    fun `at most five rows however many match`() {
        assertThat(search.suggest("ל", now)).isEmpty()
        assertThat(search.suggest("של", now).size).isAtMost(5)
        assertThat(FoodSearch.SUGGESTED).isEqualTo(5)
    }

    @Test
    fun `typed one character at a time the list only narrows to the apple`() {
        val typed = "תפוח".runningFold("") { acc, c -> acc + c }.drop(1)
        val lists = typed.map { search.suggest(it, now) }
        assertThat(lists.last().first()).isEqualTo(FoodSearch.Hit.Mine("a1"))
        assertThat(lists.last().filterIsInstance<FoodSearch.Hit.Bank>().map { it.food.id }).contains("apple")
    }
}
