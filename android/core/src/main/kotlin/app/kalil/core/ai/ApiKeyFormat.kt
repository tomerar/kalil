package app.kalil.core.ai

/** 003 FR-E08: is the pasted text a Google AI Studio key? (They start with "AIza" and are 39 characters.) */
object ApiKeyFormat {
    private const val PREFIX = "AIza"
    private const val MIN_LENGTH = 35
    private val ALLOWED = Regex("[A-Za-z0-9_-]+")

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
            !key.startsWith(PREFIX) || !ALLOWED.matches(key) -> Result.NotGoogle
            key.length < MIN_LENGTH -> Result.TooShort
            else -> Result.Ok(key)
        }
    }
}
