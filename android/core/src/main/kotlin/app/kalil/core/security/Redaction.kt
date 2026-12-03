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

    /**
     * [names] (009 A-7, FR-RX54): words the user typed that must never leave in a report (medication names, dose texts)
     * — masked case-insensitively as whole words (no letter or digit right before or after), from 2 characters, without
     * the secrets' 6-character minimum.
     */
    fun redact(
        text: String,
        knownSecrets: List<String> = emptyList(),
        names: Collection<String> = emptyList(),
    ): String {
        var out = text
        knownSecrets.filter { it.length >= MIN_SECRET }.forEach { out = out.replace(it, MASK) }
        names.map { it.trim() }.filter { it.length >= MIN_NAME }.sortedByDescending { it.length }.forEach { name ->
            out = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(name)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                .replace(out, MASK)
        }
        patterns.forEach { out = it.replace(out, MASK) }
        return queryKey.replace(out) { it.groupValues[1] + MASK }
    }

    private const val MIN_SECRET = 6
    private const val MIN_NAME = 2
}
