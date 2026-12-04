import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * T596 M2 (FR-L10): the hourly-review docs are public (the app opens claude-scheduled-task.md from Settings), so they
 * name no owner, time zone or data repo. `tomerar/kalil` stays: it is the public source repo.
 */
class ClaudeReviewDocsTest {
    private val opsDir = File(System.getProperty("kalil.opsDir") ?: "../../ops")
    private val banned = listOf(
        Regex("\\bTomer\\b"),
        Regex("טומר"),
        Regex("Bangkok", RegexOption.IGNORE_CASE),
        Regex("UTC\\s*\\+\\s*7"),
        Regex("\\+07:00"),
        Regex("tomerar/kalil-data"),
    )

    @Test
    fun `T596 M2 the Claude review docs carry no owner name, time zone or data repo`() {
        listOf("claude-scheduled-task.md", "claude-review-prompt.md", "kalil-data-README.md").forEach { name ->
            val text = opsDir.resolve(name).readText()
            banned.forEach { assertFalse("owner text /${it.pattern}/ in ops/$name", it.containsMatchIn(text)) }
        }
    }
}
