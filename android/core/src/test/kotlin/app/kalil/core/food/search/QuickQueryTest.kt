package app.kalil.core.food.search

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T524 (FR-M07, A-4, A-14): a search query that is calories — the „רשום N קק״ל“ row. */
class QuickQueryTest {
    @Test
    fun `F37_G2 a plain number is calories`() {
        assertThat(QuickQuery.kcal("350")).isEqualTo(350)
        assertThat(QuickQuery.kcal("1")).isEqualTo(1)
        assertThat(QuickQuery.kcal("2500")).isEqualTo(2500)
    }

    @Test
    fun `F37_E1 a unit for calories and spaces are fine, a weight is not`() {
        assertThat(QuickQuery.kcal("350 קק״ל")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350קק\"ל")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350 קקל")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350 קלוריות")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350 KCAL")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350cal")).isEqualTo(350)
        assertThat(QuickQuery.kcal(" 350 ")).isEqualTo(350)
        assertThat(QuickQuery.kcal("350g")).isNull()
        assertThat(QuickQuery.kcal("350 גרם")).isNull()
    }

    @Test
    fun `F37_B1 A-4 out of 1 to 2500, signs, decimals and two dots are not calories`() {
        listOf("0", "2501", "99999", "-5", "3.5.1", "3.5", "", " ", "תפוח", "350 תפוחים").forEach {
            assertThat(QuickQuery.kcal(it)).isNull()
        }
    }

    @Test
    fun `A-14 only ASCII digits - no Arabic-Indic digits, no gematria`() {
        assertThat(QuickQuery.kcal("٣٥٠")).isNull()
        assertThat(QuickQuery.kcal("שנ")).isNull()
    }

    @Test
    fun `F37_B3 D7-04 a number of any size is a number query, never a name - a weight or a word is not`() {
        listOf("3000", "99999", "2501 kcal", " 350 ", "0").forEach { assertThat(QuickQuery.isNumber(it)).isTrue() }
        listOf("350g", "3.5", "-5", "תפוח", "", "٣٥٠").forEach { assertThat(QuickQuery.isNumber(it)).isFalse() }
    }
}
