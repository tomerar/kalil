package app.kalil.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T308 (003 FR-E08): a pasted Google key is checked before it's saved — with a plain reason when it isn't one. */
class ApiKeyFormatTest {
    private val key = "AIzaSyD" + "a".repeat(32) // 39 characters, like Google's keys

    @Test
    fun `a Google key - trimmed of spaces, line breaks and quotes from copying`() {
        assertThat(ApiKeyFormat.check(key)).isEqualTo(ApiKeyFormat.Result.Ok(key))
        assertThat(ApiKeyFormat.check("  \"$key\"\n")).isEqualTo(ApiKeyFormat.Result.Ok(key))
    }

    @Test
    fun `empty, not a Google key, or cut short - each says so`() {
        assertThat(ApiKeyFormat.check("  ")).isEqualTo(ApiKeyFormat.Result.Empty)
        assertThat(ApiKeyFormat.check("sk-abc123")).isEqualTo(ApiKeyFormat.Result.NotGoogle)
        assertThat(ApiKeyFormat.check("https://aistudio.google.com/apikey")).isEqualTo(ApiKeyFormat.Result.NotGoogle)
        assertThat(ApiKeyFormat.check("AIzaSyD123")).isEqualTo(ApiKeyFormat.Result.TooShort)
        assertThat(ApiKeyFormat.check("AIza Sy D" + "a".repeat(32))).isEqualTo(ApiKeyFormat.Result.NotGoogle)
    }

    @Test
    fun `new AQ dot auth keys are accepted (owner report 2026-11-09)`() {
        val aq = "AQ.Ab8" + "x".repeat(40) + "_-Hlg" // synthetic, same shape as AI Studio's new keys
        assertThat(ApiKeyFormat.check(aq)).isEqualTo(ApiKeyFormat.Result.Ok(aq))
        assertThat(ApiKeyFormat.check(" '$aq' ")).isEqualTo(ApiKeyFormat.Result.Ok(aq))
        assertThat(ApiKeyFormat.check("AQ.short")).isEqualTo(ApiKeyFormat.Result.TooShort)
    }

    @Test
    fun `other services' tokens are not taken for a Google key`() {
        listOf("github_pat_", "ghp_", "nvapi-", "gsk_").forEach {
            assertThat(ApiKeyFormat.check(it + "a".repeat(40))).isEqualTo(ApiKeyFormat.Result.NotGoogle)
        }
    }
}
