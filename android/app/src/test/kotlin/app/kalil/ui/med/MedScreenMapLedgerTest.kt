package app.kalil.ui.med

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 016 F97 R1 / SC-MA2: every row of `specs/016-medication-area/screen-map.md` names a test that exists, or a manual
 * case. A cited test is `` `Class` „words …“ ``: the class must exist under the test sources, and one of its test
 * names must contain the quoted words (the trailing „…“ cut). A renamed or removed test fails here, not silently.
 */
class MedScreenMapLedgerTest {
    private val repo = listOf(File("../.."), File("..")).first { File(it, "specs/016-medication-area").isDirectory }
    private val sources by lazy {
        listOf("android/app/src/test/kotlin", "android/core/src/test/kotlin")
            .flatMap { File(repo, it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
            .associateBy { it.nameWithoutExtension }
    }

    private fun rows(): List<Pair<Int, String>> =
        File(repo, "specs/016-medication-area/screen-map.md").readLines()
            .mapNotNull { line -> ROW.find(line)?.let { it.groupValues[1].toInt() to line.substringAfterLast(" | ") } }

    @Test
    fun `F97_R1 SC-MA2 every screen-map row names an existing test or a manual case`() {
        val rows = rows()
        assertThat(rows.map { it.first }).containsExactlyElementsIn(1..ROWS).inOrder()
        rows.forEach { (n, cell) ->
            val cited = CITE.findAll(cell).toList()
            assertWithMessage("row $n names a test or a manual case: $cell")
                .that(cited.isNotEmpty() || cell.contains("manual:")).isTrue()
            cited.forEach { m ->
                val cls = m.groupValues[1]
                val words = m.groupValues[2].removeSuffix("…").trim()
                val text = sources[cls]?.readText()
                assertWithMessage("row $n: $cls exists").that(text).isNotNull()
                val names = TEST_NAME.findAll(text!!).map { it.groupValues[1] }.toList()
                assertWithMessage("row $n: a test in $cls says „$words“").that(
                    names.any {
                        it.contains(words)
                    },
                ).isTrue()
            }
        }
    }

    @Test
    fun `F97_R1 the ledger catches a quote no test says`() {
        val cell = "`MedScreenMapLedgerTest` „no test has these words …“"
        val m = CITE.find(cell)!!
        val text = sources.getValue(m.groupValues[1]).readText()
        val words = m.groupValues[2].removeSuffix("…").trim()
        assertThat(TEST_NAME.findAll(text).any { it.groupValues[1].contains(words) }).isFalse()
    }

    private companion object {
        const val ROWS = 40
        val ROW = Regex("""^\| (\d+) \|""")
        val CITE = Regex("""`(\w+)` „([^“]+)“""")
        val TEST_NAME = Regex("""fun `([^`]+)`""")
    }
}
