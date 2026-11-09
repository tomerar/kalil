package app.kalil.core.ai

/**
 * 003 T331/T334 (gemini-review G2, G3, G7): which Gemini model to use, and how to keep it fast.
 *
 * Gemini 3.x (and the moving `*-latest` aliases, which point at 3.x) think by default and take a thinking
 * *level*; 2.5 Flash / Flash-Lite take a thinking *budget* (0 = off); Pro and older models get nothing.
 */
object GeminiModels {
    /** A tested, stable Flash — never a moving alias (G7). */
    const val DEFAULT = "gemini-2.5-flash"

    /** Tried in order when a model is gone (404) or outside the key's free tier; the first that works is kept. */
    val FALLBACKS = listOf(DEFAULT, "gemini-2.5-flash-lite", "gemini-flash-latest", "gemini-flash-lite-latest")

    /** The old default (≤ 1.2.1, and stored by backups): read as the new stable default. */
    private const val LEGACY_DEFAULT = "gemini-flash-latest"

    sealed interface Thinking {
        data class Level(val level: String) : Thinking

        data class Budget(val tokens: Int) : Thinking

        data object None : Thinking
    }

    fun thinking(model: String): Thinking {
        val m = model.removePrefix("models/").lowercase()
        return when {
            m.startsWith("gemini-3") || m.endsWith("-latest") -> Thinking.Level("low") // 3.x Flash has no "minimal"
            m.startsWith("gemini-2.5-flash") -> Thinking.Budget(0)
            else -> Thinking.None
        }
    }

    /** The next model to try after [tried] failed for good, or null when the list is used up. */
    fun next(tried: Set<String>): String? = FALLBACKS.firstOrNull { it !in tried }

    data class Listed(val name: String, val methods: List<String>)

    /** The Advanced picker (G7): generateContent Flash models only — no aliases, previews, TTS/image/live. */
    fun pickable(models: List<Listed>): List<String> = models
        .filter { "generateContent" in it.methods }
        .map { it.name.removePrefix("models/") }
        .filter { n ->
            "flash" in n && !n.endsWith("-latest") && EXCLUDED.none { it in n }
        }
        .distinct()

    fun migrate(stored: String?): String = stored?.takeUnless { it.isBlank() || it == LEGACY_DEFAULT } ?: DEFAULT

    private val EXCLUDED = listOf("preview", "exp", "tts", "image", "live", "audio", "embedding", "thinking")
}
