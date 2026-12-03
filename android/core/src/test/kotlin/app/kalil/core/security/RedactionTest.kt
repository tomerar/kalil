package app.kalil.core.security

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/** T110 / R12: secrets are masked before anything is logged. */
class RedactionTest {
    @Test
    fun `tokens and keys are masked, the rest stays readable`() {
        val text = "sync failed: Unauthorized for github_pat_11ABCDEFG0123456789_abcdefXYZ " +
            "(ghp_abcdefghijklmnopqrstuvwxyz0123456789) key AIzaSyA1234567890abcdefghijklmnopqrstu " +
            "header Authorization: Bearer abc.def.ghi and x-goog-api-key: secret123 url ?key=zzz&x=1"
        val out = Redaction.redact(text)
        listOf("github_pat_11ABC", "ghp_abcdef", "AIzaSyA123", "abc.def.ghi", "secret123", "zzz").forEach {
            assertThat(out).doesNotContain(it)
        }
        assertThat(out).contains("sync failed: Unauthorized")
        assertThat(out).contains("x=1")
    }

    @Test
    fun `Google's newer AQ dot auth keys are masked too`() {
        val out = Redaction.redact("Gemini 403 for AQ.Ab8" + "x".repeat(40) + "_-Hlg on request")
        assertThat(out).doesNotContain("AQ.Ab8")
        assertThat(out).contains("Gemini 403 for")
    }

    @Test
    fun `known secret values are masked even without a pattern`() {
        assertThat(
            Redaction.redact("value is hunter2-token here", listOf("hunter2-token")),
        ).isEqualTo("value is ••• here")
    }

    @Test
    fun `F46_E3 A-7 typed medication names are masked whole-word, case-insensitive, from 2 characters`() {
        val names = listOf("תרופה לדוגמה", "Exmp", "כפי שנרשם", "x")
        val out = Redaction.redact(
            "IllegalState: תרופה לדוגמה failed (EXMP, exmp-2, Exmpl ok) dose כפי שנרשם; x y",
            names = names,
        )
        assertThat(out).doesNotContain("תרופה לדוגמה")
        assertThat(out).doesNotContain("EXMP,")
        assertThat(out).doesNotContain("exmp-2")
        assertThat(out).doesNotContain("כפי שנרשם")
        assertThat(out).contains("Exmpl ok") // not a whole-word match
        assertThat(out).contains("x y") // a 1-character name is never masked
        assertThat(out).contains("IllegalState")
    }
}
