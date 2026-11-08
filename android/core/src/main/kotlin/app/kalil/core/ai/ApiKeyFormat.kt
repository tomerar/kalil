package app.kalil.core.ai

/**
 * 003 FR-E08: is the pasted text plausibly a Google AI Studio key?
 *
 * Google issues classic "AIza…" keys and, since 2026, "AQ.…" auth keys (owner report 2026-11-09: the
 * first check rejected a real AQ. key). Formats change, and the automatic test right after pasting is
 * the real check (Easy Mode P2: never block on a guess) — so this only rejects text that is clearly
 * not a key: empty, too short, spaces/URLs, or another service's token.
 */
object ApiKeyFormat {
    private const val MIN_LENGTH = 30
    private val ALLOWED = Regex("[A-Za-z0-9._-]+")
    private val OTHER_SERVICES = listOf("sk-", "github_pat_", "ghp_", "nvapi-", "gsk_", "xai-")

    sealed interface Result {
        data class Ok(val key: String) : Result

        data object Empty : Result

        data object NotGoogle : Result

        data object TooShort : Result
    }

    fun check(raw: String): Result {
        val key = raw.trim().trim('"', '\'', '“', '”', '„').trim()
        return when {
            key.isEmpty() -> Result.Empty
            !ALLOWED.matches(key) || OTHER_SERVICES.any { key.startsWith(it) } -> Result.NotGoogle
            key.length < MIN_LENGTH -> Result.TooShort
            else -> Result.Ok(key)
        }
    }
}
