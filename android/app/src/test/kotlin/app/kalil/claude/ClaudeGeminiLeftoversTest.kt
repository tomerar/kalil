package app.kalil.claude

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * SM-F-17 (T442): recognition is Claude's job since D-52. No Gemini/photo-analysis leftovers in the code; the two
 * backup fields that older apps still expect are kept, and the contract says they are deprecated (still written).
 */
class ClaudeGeminiLeftoversTest {
    private val root = File("src/main/kotlin/app/kalil")

    /** The backup's deprecated fields and the retired key's removal — the only places allowed to name Gemini. */
    private val allowed = setOf("data/settings/SettingsStore.kt", "data/secrets/SecretStore.kt")
    private val leftovers = Regex("gemini|ai-food-analysis|AI prompt", RegexOption.IGNORE_CASE)

    @Test
    fun `SM-F-17 no Gemini or AI-analysis leftovers in the code`() {
        val offenders = root.walkTopDown().filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it.readText() }
            .filter { (path, text) -> path !in allowed && leftovers.containsMatchIn(text) }
            .map { it.first }.toList()
        assertWithMessage("Gemini leftovers (D-52)").that(offenders).isEmpty()
    }

    @Test
    fun `SM-F-17 aiEnabled and geminiModel are deprecated in the backup contract, still written`() {
        val contract = File("../../specs/001-mvp-core/contracts/backup-format.md").readText()
        val line = contract.lines().first { "`aiEnabled`, `geminiModel`" in it }
        assertThat(line).contains("**deprecated**")
        assertThat(line).contains("still written")
    }
}
