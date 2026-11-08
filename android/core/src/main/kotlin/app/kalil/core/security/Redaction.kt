package app.kalil.core.security

/** R12: masks GitHub tokens, Google API keys and auth headers in any text that may be logged. */
object Redaction {
    private const val MASK = "•••"
    private val patterns = listOf(
        Regex("github_pat_[A-Za-z0-9_]+"),
        Regex("gh[pousr]_[A-Za-z0-9]{20,}"),
        Regex("AIza[0-9A-Za-z_\\-]{20,}"),
        Regex("AQ\\.[0-9A-Za-z_.\\-]{20,}"), // Google's newer auth keys (2026)
        Regex("(?i)(bearer|token)\\s+[A-Za-z0-9._\\-]+"),
        Regex("(?i)(x-goog-api-key|authorization)\\s*[:=]\\s*\\S+"),
    )
    private val queryKey = Regex("(?i)([?&]key=)[^&\\s]+")

    fun redact(text: String, knownSecrets: List<String> = emptyList()): String {
        var out = text
        knownSecrets.filter { it.length >= MIN_SECRET }.forEach { out = out.replace(it, MASK) }
        patterns.forEach { out = it.replace(out, MASK) }
        return queryKey.replace(out) { it.groupValues[1] + MASK }
    }

    private const val MIN_SECRET = 6
}
