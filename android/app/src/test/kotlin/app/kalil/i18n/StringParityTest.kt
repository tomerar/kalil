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

    /** A stray "%" in a formatted string crashes String.format at runtime ("1% of" → "% o"). */
    @Test
    fun everyFormattedStringFormatsWithDummyArguments() {
        val failures = mutableListOf<String>()
        for (dir in listOf("values", "values-iw")) {
            rawTexts(dir).forEach { (key, text) ->
                val holders = placeholders(text)
                if (holders.isEmpty()) return@forEach
                // Positional: a Hebrew "two" form may skip %2$d („שני פריטים“, 014 A-13) — the app still passes it.
                val byIndex = holders.associateBy { it.substringBefore('$').drop(1).toIntOrNull() ?: 0 }
                val args = if (byIndex.keys.all { it > 0 }) {
                    (1..byIndex.keys.max()).map<Int, Any> { i -> if (byIndex[i]?.last() == 'd') 1 else "x" }
                } else {
                    holders.sortedBy { it.substringBefore('$').drop(1).toIntOrNull() ?: 0 }
                        .map<String, Any> { if (it.last() == 'd') 1 else "x" }
                }.toTypedArray()
                runCatching { String.format(java.util.Locale.ROOT, text.replace("\\'", "'"), *args) }
                    .onFailure { failures += "$dir/$key: ${it.message}" }
            }
        }
        assertWithMessage("strings that crash when formatted").that(failures).isEmpty()
    }

    private fun rawTexts(dir: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        File(res, dir).listFiles { f -> f.name.endsWith(".xml") }.orEmpty().forEach { file ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            listOf("string", "item").forEach { tag ->
                val nodes = doc.getElementsByTagName(tag)
                (0 until nodes.length).map { nodes.item(it) as Element }.forEach { el ->
                    val name = el.getAttribute("name").ifEmpty {
                        (el.parentNode as Element).getAttribute("name") + "/" +
                            el.getAttribute("quantity")
                    }
                    out += name to el.textContent
                }
            }
        }
        return out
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
            val root = doc.documentElement.takeIf { it.tagName == "resources" } ?: continue
            val children = root.childNodes
            (0 until children.length)
                .mapNotNull { children.item(it) as? Element }
                .filter { it.getAttribute("translatable") != "false" }
                .forEach { el -> entry(el)?.let { (key, value) -> out[key] = value } }
        }
        return out
    }

    private fun entry(el: Element): Pair<String, List<String>>? {
        val name = el.getAttribute("name")
        return when (el.tagName) {
            "string" -> "string/$name" to placeholders(el.textContent)
            "plurals" -> {
                val items = el.getElementsByTagName("item")
                "plurals/$name" to (0 until items.length).flatMap { placeholders(items.item(it).textContent) }
                    .distinct().sorted()
            }
            "string-array" -> "array/$name" to listOf(el.getElementsByTagName("item").length.toString())
            else -> null
        }
    }

    private fun placeholders(text: String): List<String> =
        Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]").findAll(text)
            .map { it.value }.filter { it != "%%" }.distinct().sorted().toList()
}
