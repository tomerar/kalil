package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** 003 T330 (G1): every Gemini HTTP failure gets its own kind; Google's status and message are kept. */
class GeminiErrorsTest {
    private fun err(code: Int, status: String, message: String, details: String = ""): String {
        val extra = if (details.isEmpty()) "" else ",\"details\":[$details]"
        return """{"error":{"code":$code,"message":"$message","status":"$status"$extra}}"""
    }

    @Test
    fun `429 with limit 0 is NOT_IN_FREE_TIER - fatal`() {
        val body = err(
            429,
            "RESOURCE_EXHAUSTED",
            "You exceeded your current quota. Quota exceeded for metric: generativelanguage.googleapis.com/" +
                "generate_content_free_tier_requests, limit: 0, model: gemini-2.5-pro",
        )
        val c = GeminiErrors.classify(429, body)
        assertThat(c.kind).isEqualTo(AiFailureKind.NOT_IN_FREE_TIER)
        assertThat(c.kind.retryable).isFalse()
        assertThat(c.status).isEqualTo("RESOURCE_EXHAUSTED")
        assertThat(c.message).contains("limit: 0")
    }

    @Test
    fun `429 per day is QUOTA_TODAY, per minute is RATE_LIMIT - both retry`() {
        val day = err(
            429,
            "RESOURCE_EXHAUSTED",
            "Quota exceeded for metric: generate_content_free_tier_requests, limit: 250",
            """{"@type":"type.googleapis.com/google.rpc.QuotaFailure",""" +
                """"violations":[{"quotaId":"GenerateRequestsPerDayPerProjectPerModel-FreeTier"}]},""" +
                """{"@type":"type.googleapis.com/google.rpc.RetryInfo","retryDelay":"36s"}""",
        )
        assertThat(GeminiErrors.classify(429, day).kind).isEqualTo(AiFailureKind.QUOTA_TODAY)
        val minute = err(
            429,
            "RESOURCE_EXHAUSTED",
            "Quota exceeded, limit: 10",
            """{"@type":"type.googleapis.com/google.rpc.QuotaFailure",""" +
                """"violations":[{"quotaId":"GenerateRequestsPerMinutePerProjectPerModel-FreeTier"}]}""",
        )
        val m = GeminiErrors.classify(429, minute)
        assertThat(m.kind).isEqualTo(AiFailureKind.RATE_LIMIT)
        assertThat(m.kind.retryable).isTrue()
        assertThat(GeminiErrors.classify(429, "").kind).isEqualTo(AiFailureKind.RATE_LIMIT) // no body: try again later
    }

    @Test
    fun `bad key - 400 API_KEY_INVALID, 401, 403`() {
        val invalid = err(
            400,
            "INVALID_ARGUMENT",
            "API key not valid. Please pass a valid API key.",
            """{"@type":"type.googleapis.com/google.rpc.ErrorInfo","reason":"API_KEY_INVALID"}""",
        )
        assertThat(GeminiErrors.classify(400, invalid).kind).isEqualTo(AiFailureKind.BAD_KEY)
        assertThat(GeminiErrors.classify(401, err(401, "UNAUTHENTICATED", "Request had invalid authentication")).kind)
            .isEqualTo(AiFailureKind.BAD_KEY)
        assertThat(
            GeminiErrors.classify(403, err(403, "PERMISSION_DENIED", "Method doesn't allow unregistered callers")).kind,
        )
            .isEqualTo(AiFailureKind.BAD_KEY)
    }

    @Test
    fun `404 is MODEL_NOT_FOUND, 5xx is SERVER, other 400 is BAD_REQUEST, a thinking 400 says so`() {
        assertThat(GeminiErrors.classify(404, err(404, "NOT_FOUND", "models/gemini-9 is not found")).kind)
            .isEqualTo(AiFailureKind.MODEL_NOT_FOUND)
        listOf(500, 502, 503, 504).forEach {
            assertThat(GeminiErrors.classify(it, err(it, "UNAVAILABLE", "The model is overloaded")).kind)
                .isEqualTo(AiFailureKind.SERVER)
        }
        assertThat(GeminiErrors.classify(400, err(400, "INVALID_ARGUMENT", "Invalid JSON payload")).kind)
            .isEqualTo(AiFailureKind.BAD_REQUEST)
        assertThat(
            GeminiErrors.classify(
                400,
                err(400, "INVALID_ARGUMENT", "Thinking level is not supported for this model."),
            ).kind,
        ).isEqualTo(AiFailureKind.THINKING_REJECTED)
        assertThat(
            GeminiErrors.classify(
                400,
                err(400, "INVALID_ARGUMENT", "Budget 0 is invalid. This model only works in thinking mode."),
            ).kind,
        ).isEqualTo(AiFailureKind.THINKING_REJECTED)
    }

    @Test
    fun `fatal vs retryable per kind (G8)`() {
        val retry = AiFailureKind.entries.filter { it.retryable }.toSet()
        assertThat(retry).containsExactly(
            AiFailureKind.TIMEOUT,
            AiFailureKind.NO_NETWORK,
            AiFailureKind.SERVER,
            AiFailureKind.QUOTA_TODAY,
            AiFailureKind.RATE_LIMIT,
        )
    }

    @Test
    fun `messages are redacted and short, a garbage body never throws`() {
        val c = GeminiErrors.classify(400, err(400, "INVALID_ARGUMENT", "bad key AIzaSyD${"a".repeat(33)} here"))
        assertThat(c.message).doesNotContain("AIzaSy")
        assertThat(GeminiErrors.classify(500, "<html>oops</html>").kind).isEqualTo(AiFailureKind.SERVER)
        assertThat(GeminiErrors.classify(418, "x".repeat(5000)).message.length).isAtMost(300)
    }
}
