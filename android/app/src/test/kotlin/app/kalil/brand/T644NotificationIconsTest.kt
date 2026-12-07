package app.kalil.brand

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 013 T644 (FR-B02, A-27, placement-map.md §3): the source holds exactly the 21 `setSmallIcon` calls of the map.
 * The 4 medication calls (2 main, 2 public) use `ic_stat_plain`; every other call and the quick-settings tile use
 * `ic_stat_kalil`; nothing else in the app names `ic_stat_plain`. The running notifications are checked by
 * `F71MedicationGlyphTest`.
 */
class T644NotificationIconsTest {
    private val root = File("src/main")
    private val sources = File(root, "kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    private val call = Regex("""setSmallIcon\(\s*R\.drawable\.(\w+)\s*\)""")

    private fun calls(): Map<String, List<String>> = sources.associate { f ->
        f.name to call.findAll(f.readText()).map { it.groupValues[1] }.toList()
    }.filterValues { it.isNotEmpty() }

    @Test
    fun `A-27 the 4 medication calls use the plain glyph and every other call the bubble glyph`() {
        val all = calls()
        assertThat(all.values.sumOf { it.size }).isEqualTo(21)
        assertThat(all.keys).hasSize(11)
        assertThat(all.getValue("MedActionReceiver.kt")).containsExactly("ic_stat_plain", "ic_stat_plain")
        assertThat(all.getValue("MedAlarmPlanner.kt")).containsExactly("ic_stat_plain", "ic_stat_plain")
        all.filterKeys { it !in MEDICATION }.forEach { (file, icons) ->
            assertWithMessage(file).that(icons.toSet()).containsExactly("ic_stat_kalil")
        }
        // Every small icon is set through the literal call above — no icon passed in a variable.
        sources.forEach { f ->
            val loose = Regex("""setSmallIcon\((?!\s*R\.drawable\.)""").containsMatchIn(f.readText())
            assertWithMessage("${f.name} sets a small icon indirectly").that(loose).isFalse()
        }
    }

    @Test
    fun `A-27 nothing outside the medication notifications names ic_stat_plain, the tile keeps the bubble glyph`() {
        val users = root.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .filter { it.readText().contains("ic_stat_plain") }
            .map { it.name }.toSet()
        assertThat(users).containsExactlyElementsIn(MEDICATION)
        val manifest = File(root, "AndroidManifest.xml").readText()
        val tile = Regex("""android:icon="@drawable/(\w+)"""").findAll(manifest).map { it.groupValues[1] }.toList()
        assertThat(tile).containsExactly("ic_stat_kalil")
    }

    private companion object {
        val MEDICATION = setOf("MedActionReceiver.kt", "MedAlarmPlanner.kt")
    }
}
