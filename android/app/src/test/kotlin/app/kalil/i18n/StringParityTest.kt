package app.kalil.i18n

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * FR-070 / Constitution V: every string exists in English (values/) and Hebrew (values-iw/)
 * with the same placeholders, and every plural has the same quantities' placeholders.
 * Pure file parsing — no Android runtime needed.
 */
class StringParityTest {
    private val res = File("src/main/res")

    @Test
    fun englishAndHebrewHaveTheSameKeys() {
        val en = load("values")
        val he = load("values-iw")
        assertWithMessage("keys missing in values-iw/strings.xml").that(en.keys - he.keys).isEmpty()
        assertWithMessage("keys only in values-iw (not in English default)").that(he.keys - en.keys).isEmpty()
    }

    @Test
    fun placeholdersMatchPerKey() {
        val en = load("values")
        val he = load("values-iw")
        val mismatches = en.keys.intersect(he.keys).filter { en.getValue(it) != he.getValue(it) }
            .map { "$it: en=${en[it]} he=${he[it]}" }
        assertWithMessage("placeholder mismatches").that(mismatches).isEmpty()
    }

    @Test
    fun parserDetectsPlaceholders() {
        assertWithMessage("sanity").that(placeholders("%1\$d of %2\$s, 100%% done")).containsExactly("%1\$d", "%2\$s")
    }

    /** key → sorted placeholder set; plurals contribute one entry per key (union of items). */
    private fun load(dir: String): Map<String, List<String>> {
        val out = sortedMapOf<String, List<String>>()
        val files = File(res, dir).listFiles { f -> f.name.endsWith(".xml") }.orEmpty()
        for (file in files) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val root = doc.documentElement
            if (root.tagName != "resources") continue
            val children = root.childNodes
            for (i in 0 until children.length) {
                val el = children.item(i) as? Element ?: continue
                if (el.getAttribute("translatable") == "false") continue
                val name = el.getAttribute("name")
                when (el.tagName) {
                    "string" -> out["string/$name"] = placeholders(el.textContent)
                    "plurals" -> {
                        val items = el.getElementsByTagName("item")
                        val all = (0 until items.length).flatMap { placeholders(items.item(it).textContent) }
                        out["plurals/$name"] = all.distinct().sorted()
                    }
                    "string-array" -> out["array/$name"] = listOf(el.getElementsByTagName("item").length.toString())
                }
            }
        }
        return out
    }

    private fun placeholders(text: String): List<String> =
        Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]").findAll(text)
            .map { it.value }.filter { it != "%%" }.distinct().sorted().toList()
}
