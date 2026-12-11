package app.kalil.i18n

import com.google.common.truth.Truth.assertThat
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

    /**
     * 008 FR-E72, A-13 (R46, R47): no streak-loss words, no compensation advice, no "big day" — in either language.
     * „ברצף“ alone stays (the fasting and workout counts say "in a row"); only a loss word with it is banned.
     */
    @Test
    fun `F44_U1 FR-E72 A-13 no loss words, no compensation advice, no big day`() {
        val he = listOf("נשבר", "איבדת", "מתחיל מחדש", "מתחילים מחדש", "תאכל פחות", "לאכול פחות היום", "יום גדול")
        val en =
            listOf("streak lost", "lost your streak", "start over", "broke", "make up for", "big day", "eat less today")
        val badHe = values("values-iw").filter { (_, text) -> he.any { it in text } }
        val badEn = values("values").filter { (_, text) -> en.any { it in text.lowercase() } }
        assertWithMessage("Hebrew strings with loss words or compensation advice").that(badHe).isEmpty()
        assertWithMessage("English strings with loss words or compensation advice").that(badEn).isEmpty()
    }

    /** 008 FR-E80 (P7): the retired names are gone and the one names of 008 are there, in both languages. */
    @Test
    fun `F45_U1 FR-E80 retired badges and streak copy gone - the 008 names there`() {
        val he = values("values-iw").map { it.second }
        val en = values("values").map { it.second }
        val retiredHe = listOf("ממתין לניתוח", "להזנה ידנית", "ימים ברצף", "הקפאת רצף")
        val retiredEn = listOf("Waiting for analysis", "-day streak", "Streak freeze", "Your streak")
        assertWithMessage("retired Hebrew names").that(he.filter { t -> retiredHe.any { it in t } }).isEmpty()
        assertWithMessage("retired English names").that(en.filter { t -> retiredEn.any { it in t } }).isEmpty()
        listOf(
            "לסגור את היום",
            "היום סגור",
            "סגור כחלקי",
            "לא אכלתי",
            "ממתין לפרטים",
            "תמונות ממתינות",
            "ימים עם רישום",
        ).forEach { name -> assertWithMessage("he: $name").that(he.any { name in it }).isTrue() }
        listOf(
            "Close the day",
            "Day closed",
            "Close as partial",
            "Needs details",
            "Waiting photos",
            "Days logged",
        ).forEach { name -> assertWithMessage("en: $name").that(en.any { name in it }).isTrue() }
    }

    /** T555 D8-07/D8-08: the exact FR-E80 en labels, and the FR-E71 partial answer with its reason, both languages. */
    @Test
    fun `F45_U3 FR-E80 en labels and the FR-E71 partial ending`() {
        val name = Regex("""name="([^"]+)"""")

        fun byName(dir: String) = values(dir).mapNotNull { (attrs, text) ->
            name.find(attrs)?.groupValues?.get(1)?.let { it to text.replace("\\'", "'") }
        }.toMap()
        val he = byName("values-iw")
        val en = byName("values")
        assertWithMessage("en close_day_didnt_eat").that(en["close_day_didnt_eat"]).isEqualTo("I didn't eat")
        assertWithMessage("en close_day_close").that(en["close_day_close"]).isEqualTo("Close the day")
        listOf("close_day_closed_partial").forEach { key ->
            assertWithMessage("he $key").that(he[key]).isEqualTo("נסגר כחלקי — לא נכנס לחישוב היעד")
            assertWithMessage("en $key").that(en[key]).isEqualTo("Closed as partial — it won't be used for your target")
        }
    }

    /**
     * 009 FR-RX71 (P13, the red line): no dose advice, no clearance for exercise, no cause linked to the medication,
     * no praise for eating little, no "missed" — in either language — and no milligrams in Kalil's own words.
     */
    @Test
    fun `F47_U1 FR-RX71 the red line - banned phrases and no mg in either language`() {
        val he = listOf(
            "מומלץ להעלות",
            "מומלץ להוריד",
            "להעלות מינון",
            "להוריד מינון",
            "הפסק את התרופה",
            "דלג על המנה",
            "קח מנה כפולה",
            "מנה כפולה",
            "מותר לך להתאמן",
            "זה בגלל התרופה",
            "כל הכבוד שאכלת מעט",
            "פספסת",
            "החמצת",
        )
        val en = listOf(
            "increase your dose",
            "lower your dose",
            "reduce your dose",
            "stop taking",
            "skip your dose",
            "double dose",
            "you are cleared",
            "you're cleared",
            "safe to exercise",
            "caused by your medication",
            "great job eating less",
            "missed",
        )
        val mg = Regex("""(?i)(?<![a-z])mg(?![a-z])|מ״ג|מ"ג""")
        // 016 D-120 (amends D-80, T732): the estimated level and its „איך חישבתי“ name mg — only these keys; every
        // other string keeps the 1.8 rule. The banned phrases apply to all of them. T734c: the form's own mg field
        // (copy §K, FR-MA104); the backfill question takes its amount through medx_mg_value.
        val mgKeys = setOf("medx_need_mg", "medx_unit_mg", "medx_mg_value", "medx_how_level_in", "medx_dose_mg")
            .map { "\"$it\"" }
        val badHe = values("values-iw").filter { (key, text) ->
            he.any { it in text } || (mgKeys.none { it in key } && mg.containsMatchIn(text))
        }
        val badEn = values("values").filter { (key, text) ->
            en.any { it in text.lowercase() } || (mgKeys.none { it in key } && mg.containsMatchIn(text))
        }
        assertWithMessage("Hebrew strings over the red line (FR-RX71)").that(badHe).isEmpty()
        assertWithMessage("English strings over the red line (FR-RX71)").that(badEn).isEmpty()
    }

    /** 009 FR-RX72 (P7): the module's one names are there, in both languages. */
    @Test
    fun `F47_U1 FR-RX72 the module's names in both languages`() {
        val he = values("values-iw").map { it.second }
        val en = values("values").map { it.second.replace("\\'", "'") }
        listOf(
            "נלקח",
            "לקחתי",
            "לא לקחתי",
            "עוד לא סומן",
            "איך אתה מרגיש?",
            "מתי לפנות לעזרה",
            "סיכום לביקור",
            "משימות רפואיות",
            "הליכה השבוע",
            "כפי שנרשם",
        ).forEach { name -> assertWithMessage("Hebrew name „$name“").that(he.any { name in it }).isTrue() }
        listOf(
            "Taken",
            "I took it",
            "I didn't take it",
            "Not marked yet",
            "How are you feeling?",
            "When to get help",
            "Summary for your visit",
            "Medical tasks",
            "Walking this week",
            "as prescribed",
        ).forEach { name -> assertWithMessage("English name \"$name\"").that(en.any { name in it }).isTrue() }
        // D9-06: the names that are a label of their own are checked on that key, not found in any sentence.
        val name = Regex("""name="([^"]+)"""")

        fun byKey(dir: String) = values(dir).mapNotNull { (attrs, text) ->
            name.find(attrs)?.let { it.groupValues[1] to text }
        }.toMap()
        val heKeys = byKey("values-iw")
        val enKeys = byKey("values")
        // 016 T734d: the 1.8 keys left with the 1.8 screen; the area's pill and the feel sheet carry the same names.
        assertThat(heKeys["medx_pp_feel"]).isEqualTo("איך אתה מרגיש?")
        assertThat(enKeys["medx_pp_feel"]).isEqualTo("How are you feeling?")
        assertThat(enKeys["medx_feel_title"]).isEqualTo("How are you feeling today?")
    }

    @Test
    fun `T613 011 copy - change copy is calm in both languages, and no swipe-to-delete tips are left`() {
        val name = Regex("""name="([^"]+)"""")
        val prefixes = listOf("change_", "changes_", "day_locked_", "moved_", "coach_", "next_", "area_", "more_")

        fun ours(dir: String) = values(dir).filter { (attrs, _) ->
            val key = name.find(attrs)?.groupValues?.get(1).orEmpty()
            prefixes.any { key.startsWith(it) }
        }
        val he = listOf("אופס", "טעות", "בטעות", "שים לב")
        val en = listOf("oops", "mistake", "careful")
        assertThat(ours("values-iw").filter { (_, text) -> he.any { it in text } }).isEmpty()
        assertThat(ours("values").filter { (_, text) -> en.any { text.contains(it, ignoreCase = true) } }).isEmpty()
        // copy.md › Removed strings: the swipe hints went with the gesture (FR-H50).
        val swipeKeys = values("values").mapNotNull { (attrs, _) -> name.find(attrs)?.groupValues?.get(1) }
            .filter { "swipe" in it || "gesture" in it }
        assertThat(swipeKeys).isEmpty()
    }

    /**
     * P5-12 (BUG-088): the calm-copy words are checked on every Hebrew key, not only 011's prefixes — „טעות הקלדה“
     * in the weigh-in warning slipped past. A word counts with a one-letter prefix („בטעות“, „ושים לב“), not inside
     * another word („ישים לב“ = "will notice").
     */
    @Test
    fun `BUG-088 P5-12 no oops, mistake or careful in any Hebrew string`() {
        val name = Regex("""name="([^"]+)"""")
        val banned = listOf("אופס", "טעות", "שים לב").map { Regex("(?<![\\u05D0-\\u05EA])[בהולמשכ]?$it") }
        val bad = values("values-iw").filter { (_, text) -> banned.any { it.containsMatchIn(text) } }
            .map { (attrs, text) -> name.find(attrs)?.groupValues?.get(1) to text }
        assertWithMessage("Hebrew strings with a judging word").that(bad).isEmpty()
    }

    /** D191-12 (BUG-099): BUG-088 reworded the weigh-in warning in Hebrew only — English says the same, no "typo". */
    @Test
    fun `BUG-099 D191-12 the English weigh-in warning matches the Hebrew - no typo`() {
        val name = Regex("""name="([^"]+)"""")
        val keys = setOf("weight_unusual", "weigh_unusual_text")
        val bad = values("values").map { (attrs, text) -> name.find(attrs)?.groupValues?.get(1) to text }
            .filter { (key, text) -> key in keys && text.contains("typo", ignoreCase = true) }
        assertWithMessage("English weigh-in strings that still say typo").that(bad).isEmpty()
    }

    /**
     * 012 F70 U1 (FR-W71, A-23): a stranger on the recovery screen reads what happened, that nothing was deleted and
     * what to do — word for word as copy.md › Corrupt database, in both languages, with no blame or alarm words.
     */
    @Test
    fun `F70_U1 FR-W71 the recovery screen's copy is copy_md word for word, calm, and says nothing was deleted`() {
        val name = Regex("""name="([^"]+)"""")

        fun corrupt(dir: String) = values(dir).mapNotNull { (attrs, text) ->
            val key = name.find(attrs)?.groupValues?.get(1).orEmpty()
            (key to text.replace("\\'", "'")).takeIf { key.startsWith("corrupt_") }
        }.toMap()
        val row = Regex("""^\| (corrupt_\w+) \| (.+?) \| (.+?) \|$""")
        val copy = File("../../specs/012-watch-and-finish/copy.md").readLines().mapNotNull { row.find(it) }
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }
        val en = corrupt("values")
        val he = corrupt("values-iw")
        assertThat(copy).isNotEmpty()
        assertThat(en.keys).containsExactlyElementsIn(copy.keys)
        assertThat(he.keys).containsExactlyElementsIn(copy.keys)
        copy.forEach { (key, texts) ->
            assertWithMessage("en $key").that(en[key]).isEqualTo(texts.first)
            assertWithMessage("he $key").that(he[key]).isEqualTo(texts.second)
        }
        assertThat(en["corrupt_body"]).contains("nothing was deleted")
        assertThat(he["corrupt_body"]).contains("שום דבר לא נמחק")
        val alarm = listOf("error", "oops", "mistake", "fault", "corrupt", "lost", "שגיאה", "אופס", "טעות", "אבד")
        assertThat((en.values + he.values).filter { text -> alarm.any { text.contains(it, ignoreCase = true) } })
            .isEmpty()
    }

    /**
     * 013 T646 FR-C02 / A-8: the activity examples, the hint line and the early-weeks reason are copy.md word for word
     * (013 copy.md columns: key | he | en); `reason_early_weeks` is the text of `calc_early`.
     */
    @Test
    fun `F74_U1 T646 FR-C02 A-8 activity examples, hint and early-weeks reason are 013 copy_md word for word`() {
        val name = Regex("""name="([^"]+)"""")

        fun strings(dir: String) = values(dir).associate { (attrs, text) ->
            name.find(attrs)?.groupValues?.get(1).orEmpty() to text.replace("\\'", "'")
        }
        val row = Regex("""^\| (\w+) \| (.+?) \| (.+?) \|$""")
        val copy = File("../../specs/013-bubble-brand/copy.md").readLines().mapNotNull { row.find(it) }
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }
        val en = strings("values")
        val he = strings("values-iw")
        val keys = listOf("act_sedentary", "act_light", "act_moderate", "act_active", "act_hint") +
            listOf("activity_sedentary", "activity_light", "activity_moderate", "activity_active")
        (keys.map { it to it } + ("reason_early_weeks" to "calc_early")).forEach { (key, source) ->
            val (hebrew, english) = copy.getValue(source)
            assertWithMessage("he $key").that(he[key]).isEqualTo(hebrew)
            assertWithMessage("en $key").that(en[key]).isEqualTo(english)
        }
        // DS-16: one name per level everywhere — „איך קליל מחשב“ uses the onboarding label, without its examples.
        listOf("sedentary", "light", "moderate", "active").forEach { level ->
            assertWithMessage(
                "he $level",
            ).that(he["activity_$level"]).isEqualTo(he["act_$level"]?.substringBefore(" — "))
            assertWithMessage(
                "en $level",
            ).that(en["activity_$level"]).isEqualTo(en["act_$level"]?.substringBefore(" — "))
        }
    }

    /**
     * BUG-127 (design review DS-1, S2; design-system §11): a number range in Hebrew text — „07:00–23:00“, „3–5“ — reads
     * backwards („23:00–07:00“) unless it sits in a left-to-right isolate (LRI…PDI, or FSI…PDI). Every digit–digit
     * range in values-iw must be inside one.
     */
    @Test
    fun `BUG-127 DS-1 every Hebrew number range is bidi-isolated`() {
        val name = Regex("""name="([^"]+)"""")
        val isolated = Regex("""[\u2066\u2068][^\u2069]*\u2069""")
        val range = Regex("""\d[\s\u00A0]*[–\-—][\s\u00A0]*\d""")
        val bad = values("values-iw").filter { (_, text) -> range.containsMatchIn(isolated.replace(text, "")) }
            .map { (attrs, text) -> name.find(attrs)?.groupValues?.get(1) to text }
        assertWithMessage("Hebrew strings with a number range outside an isolate").that(bad).isEmpty()
        // The rule itself: an isolated range passes, a bare one fails.
        assertThat(range.containsMatchIn(isolated.replace("כל שעה, \u206607:00–23:00\u2069.", ""))).isFalse()
        assertThat(range.containsMatchIn("אימון 3–5 פעמים")).isTrue()
    }

    /**
     * DS-22: the English strings 013 added use typographic ’ and “…” like the older ones („isn’t“) — never a straight '
     * or " (in copy.md §1–§6 or in values/).
     */
    @Test
    fun `DS-22 013 English strings use typographic apostrophes and quotes`() {
        val name = Regex("""name="([^"]+)"""")
        val row = Regex("""^\| (\w+) \| (.+?) \| (.+?) \|$""")
        val copy = File("../../specs/013-bubble-brand/copy.md").readLines().mapNotNull { row.find(it) }
            .filter { it.groupValues[1] != "key" }.associate { it.groupValues[1] to it.groupValues[3] }
        assertThat(copy).isNotEmpty()
        assertWithMessage("013 copy.md English with a straight quote")
            .that(copy.filterValues { "'" in it || "\"" in it }).isEmpty()
        val alias = mapOf("safety_title" to "safety_check_title", "calc_early" to "reason_early_weeks")
        val ours = copy.keys.map { alias[it] ?: it }.toSet()
        val bad = values("values").mapNotNull { (attrs, text) -> name.find(attrs)?.groupValues?.get(1)?.to(text) }
            .filter { (key, text) -> key in ours && ("'" in text || "\"" in text) }
        assertWithMessage("013 English strings with a straight quote").that(bad).isEmpty()
    }

    /**
     * 013 T647 FR-C03 (copy.md §4, A-2, A-11, A-15): the safety check is copy.md word for word in both languages.
     * `safety_title` lives as `safety_check_title` (the backup copies own `safety_title`); `safety_journal` is gone
     * (A-2: nothing is journaled); `safety_back_to_loss` is A-11's text; `calc_link` is copy.md §2.
     */
    @Test
    fun `F75_U1 T647 FR-C03 A-2 A-11 the safety check copy is copy_md word for word, calm, no journal label`() {
        val name = Regex("""name="([^"]+)"""")

        fun strings(dir: String) = values(dir).associate { (attrs, text) ->
            name.find(attrs)?.groupValues?.get(1).orEmpty() to text.replace("\\'", "'")
        }
        val row = Regex("""^\| (\w+) \| (.+?) \| (.+?) \|$""")
        val copy = File("../../specs/013-bubble-brand/copy.md").readLines().mapNotNull { row.find(it) }
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }
        val en = strings("values")
        val he = strings("values-iw")
        val keys = copy.keys.filter { it.startsWith("safety_") && it != "safety_journal" }
        // 21 + T651 (review R-2 `safety_manual_off`, R-14 `safety_failed`, copy.md §4) + T651 B (design review DS-7
        // `safety_card_start`, DS-13 `safety_applied_title` and the three `safety_row_*`).
        assertThat(keys).hasSize(28)
        val value = Regex("""\{(protein|kcal|change)\}""")
        (keys.map { (if (it == "safety_title") "safety_check_title" else it) to it } + ("calc_link" to "calc_link"))
            .forEach { (key, source) ->
                val (hebrew, english) = copy.getValue(source)
                assertWithMessage("he $key").that(he[key]).isEqualTo(hebrew.replace(value) { "%1\$s" })
                assertWithMessage("en $key").that(en[key]).isEqualTo(english.replace(value) { "%1\$s" })
            }
        assertThat(he["safety_back_to_loss"]).isEqualTo("חזרה לירידה במשקל")
        assertThat(en["safety_back_to_loss"]).isEqualTo("Back to losing weight")
        assertThat(he).doesNotContainKey("safety_journal")
        assertThat(en).doesNotContainKey("safety_journal")
        val safety = (he + en.mapKeys { "en_" + it.key }).filterKeys { it.contains("safety_") && it != "safety_title" }
        safety.forEach { (key, text) ->
            listOf("אופס", "טעות", "בטעות", "שים לב", "must", "should", "wrong", "oops").forEach {
                assertWithMessage("$key: $it").that(text.contains(it, ignoreCase = true)).isFalse()
            }
        }
    }

    /**
     * 013 T648 FR-I01 (copy.md §1–§2, A-7, A-10, A-26, A-30): About and „איך קליל מחשב“ are copy.md word for word in
     * both languages; `{x}` values become `%n$s` in their order; `calc_early` lives as `reason_early_weeks` (T646).
     */
    @Test
    fun `T648 FR-I01 A-7 A-10 A-26 A-30 the about pages are copy_md word for word`() {
        val name = Regex("""name="([^"]+)"""")

        fun strings(dir: String) = values(dir).associate { (attrs, text) ->
            // A literal % is %% in a string with values (aapt formats it).
            name.find(attrs)?.groupValues?.get(1).orEmpty() to
                text.replace("\\'", "'").replace("\\\"", "\"").replace("%%", "%")
        }
        val row = Regex("""^\| (\w+) \| (.+?) \| (.+?) \|$""")
        val copy = File("../../specs/013-bubble-brand/copy.md").readLines().mapNotNull { row.find(it) }
            .associate { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) }
        val placeholder = Regex("""\{(\w+)\}""")

        fun positional(text: String): String {
            var n = 0
            return placeholder.replace(text) { "%${++n}\$s" }
        }
        val en = strings("values")
        val he = strings("values-iw")
        val keys = copy.keys.filter { it.startsWith("about_") || it.startsWith("calc_") }
        assertThat(
            keys,
        ).containsAtLeast("about_row", "calc_title", "calc_at_maintenance", "calc_learned", "calc_disclaimer")
        keys.forEach { source ->
            val key = if (source == "calc_early") "reason_early_weeks" else source
            val (hebrew, english) = copy.getValue(source)
            assertWithMessage("he $key").that(he[key]).isEqualTo(positional(hebrew))
            assertWithMessage("en $key").that(en[key]).isEqualTo(positional(english))
        }
        // A-30: Kalil is masculine; A-7: the data leaves only if he connects Claude himself.
        assertThat(he["calc_title"]).isEqualTo("איך קליל מחשב")
        assertThat(he["about_what_body"]).contains("ויוצאים מהם רק אם חיברת את Claude בעצמך")
        assertThat(he.values.filter { it.contains("קליל מחשבת") }).isEmpty()
    }

    /**
     * 013 T648 A-25 (R74, D-101): the app never claims dietitian approval until a licensed clinical dietitian signs the
     * Review in docs/nutrition-method.md — every string, every array item (What's new too) and the 013 copy.md. The
     * disclaimer ("talk to a doctor or dietitian") is not a claim.
     */
    @Test
    fun `T648 A-25 no dietitian approval claim in any string or in copy_md`() {
        val banned = listOf(
            "מאושר ע״י",
            "מאושר ע\"י",
            "מאושר ע'י",
            "מאושר על ידי",
            "באישור דיאטנ",
            "approved by",
            "dietitian-approved",
            "dietitian approved",
            "endorsed by",
        )

        fun claims(text: String) = banned.any { text.contains(it, ignoreCase = true) }
        val strings = (values("values") + values("values-iw")).map { it.second.replace("\\\"", "\"") }
        val copy = File("../../specs/013-bubble-brand/copy.md").readLines()
        assertWithMessage("strings that claim dietitian approval").that(strings.filter(::claims)).isEmpty()
        assertWithMessage("013 copy.md lines that claim dietitian approval").that(copy.filter(::claims)).isEmpty()
        // The rule catches every spelling, and the disclaimer stays allowed.
        assertThat(listOf("מאושר ע״י דיאטנים", "Dietitian-Approved", "APPROVED BY a dietitian").all(::claims)).isTrue()
        assertThat(
            strings,
        ).contains(
            "Based on published professional guidelines. Not medical advice; " +
                "with a medical condition, talk to a doctor or dietitian.",
        )
    }
}
