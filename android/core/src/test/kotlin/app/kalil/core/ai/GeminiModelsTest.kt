package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 T331/T334/T339–T341 (G2, G3, G7 + 1.2.2 diagnostics): thinking, default, fallbacks, hint, picker. */
class GeminiModelsTest {
    @Test
    fun `thinking - Gemini 3 and latest aliases use a level, 2_5 Flash a zero budget, others nothing`() {
        assertThat(GeminiModels.thinking("gemini-3-flash")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-3.8-flash-preview")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-3.5-flash-lite")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-flash-latest")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-flash-lite-latest")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("models/gemini-3.8-flash")).isEqualTo(GeminiModels.Thinking.Level("low"))
        assertThat(GeminiModels.thinking("gemini-2.5-flash")).isEqualTo(GeminiModels.Thinking.Budget(0))
        assertThat(GeminiModels.thinking("gemini-2.5-pro")).isEqualTo(GeminiModels.Thinking.None) // can't turn off
        assertThat(GeminiModels.thinking("gemini-2.0-flash")).isEqualTo(GeminiModels.Thinking.None)
    }

    @Test
    fun `T339 T340 - default is the fast 3_x Flash-Lite, the list has no 2_5 models`() {
        assertThat(GeminiModels.DEFAULT).isEqualTo("gemini-3.5-flash-lite")
        assertThat(GeminiModels.FALLBACKS)
            .containsExactly("gemini-3.5-flash-lite", "gemini-flash-lite-latest", "gemini-3.8-flash").inOrder()
        assertThat(GeminiModels.FALLBACKS.none { it.startsWith("gemini-2") }).isTrue()
    }

    @Test
    fun `fallback - next untried model in the list, then nothing`() {
        val tried = mutableSetOf("gemini-3.5-flash-lite")
        assertThat(GeminiModels.next(tried)).isEqualTo("gemini-flash-lite-latest")
        tried += GeminiModels.FALLBACKS
        assertThat(GeminiModels.next(tried)).isNull()
        assertThat(GeminiModels.next(setOf("my-model"))).isEqualTo("gemini-3.5-flash-lite")
    }

    @Test
    fun `T339 - Google's 404 hint names the model to use next`() {
        val msg = "This model models/gemini-2.5-flash is no longer available to new users. Please update your " +
            "code to use models/gemini-3.8-flash for the latest features and improvements."
        assertThat(GeminiModels.hint(msg)).isEqualTo("gemini-3.8-flash")
        assertThat(GeminiModels.hint("...use models/gemini-3.5-flash-lite.")).isEqualTo("gemini-3.5-flash-lite")
        assertThat(GeminiModels.hint("models/gemini-2.5-flash is not found")).isNull()
        assertThat(GeminiModels.hint("use models/../../evil")).isNull()
        assertThat(GeminiModels.hint(null)).isNull()
    }

    @Test
    fun `T341 - on a test timeout, a faster model from the list, never the same one`() {
        assertThat(GeminiModels.faster("gemini-3.8-flash", setOf("gemini-3.8-flash")))
            .isEqualTo("gemini-3.5-flash-lite")
        assertThat(GeminiModels.faster("gemini-flash-latest", setOf("gemini-flash-latest")))
            .isEqualTo("gemini-3.5-flash-lite")
        assertThat(GeminiModels.faster("gemini-flash-lite-latest", setOf("gemini-flash-lite-latest")))
            .isEqualTo("gemini-3.5-flash-lite")
        // Already the fastest one: nothing faster to try.
        assertThat(GeminiModels.faster("gemini-3.5-flash-lite", setOf("gemini-3.5-flash-lite"))).isNull()
        assertThat(GeminiModels.faster("gemini-3.8-flash", GeminiModels.FALLBACKS.toSet())).isNull()
    }

    @Test
    fun `picker - generateContent 3_x Flash models only, no 2_x, aliases, previews, tts or image models`() {
        val listed = listOf(
            GeminiModels.Listed("models/gemini-2.5-flash", listOf("generateContent", "countTokens")),
            GeminiModels.Listed("models/gemini-3.5-flash-lite", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-flash-latest", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-3.8-flash-preview-tts", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-3.8-flash-image", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-3-flash-preview", listOf("generateContent")),
            GeminiModels.Listed("models/gemini-3.8-pro", listOf("generateContent")),
            GeminiModels.Listed("models/text-embedding-004", listOf("embedContent")),
            GeminiModels.Listed("models/gemini-3.8-flash", listOf("generateContent")),
        )
        assertThat(GeminiModels.pickable(listed))
            .containsExactly("gemini-3.5-flash-lite", "gemini-3.8-flash").inOrder()
    }

    @Test
    fun `migrate - old alias and closed 2_5 models read as the new default, 3_x is kept`() {
        assertThat(GeminiModels.migrate("gemini-flash-latest")).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate(null)).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate(" ")).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate("gemini-2.5-flash")).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate("gemini-2.5-flash-lite")).isEqualTo(GeminiModels.DEFAULT)
        assertThat(GeminiModels.migrate("gemini-flash-lite-latest")).isEqualTo("gemini-flash-lite-latest")
        assertThat(GeminiModels.migrate("gemini-3.8-flash")).isEqualTo("gemini-3.8-flash")
    }

    @Test
    fun `hint - any case, never a closed 2_x or a preview model (review L3)`() {
        assertThat(GeminiModels.hint("Please Use models/Gemini-3.8-Flash now")).isEqualTo("gemini-3.8-flash")
        assertThat(GeminiModels.hint("use models/gemini-2.5-flash-lite")).isNull()
        assertThat(GeminiModels.hint("use models/gemini-3.9-flash-preview")).isNull()
    }
}
