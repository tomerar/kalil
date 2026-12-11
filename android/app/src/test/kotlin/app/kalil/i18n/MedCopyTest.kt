package app.kalil.i18n

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * 016 T735 (copy §L, plan §7, A-14, D-80 + D-120): the medication area's words never advise. Every medication string
 * (`med_*`, `medx_*`, the journal's `change_med_*`, the area's name and the summary heading), in Hebrew and English,
 * holds none of the banned words; the one exception is „מתי לפנות לעזרה“ (`med_help_*` / `medx_help_*`), which quotes
 * the leaflets. „לא חובה“ (optional) is allowed. And every key copy.md lists exists in both languages.
 */
class MedCopyTest {
    private val res = File("src/main/res")
    private val entry = Regex("""<(string|plurals)\s+name="([^"]+)"[^>]*>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)

    private fun values(dir: String): Map<String, String> =
        entry.findAll(File(res, "$dir/strings.xml").readText()).associate { it.groupValues[2] to it.groupValues[3] }

    private val medicalPrefixes = listOf("med_", "medx_", "change_med_")
    private val medicalKeys = setOf("area_med", "sum_h_medications")

    private fun medical(key: String) = medicalPrefixes.any { key.startsWith(it) } || key in medicalKeys

    private fun quotesLeaflet(key: String) = key.startsWith("med_help_") || key.startsWith("medx_help_")

    /** Copy §L (+ „שכחת“, copy.md's voice rule). */
    private val bannedHe = listOf(
        "חובה",
        "אסור",
        "דלג על",
        "קח עוד",
        "מנה כפולה",
        "החמצת",
        "פספסת",
        "שכחת",
        "נמוך מדי",
        "גבוה מדי",
        "יעיל",
        "לא יעיל",
        "טיפולית",
    )
    private val bannedEn =
        listOf("must", "skip your", "double", "missed", "too low", "too high", "effective", "therapeutic")

    private fun hits(dir: String, banned: List<String>, word: (String) -> Regex): List<String> =
        values(dir).filter { (key, _) -> medical(key) && !quotesLeaflet(key) }.flatMap { (key, text) ->
            val plain = text.replace("לא חובה", "")
            banned.filter { word(it).containsMatchIn(plain) }.map { "$key: „$it“ in $text" }
        }

    @Test
    fun `F95_E2 T735 copy L - no medication string in Hebrew holds a banned word`() {
        val he = values("values-iw").keys.filter(::medical)
        assertThat(he.size).isGreaterThan(MIN_KEYS)
        assertWithMessage("Hebrew medication strings with banned words")
            .that(hits("values-iw", bannedHe) { Regex(Regex.escape(it)) }).isEmpty()
    }

    @Test
    fun `F95_E2 T735 copy L - no medication string in English holds a banned word`() {
        assertWithMessage("English medication strings with banned words")
            .that(hits("values", bannedEn) { Regex("""(?i)\b${Regex.escape(it)}\b""") }).isEmpty()
    }

    @Test
    fun `T735 the banned-words scan does catch a banned word - the check itself is real`() {
        val he = Regex(Regex.escape("מנה כפולה"))
        val en = Regex("""(?i)\b${Regex.escape("missed")}\b""")
        assertThat(he.containsMatchIn("אפשר לקחת מנה כפולה")).isTrue()
        assertThat(en.containsMatchIn("If you Missed a dose")).isTrue()
        assertThat(en.containsMatchIn("dismissed")).isFalse()
    }

    @Test
    fun `T735 A-14 - the not-taken words say „if a dose was not taken“, never „missed“`() {
        val en = values("values")
        val he = values("values-iw")
        assertThat(en["medx_instr_none"]).contains("if a dose was not taken")
        assertThat(he["medx_instr_none"]).doesNotContain("החמצ")
    }

    /**
     * Every `med*_` key in copy.md's tables exists in both languages (a string or a plurals). Not separate keys, on
     * purpose: `medx_undo` (the app's one `action_undo`, „בטל“) and `medx_hero_a11y_between` (the ring says the day
     * and the hero's own lines say the rest; T730a).
     */
    @Test
    fun `T735 every copy_md key is in Hebrew and English`() {
        val row = Regex("""^\|\s*`?(medx?_[A-Za-z0-9_]+)`?\s*\|""")
        val copy = File("../../specs/016-medication-area/copy.md").readLines().mapNotNull { row.find(it)?.groupValues }
            .map { it[1] }.toSet()
        val reused = setOf("medx_undo", "medx_hero_a11y_between")
        val he = values("values-iw").keys
        val en = values("values").keys
        assertThat(copy.size).isGreaterThan(MIN_KEYS)
        assertWithMessage("copy.md keys missing in Hebrew").that(copy - reused - he).isEmpty()
        assertWithMessage("copy.md keys missing in English").that(copy - reused - en).isEmpty()
        assertWithMessage("action_undo exists").that(en).contains("action_undo")
    }

    /** T735: a feminine symptom takes the feminine severity word in Hebrew („בחילה (קלה)“); English has no gender. */
    @Test
    fun `T735 the feminine symptoms and their severity words`() {
        val bool = Regex("""<bool name="med_sym_f_(\w+)">(true|false)</bool>""")

        fun feminine(dir: String) = bool.findAll(File(res, "$dir/bools.xml").readText())
            .filter { it.groupValues[2] == "true" }.map { it.groupValues[1] }.toSet()
        assertThat(feminine("values-iw")).containsExactly(
            "NAUSEA",
            "CONSTIPATION",
            "VOMITING",
            "HEARTBURN",
            "FATIGUE",
            "BLOATING",
            "DIZZINESS",
        )
        assertThat(feminine("values")).isEmpty()
        val he = values("values-iw")
        assertThat(listOf("MILD", "MODERATE", "SEVERE").map { he["med_sev_f_$it"] })
            .containsExactly("קלה", "בינונית", "חזקה").inOrder()
        val en = values("values")
        listOf("MILD", "MODERATE", "SEVERE").forEach { assertThat(en["med_sev_f_$it"]).isEqualTo(en["med_sev_$it"]) }
    }

    private companion object {
        const val MIN_KEYS = 100
    }
}
