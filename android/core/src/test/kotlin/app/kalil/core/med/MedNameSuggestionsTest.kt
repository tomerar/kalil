package app.kalil.core.med

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 009 T567 (FR-RX10, NC-4 (a)): a short list of common names — names only, free text always allowed. */
class MedNameSuggestionsTest {
    @Test
    fun `nothing typed - nothing offered, a prefix in any case - up to 4 names`() {
        assertThat(MedNameSuggestions.suggest("")).isEmpty()
        assertThat(MedNameSuggestions.suggest(" ")).isEmpty()
        assertThat(MedNameSuggestions.suggest("sema")).contains("Semaglutide")
        assertThat(MedNameSuggestions.suggest("SEMA")).contains("Semaglutide")
        assertThat(MedNameSuggestions.suggest("a").size).isAtMost(MedNameSuggestions.MAX)
    }

    @Test
    fun `Hebrew spellings too, and an exact name is not offered back`() {
        assertThat(MedNameSuggestions.suggest("סקס")).contains("סקסנדה")
        assertThat(MedNameSuggestions.suggest("Saxenda")).doesNotContain("Saxenda")
        assertThat(MedNameSuggestions.suggest("Example injection")).isEmpty()
    }

    @Test
    fun `names only - no digits, no units, nothing about a dose`() {
        MedNameSuggestions.NAMES.forEach { assertThat(it).doesNotContainMatch("[0-9]|mg|מ״ג|מ\"ג") }
    }
}
