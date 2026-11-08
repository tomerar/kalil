package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class AiRateLimiterTest {
    private val minute = 60_000L

    @Test
    fun `F05_E1 four per sliding minute, then the exact time the next is allowed`() {
        val l = AiRateLimiter(perMinute = 4, perDay = 60)
        repeat(4) { assertThat(l.tryAcquire(1_000L + it * 1_000, "d1")).isEqualTo(AiRateLimiter.Decision.Allowed) }
        val denied = l.tryAcquire(5_000L, "d1") as AiRateLimiter.Decision.Denied
        assertThat(denied.retryAtMillis).isEqualTo(1_000L + minute)
        assertThat(denied.daily).isFalse()
        assertThat(l.tryAcquire(1_000L + minute, "d1")).isEqualTo(AiRateLimiter.Decision.Allowed)
    }

    @Test
    fun `F05_E1 sixty per logical day, reset on the next day`() {
        val l = AiRateLimiter(perMinute = 100, perDay = 60)
        repeat(60) { assertThat(l.tryAcquire(it * minute, "d1")).isEqualTo(AiRateLimiter.Decision.Allowed) }
        val denied = l.tryAcquire(61 * minute, "d1") as AiRateLimiter.Decision.Denied
        assertThat(denied.daily).isTrue()
        assertThat(l.tryAcquire(62 * minute, "d2")).isEqualTo(AiRateLimiter.Decision.Allowed)
    }

    @Test
    fun `denied attempts do not consume budget`() {
        val l = AiRateLimiter(perMinute = 1, perDay = 2)
        assertThat(l.tryAcquire(0, "d")).isEqualTo(AiRateLimiter.Decision.Allowed)
        repeat(5) { l.tryAcquire(10, "d") }
        assertThat(l.tryAcquire(minute, "d")).isEqualTo(AiRateLimiter.Decision.Allowed)
    }
}
