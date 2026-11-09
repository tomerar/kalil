package app.kalil.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 003 T330 (gemini-review G9): the last 20 AI calls — time, model, kind (or OK), HTTP code, Google status,
 * redacted message, duration. No key, no image, no meal text. Shown as the "פרטים" line after a test and
 * included in the shareable log export, so the next problem is diagnosed from data, not guesses.
 */
class AiDiagnostics(val file: File) {
    @Serializable
    data class Entry(
        val at: Long,
        val model: String,
        val kind: String,
        val http: Int? = null,
        val status: String? = null,
        val message: String = "",
        val ms: Long = 0,
    ) {
        fun details(): String = listOfNotNull(kind, http?.let { "HTTP $it" }, status).joinToString(" · ")
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun record(entry: Entry) {
        runCatching {
            file.parentFile?.mkdirs()
            val safe = entry.copy(message = app.kalil.core.security.Redaction.redact(entry.message).take(MAX_MESSAGE))
            val lines = (readLines() + json.encodeToString(Entry.serializer(), safe)).takeLast(KEEP)
            file.writeText(lines.joinToString("\n", postfix = "\n"))
        }
    }

    fun recent(): List<Entry> = readLines().mapNotNull { line ->
        runCatching { json.decodeFromString(Entry.serializer(), line) }.getOrNull()
    }

    fun last(): Entry? = recent().lastOrNull()

    /** Plain text for the log export (D-46). */
    fun exportText(): String = recent().joinToString("\n") { e ->
        "${java.time.Instant.ofEpochMilli(e.at)} ${e.model} ${e.details()} ${e.ms} ms ${e.message}".trim()
    }

    private fun readLines(): List<String> =
        runCatching {
            if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
        }.getOrDefault(emptyList())

    companion object {
        const val FILE_NAME = "ai-diagnostics.jsonl"
        private const val KEEP = 20
        private const val MAX_MESSAGE = 300
    }
}
