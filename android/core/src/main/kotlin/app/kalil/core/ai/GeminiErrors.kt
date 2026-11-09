package app.kalil.core.ai

import app.kalil.core.security.Redaction
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 003 T330 (gemini-review G1): every way an AI call can fail, so the owner (and the diagnostics) can tell a
 * timeout from a quota of 0 from a retired model. [retryable] decides what the photo queue does (G8): only
 * transient kinds are tried again; the rest wait for the owner (a banner with a fix).
 */
enum class AiFailureKind(val retryable: Boolean) {
    TIMEOUT(true),
    NO_NETWORK(true),
    SERVER(true),
    QUOTA_TODAY(true),
    RATE_LIMIT(true),
    NOT_IN_FREE_TIER(false),
    BAD_KEY(false),
    MODEL_NOT_FOUND(false),
    BAD_REQUEST(false),

    /** Google refused the thinking setting for this model: retried once without it (G2), never shown on its own. */
    THINKING_REJECTED(false),
}

object GeminiErrors {
    data class Classified(val kind: AiFailureKind, val status: String?, val message: String)

    private val json = Json { ignoreUnknownKeys = true }
    private const val MAX_MESSAGE = 300
    private const val HTTP_BAD_REQUEST = 400
    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
    private const val HTTP_TOO_MANY = 429
    private const val HTTP_SERVER_ERROR = 500
    private val ZERO_LIMIT = Regex("""limit:\s*0\b""")
    private val THINKING = Regex("""(?i)thinking|budget 0 is invalid""")

    /** A non-2xx Gemini answer → its kind, Google's `status`, and a short redacted message (never the key). */
    fun classify(httpCode: Int, body: String): Classified {
        val error = runCatching { json.parseToJsonElement(body).jsonObject["error"]?.jsonObject }.getOrNull()
        val status = error?.get("status")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
        val rawMessage = error?.get("message")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            ?: body.take(MAX_MESSAGE)
        val message = Redaction.redact(rawMessage).take(MAX_MESSAGE)
        val details = error?.get("details")?.toString().orEmpty()
        return Classified(kind(httpCode, rawMessage, details), status, message)
    }

    private fun kind(httpCode: Int, message: String, details: String): AiFailureKind = when (httpCode) {
        HTTP_TOO_MANY -> quotaKind(message, details)
        HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> AiFailureKind.BAD_KEY
        HTTP_BAD_REQUEST -> badRequestKind(message, details)
        HTTP_NOT_FOUND -> AiFailureKind.MODEL_NOT_FOUND
        else -> if (httpCode >= HTTP_SERVER_ERROR) AiFailureKind.SERVER else AiFailureKind.BAD_REQUEST
    }

    private fun badRequestKind(message: String, details: String): AiFailureKind = when {
        "API_KEY_INVALID" in details || "API key not valid" in message -> AiFailureKind.BAD_KEY
        THINKING.containsMatchIn(message) -> AiFailureKind.THINKING_REJECTED
        else -> AiFailureKind.BAD_REQUEST
    }

    private fun quotaKind(message: String, details: String): AiFailureKind = when {
        ZERO_LIMIT.containsMatchIn(message) -> AiFailureKind.NOT_IN_FREE_TIER
        "PerDay" in details || "per day" in message.lowercase() -> AiFailureKind.QUOTA_TODAY
        else -> AiFailureKind.RATE_LIMIT
    }
}
