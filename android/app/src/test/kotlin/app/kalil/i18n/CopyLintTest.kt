package app.kalil.i18n

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 003 FR-E12 (P3, P7): user-facing copy stays plain. Fails the build on the old brand spelling, developer
 * paths and jargon in Hebrew, and on bare quotes that aapt silently strips (U-S-14).
 */
class CopyLintTest {
    private val res = File("src/main/res")
    private val entry = Regex("""<(string|item)([^>]*)>([^<]*)</\1>""")

    /** Brand and product names the owner sees on other screens (Google's page says "Create API key"). */
    private val allowed = listOf(
        "Create API key",
        "Health Connect",
        "GitHub",
        "Google",
        "Claude",
        "OnePlus",
        "AIza",
        "Documents/Kalil",
        "„Kalil“",
        "„Generate token“", // the exact label of GitHub's button he taps (re-audit R-04)
    )

    private fun values(dir: String): List<Pair<String, String>> =
        entry.findAll(File(res, "$dir/strings.xml").readText()).map { it.groupValues[2] to it.groupValues[3] }.toList()

    @Test
    fun `F31_G1 F31_B1 Hebrew - one brand name, no developer paths, no jargon`() {
        // T475 (A-5): "kalil-meal" is a folder name, not a word the owner should see. A plain literal, no regex:
        // "kalil-data" is the real name of his GitHub repository and stays.
        val forbidden =
            listOf("כליל", "Kalil", "ops/", ".md", "API", "token", "טוקן", "Token", "סנכרון", "kalil-meal")
        val bad = values("values-iw").filter { (_, text) ->
            val stripped = allowed.fold(text) { t, ok -> t.replace(ok, "") }
            forbidden.any { it in stripped }
        }
        assertWithMessage("Hebrew strings with jargon, paths or the old brand spelling").that(bad).isEmpty()
    }

    @Test
    fun `English - no developer paths`() {
        val bad = values("values").filter { (_, text) -> "ops/" in text || Regex("""\w\.md\b""").containsMatchIn(text) }
        assertWithMessage("English strings with developer paths").that(bad).isEmpty()
    }

    @Test
    fun `R3-08 P7 Hebrew quote marks are „…“ - never gershayim ״…״ around a word`() {
        // Gershayim belong inside an abbreviation, always after a Hebrew letter (קק״ל, ק״ג, מ״ל); one anywhere else
        // opens or closes a quoted word. (A plain ״[^״]+״ would also flag "קק״ל … קק״ל" in one string.)
        val quoteMark = Regex("""(?<![\u05D0-\u05EA])״""")
        val bad = values("values-iw").filter { (_, text) -> quoteMark.containsMatchIn(text) }
        assertWithMessage("Hebrew strings with gershayim as quote marks (use „…“)").that(bad).isEmpty()
    }

    @Test
    fun `no bare quotes - aapt would strip them (use „…“ in Hebrew, “…” in English, or a backslash)`() {
        val bare = Regex("""(?<!\\)"""")
        val bad = (values("values") + values("values-iw")).filter { (_, text) ->
            val wholeQuoted =
                text.length >= 2 && text.startsWith("\"") && text.endsWith("\"") && text.count { it == '"' } == 2
            !wholeQuoted && bare.containsMatchIn(text)
        }
        assertWithMessage("strings with quotes aapt strips").that(bad).isEmpty()
    }

    /**
     * 007 FR-M28 / A-28: one name per thing on the food-logging screens — the old variants are gone („ידני“ as a whole
     * string value; the others anywhere in a value).
     */
    @Test
    fun `F40_U1 FR-M28 Hebrew - none of the banned name variants`() {
        val banned = listOf("המאכלים שלך", "הוספה ידנית", "מתחשק לך לנשנש", "בא לך לנשנש", "מהאחרונים / חיפוש")
        val he = values("values-iw")
        val bad = he.filter { (_, text) -> text.trim() == "ידני" || banned.any { it in text } }
        assertWithMessage("Hebrew strings with an old name (FR-M28)").that(bad).isEmpty()
    }

    @Test
    fun `F40_U1 FR-M28 the one names are there in both languages`() {
        val he = values("values-iw").map { it.second }
        val en = values("values").map { it.second }
        listOf("הזנה ידנית", "הוספת מזון", "בא לי לנשנש", "כמו אתמול", "רשום כמו אתמול").forEach { name ->
            assertWithMessage("he: $name").that(he).contains(name)
        }
        listOf("Manual entry", "Add food", "I want a snack", "Same as yesterday", "My foods").forEach { name ->
            assertWithMessage("en: $name").that(en).contains(name)
        }
    }
}
