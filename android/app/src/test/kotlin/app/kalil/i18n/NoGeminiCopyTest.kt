package app.kalil.i18n

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 003 T355 (D-52): food recognition is Claude's job now — no UI text may still send the owner to Gemini
 * (English or Hebrew, in any spelling). Pure file check, like [StringParityTest].
 */
class NoGeminiCopyTest {
    private val forbidden = Regex("gemini|ג[׳']?מיני|גמיני|ג׳ימיני", RegexOption.IGNORE_CASE)

    @Test
    fun noUiStringMentionsGemini() {
        listOf("values", "values-iw").forEach { dir ->
            val lines = File("src/main/res/$dir/strings.xml").readLines()
                .filter { it.contains("<string") || it.contains("<item") }
                .filter { forbidden.containsMatchIn(it) }
            assertWithMessage("$dir/strings.xml mentions Gemini").that(lines).isEmpty()
        }
    }

    @Test
    fun theRuleCatchesEverySpelling() {
        listOf("Google Gemini", "GEMINI", "ג׳מיני", "ג'מיני", "גמיני").forEach {
            assertWithMessage(it).that(forbidden.containsMatchIn(it)).isTrue()
        }
    }
}
