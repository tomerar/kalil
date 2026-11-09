package app.kalil.core.ai

/**
 * 003 T331/T334 (gemini-review G2, G3, G7): which Gemini model to use, and how to keep it fast.
 *
 * Gemini 3.x (and the moving `*-latest` aliases, which point at 3.x) think by default and take a thinking
 * *level*; 2.5 Flash / Flash-Lite take a thinking *budget* (0 = off); Pro and older models get nothing.
 */
object GeminiModels {
    /**
     * T339/T340: the fastest model that passed on the owner's key (1.2.2 diagnostics, gemini-review.md): 2.5 models
     * answer 404 "no longer available to new users", and the Flash behind `gemini-flash-latest` needs > 24 s.
     */
    const val DEFAULT = "gemini-3.5-flash-lite"

    /**
     * Tried in order (fastest first) when a model is gone (404) or outside the key's free tier; the first that works
     * is kept. No 2.5 models: they are closed to new keys.
     */
    val FALLBACKS = listOf(DEFAULT, "gemini-flash-lite-latest", "gemini-3.8-flash")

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

    /** T339: Google's own advice in a 404 ("… Please update your code to use models/X …"), or null. */
    fun hint(message: String?): String? = message?.let { HINT.find(it)?.groupValues?.get(1) }
        ?.lowercase()?.trimEnd('.', '-')
        ?.takeUnless { n -> retired(n) || EXCLUDED.any { it in n } } // review L3: never a closed or preview model

    /**
     * T341: after a timeout in the settings test, one faster model: an untried one earlier in [FALLBACKS]
     * (fastest first); a model outside the list counts as the slowest. Null when [model] is already the fastest.
     */
    fun faster(model: String, tried: Set<String>): String? {
        val at = FALLBACKS.indexOf(model.removePrefix("models/")).takeIf { it >= 0 } ?: FALLBACKS.size
        return FALLBACKS.take(at).firstOrNull { it !in tried }
    }

    data class Listed(val name: String, val methods: List<String>)

    /** The Advanced picker (G7): generateContent Flash models only — no aliases, previews, TTS/image/live. */
    fun pickable(models: List<Listed>): List<String> = models
        .filter { "generateContent" in it.methods }
        .map { it.name.removePrefix("models/") }
        .filter { n ->
            "flash" in n && !n.endsWith("-latest") && !retired(n) && EXCLUDED.none { it in n }
        }
        .distinct()

    /**
     * The stored model as used now: blank, the slow ≤ 1.2.1 alias and the closed 2.x models (T339) read as [DEFAULT].
     * The alias counts as never picked on purpose: the picker doesn't list aliases, so only a 1.2.2 fallback (which
     * also set "chosen") can have stored it (Phase 19b review M2).
     */
    fun migrate(stored: String?): String = when {
        stored.isNullOrBlank() || retired(stored) || stored == LEGACY_DEFAULT -> DEFAULT
        else -> stored
    }

    /** 2.x and older: "no longer available to new users" (1.2.2 diagnostics). */
    private fun retired(model: String): Boolean = RETIRED.matches(model.removePrefix("models/"))

    private val RETIRED = Regex("gemini-[12](\\.\\d+)?-.*")
    private val HINT = Regex("use models/(gemini-[a-z0-9.-]+)", RegexOption.IGNORE_CASE)

    private val EXCLUDED = listOf("preview", "exp", "tts", "image", "live", "audio", "embedding", "thinking")
}
