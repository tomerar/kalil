package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 T331/T334 (G2, G3, G7): thinking per model family; stable default; fallback list; model picker. */
class GeminiModelsTest {
    @Test
    fun `thinking - Gemini 3 and latest aliases use a level, 2_5 Flash a zero budget, others nothing`() {
        assertThat(GeminiModels.thinking("gemini-3-flash")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-3.8-flash-preview")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-flash-latest")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-2.5-flash")).isEqualTo(GeminiModels.Thinking.Budget(0))
        assertThat(GeminiModels.thinking("gemini-2.5-flash-lite")).isEqualTo(GeminiModels.Thinking.Budget(0))
        assertThat(GeminiModels.thinking("gemini-2.5-pro")).isEqualTo(GeminiModels.Thinking.None) // can't turn off
        assertThat(GeminiModels.thinking("gemini-2.0-flash")).isEqualTo(GeminiModels.Thinking.None)
        assertThat(GeminiModels.thinking("models/gemini-2.5-flash")).isEqualTo(GeminiModels.Thinking.Budget(0))
    }

    @Test
    fun `the default is a stable Flash, never a moving alias`() {
        assertThat(GeminiModels.DEFAULT).isEqualTo("gemini-2.5-flash")
        assertThat(GeminiModels.DEFAULT).doesNotContain("latest")
        assertThat(GeminiModels.FALLBACKS.first()).isEqualTo(GeminiModels.DEFAULT)
    }

    @Test
    fun `fallback - next untried model in the list, then nothing`() {
        val tried = mutableSetOf("gemini-2.5-flash")
        val next = GeminiModels.next(tried)
        assertThat(next).isEqualTo("gemini-2.5-flash-lite")
        tried += GeminiModels.FALLBACKS
        assertThat(GeminiModels.next(tried)).isNull()
        // A custom model that failed → the list from the start.
        assertThat(GeminiModels.next(setOf("my-model"))).isEqualTo("gemini-2.5-flash")
    }

    @Test
    fun `picker - generateContent Flash models only, no aliases, previews, tts or image models`() {
        val listed = listOf(
            GeminiModels.Listed("models/gemini-2.5-flash", listOf("generateContent", "countTokens")),
            GeminiModels.Listed("models/gemini-2.5-flash-lite", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-flash-latest", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-2.5-flash-preview-tts", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-2.5-flash-image", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-3-flash-preview", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-2.5-pro", listOf("generateContent")),
            GeminiModels.Listed("models/text-embedding-004", listOf("embedContent")),
            GeminiModels.Listed("models/gemini-3-flash", listOf("generateContent")),
        )
        assertThat(GeminiModels.pickable(listed))
            .containsExactly("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3-flash").inOrder()
    }

    @Test
    fun `the old default alias is read as the new stable default (1_2_1 and backups stored it)`() {
        assertThat(GeminiModels.migrate("gemini-flash-latest")).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate(null)).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate("gemini-2.5-flash-lite")).isEqualTo("gemini-2.5-flash-lite")
    }
}
