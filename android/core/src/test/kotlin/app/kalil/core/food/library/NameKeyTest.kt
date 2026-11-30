package app.kalil.core.food.library

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 007 T520 (A-10, A-32): the save-clash compare and the " (n)" suffix of "save as new". */
class NameKeyTest {
    @Test
    fun `F38_E2 niqqud, final letters, quotes, spacing, hyphens and Latin case are the same name`() {
        assertThat(NameKey.of("תַּפּוּחַ")).isEqualTo(NameKey.of("תפוח"))
        assertThat(NameKey.of("לחם")).isEqualTo(NameKey.of("לחמ"))
        assertThat(NameKey.of("  שוקו  חם ")).isEqualTo(NameKey.of("שוקו חם"))
        assertThat(NameKey.of("שוקו-חם")).isEqualTo(NameKey.of("שוקו חם"))
        assertThat(NameKey.of("קוטג׳")).isEqualTo(NameKey.of("קוטג'"))
        assertThat(NameKey.of("Greek Salad")).isEqualTo(NameKey.of("greek salad"))
    }

    @Test
    fun `F38_E2 no vav or yod is dropped - spelling variants are different names`() {
        assertThat(NameKey.of("גבינה")).isNotEqualTo(NameKey.of("גבנה"))
        assertThat(NameKey.of("שמיר")).isNotEqualTo(NameKey.of("שומר"))
    }

    @Test
    fun `a blank name has an empty key`() {
        assertThat(NameKey.of("  ")).isEmpty()
    }

    @Test
    fun `F38_M1 save as new takes the first free suffix`() {
        assertThat(NameKey.freeName("תפוח") { false }).isEqualTo("תפוח")
        val taken = setOf(NameKey.of("תפוח"))
        assertThat(NameKey.freeName("תפוח") { it in taken }).isEqualTo("תפוח (2)")
        val more = setOf(NameKey.of("תפוח"), NameKey.of("תפוח (2)"))
        assertThat(NameKey.freeName(" תפוח ") { it in more }).isEqualTo("תפוח (3)")
    }

    @Test
    fun `a suffix of its own is not doubled - the base name is numbered`() {
        val taken = setOf(NameKey.of("Toast"), NameKey.of("Toast (2)"))
        assertThat(NameKey.freeName("Toast (2)") { it in taken }).isEqualTo("Toast (3)")
    }
}
