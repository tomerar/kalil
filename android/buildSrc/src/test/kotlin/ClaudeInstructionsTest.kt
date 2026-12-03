import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** T460a (D-60, Goldfish #1, #3): the instructions Snap copies, generated from the one SKILL.md. */
class ClaudeInstructionsTest {
    private val skillFile = File(System.getProperty("kalil.skillMd") ?: "../../skills/kalil-meal/SKILL.md")
    private val skill = skillFile.readText()
    private val out = generateClaudeInstructions(skill)

    @Test
    fun `T460a F29_E1 the output equals the reviewed golden file`() {
        val golden = javaClass.getResource("/kalil-instructions.golden.txt")?.readText()
        if (golden != out) {
            val actual = File("build/kalil-instructions.actual.txt").apply { parentFile.mkdirs() }
            actual.writeText(out)
            fail(
                "SKILL.md changed the bundled instructions. Review ${actual.absolutePath} and copy it over " +
                    "buildSrc/src/test/resources/kalil-instructions.golden.txt in the same PR.",
            )
        }
    }

    @Test
    fun `T460a F29_E1 first line is the marker with the sha8 of SKILL_md, then no frontmatter`() {
        val first = out.lineSequence().first()
        assertTrue(first, Regex("KALIL-INSTRUCTIONS v[0-9a-f]{8}").matches(first))
        assertFalse(out.contains("description: Use when"))
        assertFalse(out.contains("compact:start"))
        assertFalse(out.contains("compact:end"))
        val edited = generateClaudeInstructions(skill.replace("Short, warm, factual.", "Short, warm and factual."))
        assertTrue(edited.lineSequence().first() != first) // any SKILL.md edit changes the version
    }

    @Test
    fun `T460a F29_E1 at most 6000 characters, one example only (packaged fruit), no baseline table`() {
        assertTrue("${out.length} chars", out.length <= CLAUDE_INSTRUCTIONS_MAX_CHARS)
        assertTrue(out.contains("Packaged fruit"))
        assertFalse(out.contains("Plated meal"))
        assertFalse(out.contains("קאו מן גאי")) // the baseline table stays in the full skill
        assertEquals(2, Regex("```kalil").findAll(out).count()) // the shape's block + the one example
    }

    @Test
    fun `T460a F29_E1 every field name in SKILL_md's Fields table appears in the output`() {
        val table = skill.substringAfter("## Fields").substringBefore("\n\n## ").lines().filter { it.startsWith("|") }
        val names = table.flatMap { row ->
            Regex("`([A-Za-z_]+)(?:\\[])?`|\"([A-Za-z_]+)\"").findAll(row).map { it.groupValues[1] + it.groupValues[2] }
                .toList()
        }.toSet()
        assertTrue(names.containsAll(setOf("kalil", "ref", "items", "kcal", "proteinG", "drink", "ml", "notes")))
        names.forEach { assertTrue("missing field $it", out.contains(it)) }
    }

    @Test
    fun `F57_G1 T582 FR-L10 the bundled instructions are generic - no owner name, city or account`() {
        CLAUDE_INSTRUCTIONS_BANNED.forEach {
            assertFalse("owner text '$it' in the bundled instructions", out.contains(it, ignoreCase = true))
        }
        // A-30: the user's language, not a forced Hebrew.
        assertTrue(out.contains("Reply in the language the user writes in"))
        assertFalse(out.contains("One short Hebrew line"))
    }

    @Test
    fun `T582 FR-L10 owner text in SKILL_md fails the build`() {
        CLAUDE_INSTRUCTIONS_BANNED.forEach { word ->
            assertThrows {
                generateClaudeInstructions(skill.replace("Short, warm, factual.", "Short, warm, factual. $word"))
            }
        }
    }

    @Test
    fun `T460a over 6000 characters or an unclosed marker fails the build`() {
        val long = "---\nname: x\n---\n<!-- compact:start -->\n" + "x".repeat(CLAUDE_INSTRUCTIONS_MAX_CHARS) +
            "\n<!-- compact:end -->\n"
        assertThrows { generateClaudeInstructions(long) }
        assertThrows { generateClaudeInstructions("<!-- compact:start -->\nabc\n") }
        assertThrows { generateClaudeInstructions("no markers at all") }
    }

    private fun assertThrows(block: () -> Unit) {
        try {
            block()
        } catch (_: IllegalArgumentException) {
            return
        }
        fail("expected IllegalArgumentException")
    }
}
