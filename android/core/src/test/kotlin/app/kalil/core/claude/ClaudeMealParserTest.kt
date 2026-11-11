package app.kalil.core.claude

import app.kalil.core.food.DropReason
import app.kalil.core.model.MealSlot
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.io.File

/** 003 T350 (contracts/claude-meal-share.md): the SKILL.md examples are the fixtures, plus malformed cases. */
class ClaudeMealParserTest {
    private val skill = File("../../skills/kalil-meal/SKILL.md").readText()

    /** Every ```kalil block in SKILL.md, in order. */
    private val skillBlocks = Regex("```kalil\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
        .findAll(skill).map { it.groupValues[1] }.toList()

    private fun meal(text: String) = ClaudeMealParser.parse(text) as ClaudeMealParse.Meal

    @Test
    fun `every example block in SKILL_md parses into a meal`() {
        // DR-20: derived from the file, never a fixed count (the skill grows examples).
        assertThat(skillBlocks.size).isAtLeast(6) // the field template + apples, shakshuka, hummus, correction, latte
        skillBlocks.forEach { block ->
            val r = ClaudeMealParser.parse("```kalil\n$block```")
            assertThat(r).isInstanceOf(ClaudeMealParse.Meal::class.java)
            assertThat((r as ClaudeMealParse.Meal).dropped).isEmpty()
        }
    }

    @Test
    fun `G1 the apples example - one item, qty and unit kept, totals by the app, slot and time null`() {
        val m = meal("4 תפוחי Pink Lady בינוניים — כ-380 קק״ל, 2 ג׳ חלבון.\n\n```kalil\n${skillBlocks[1]}```")
        assertThat(m.items).hasSize(1)
        val apple = m.items.single()
        assertThat(apple.item.name).isEqualTo("תפוח Pink Lady")
        assertThat(apple.nameEn).isEqualTo("Pink Lady apple")
        assertThat(apple.qty).isEqualTo(4.0)
        assertThat(apple.unit).isEqualTo("piece")
        assertThat(apple.item.grams).isEqualTo(720.0)
        assertThat(apple.item.confidence).isEqualTo(0.85)
        assertThat(m.totalKcal).isEqualTo(380.0)
        assertThat(m.slot).isNull()
        assertThat(m.minuteOfDay).isNull()
        assertThat(m.hiddenFatLikely).isFalse()
        assertThat(m.notes).isEqualTo("4 תפוחים בינוניים באריזה")
    }

    @Test
    fun `G2 several items and hidden fat - shakshuka with bread`() {
        val m = meal("```kalil\n${skillBlocks[2]}```")
        assertThat(m.items.map { it.item.name }).containsExactly("שקשוקה", "לחם").inOrder()
        assertThat(m.totalKcal).isEqualTo(450.0)
        assertThat(m.hiddenFatLikely).isTrue()
    }

    @Test
    fun `a question without a block is NoBlock (Claude asked first)`() {
        val question = "רואה צלחת חומוס עם פיתה. מה יש מעל?\n1. רק קצת שמן\n2. טחינה\n3. בשר / פטריות"
        assertThat(ClaudeMealParser.parse(question)).isEqualTo(ClaudeMealParse.NoBlock)
        assertThat(ClaudeMealParser.parse("")).isEqualTo(ClaudeMealParse.NoBlock)
        assertThat(ClaudeMealParser.parse("לא רואה כאן אוכל — צלם את הצלחת")).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `the whole conversation shared - the last block wins (Claude's correction)`() {
        val chat = "```kalil\n${skillBlocks[1]}```\n\nהיו רק 2 תפוחים\n\nתוקן: 2 תפוחי Pink Lady — כ-190 קק״ל.\n\n" +
            "```kalil\n${skillBlocks[4]}```"
        val m = meal(chat)
        assertThat(m.items.single().qty).isEqualTo(2.0)
        assertThat(m.totalKcal).isEqualTo(190.0)
    }

    @Test
    fun `copied without the fence (rendered text) - raw JSON with kalil meal is found`() {
        val m = meal("4 תפוחים — כ-380 קק״ל.\n${skillBlocks[1].trim()}\nCopy")
        assertThat(m.items.single().item.kcal).isEqualTo(380.0)
        // A JSON object that isn't a kalil meal is ignored.
        assertThat(ClaudeMealParser.parse("""{"a":1} and {"kalil":"water","v":1}""")).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `smart quotes and trailing commas are tolerated, quotes inside text stay`() {
        val curly = "```kalil\n" +
            "{“kalil”:“meal”,“v”:1,“slot”:“dinner”,“time”:“20:15”,“items”:[{“name”:“פיתה”,“kcal”:250," +
            "“proteinG”:8,“carbsG”:50,“fatG”:1,“confidence”:0.8,},],}\n```"
        val m = meal(curly)
        assertThat(m.items.single().item.name).isEqualTo("פיתה")
        assertThat(m.slot).isEqualTo(MealSlot.DINNER)
        assertThat(m.minuteOfDay).isEqualTo(20 * 60 + 15)
        val quoted = """{"kalil":"meal","v":1,"items":[{"name":"עוגת \"שמרים\"","kcal":300,"proteinG":5,""" +
            """"carbsG":40,"fatG":13,"confidence":0.6}],"notes":"פרוסה, }"}"""
        assertThat(meal(quoted).items.single().item.name).isEqualTo("עוגת \"שמרים\"")
    }

    @Test
    fun `numbers sent as strings are read, missing required fields drop only that item`() {
        val text = """{"kalil":"meal","v":1,"items":[
            {"name":"אורז","kcal":"205","proteinG":"4","carbsG":"45","fatG":"0.4","confidence":"0.7"},
            {"name":"רוטב","kcal":120,"carbsG":5,"fatG":10,"confidence":0.5},
            {"kcal":50,"proteinG":1,"carbsG":10,"fatG":0,"confidence":0.5}]}"""
        val m = meal(text)
        assertThat(m.items.single().item.name).isEqualTo("אורז")
        assertThat(m.items.single().item.kcal).isEqualTo(205.0)
        assertThat(m.dropped.map { it.reason })
            .containsExactly(DropReason.NOT_A_NUMBER, DropReason.BLANK_NAME).inOrder()
    }

    @Test
    fun `validation - kcal out of range dropped, macro mismatch flagged, low confidence flagged`() {
        val text = """{"kalil":"meal","v":1,"items":[
            {"name":"ענק","kcal":9000,"proteinG":1,"carbsG":1,"fatG":1,"confidence":0.5},
            {"name":"מוזר","kcal":100,"proteinG":30,"carbsG":30,"fatG":10,"confidence":0.9},
            {"name":"ניחוש","kcal":100,"proteinG":5,"carbsG":15,"fatG":2,"confidence":0.3}]}"""
        val m = meal(text)
        assertThat(m.dropped.single().reason).isEqualTo(DropReason.KCAL_OUT_OF_RANGE)
        assertThat(m.items.map { it.lowConfidence }).containsExactly(true, true).inOrder()
    }

    @Test
    fun `bad shapes - not JSON, no items, newer version, unknown slot and bad time read as null`() {
        assertThat(ClaudeMealParser.parse("```kalil\n{\"kalil\":\"meal\",\"v\":1,\"items\":[{\"name\":\n```"))
            .isEqualTo(ClaudeMealParse.Invalid(ClaudeMealParse.Problem.NOT_JSON))
        assertThat(ClaudeMealParser.parse("""{"kalil":"meal","v":1,"items":[]}"""))
            .isEqualTo(ClaudeMealParse.Invalid(ClaudeMealParse.Problem.NO_ITEMS))
        val allBad = """{"kalil":"meal","v":1,"items":[{"name":"x","kcal":-5,"proteinG":0,"carbsG":0,"fatG":0,""" +
            """"confidence":0.5}]}"""
        assertThat(ClaudeMealParser.parse(allBad)).isEqualTo(ClaudeMealParse.Invalid(ClaudeMealParse.Problem.NO_ITEMS))
        assertThat(
            ClaudeMealParser.parse("""{"kalil":"meal","v":2,"items":[]}"""),
        ).isEqualTo(ClaudeMealParse.NewerVersion)
        val odd = meal(
            """{"kalil":"meal","items":[{"name":"תה","kcal":2,"proteinG":0,"carbsG":0,"fatG":0,"confidence":0.9}],""" +
                """"slot":"brunch","time":"25:99"}""",
        )
        assertThat(odd.slot).isNull()
        assertThat(odd.minuteOfDay).isNull()
        val egg = meal(
            """{"kalil":"meal","v":1,"time":"8:05","slot":"Breakfast","items":[""" +
                """{"name":"ביצה","kcal":72,"proteinG":6,"carbsG":0.4,"fatG":5,"confidence":0.9}]}""",
        )
        assertThat(egg.minuteOfDay).isEqualTo(8 * 60 + 5)
        assertThat(egg.slot).isEqualTo(MealSlot.BREAKFAST)
    }

    @Test
    fun `fingerprint - the same block shared twice is recognised, a corrected one is new`() {
        val a = meal("```kalil\n${skillBlocks[1]}```")
        val again = meal("טקסט אחר מסביב\n```kalil\n${skillBlocks[1]}```\n")
        val corrected = meal("```kalil\n${skillBlocks[4]}```")
        assertThat(again.fingerprint).isEqualTo(a.fingerprint)
        assertThat(corrected.fingerprint).isNotEqualTo(a.fingerprint)
        assertThat(a.fingerprint).hasLength(16)
    }

    @Test
    fun `looks like - cheap check used before showing the clipboard banner`() {
        assertThat(ClaudeMealParser.mayContain("```kalil\n{}```")).isTrue()
        assertThat(ClaudeMealParser.mayContain("""blah {"kalil": "meal"}""")).isTrue()
        assertThat(ClaudeMealParser.mayContain("buy milk")).isFalse()
    }

    @Test
    fun `review L7 L8 - Hebrew gershayim before raw JSON, a one-line fence, Meal in another case`() {
        val item = """{"name":"פיתה","kcal":250,"proteinG":8,"carbsG":50,"fatG":1,"confidence":0.8}"""
        val raw = "סה\"כ כ-250 קק\"ל.\n{\"kalil\":\"meal\",\"v\":1,\"items\":[$item]}"
        assertThat(meal(raw).items.single().item.name).isEqualTo("פיתה")
        val oneLine = "```kalil {\"kalil\":\"meal\",\"v\":1,\"items\":[$item]}```"
        assertThat(meal(oneLine).items).hasSize(1)
        assertThat(meal("""{"kalil":"Meal","v":1,"items":[$item]}""").items).hasSize(1)
    }

    @Test
    fun `DR-20 T420a the drink example - drink code and ml kept, coffee_milk known, ex- refs ignored`() {
        val latte = skillBlocks.map { ClaudeMealParser.parse("```kalil\n$it```") as ClaudeMealParse.Meal }
            .single { m -> m.items.any { it.drink != null } }
        val item = latte.items.single()
        assertThat(item.drink).isEqualTo("coffee_milk")
        assertThat(item.ml).isEqualTo(450.0)
        assertThat(item.item.kcal).isEqualTo(190.0)
        // Skill examples carry ex- refs: Kalil treats them as absent (G10), so a copied example never updates a meal.
        assertThat(latte.ref).isNull()
        val real = meal(
            """{"kalil":"meal","v":1,"ref":"apples-k7q2xz","items":[{"name":"תפוח","kcal":95,""" +
                """"proteinG":0.5,"carbsG":25,"fatG":0.3,"confidence":0.9,"drink":"lemonade","ml":"300"}]}""",
        )
        assertThat(real.ref).isEqualTo("apples-k7q2xz")
        assertThat(real.items.single().drink).isEqualTo("other") // unknown codes read as other (G12)
        assertThat(real.items.single().ml).isEqualTo(300.0)
    }

    @Test
    fun `DR-24 missing confidence is low, unknown unit is a serving, black coffee is not a macro mismatch`() {
        val m = meal(
            """{"kalil":"meal","v":1,"items":[""" +
                """{"name":"עוגה","kcal":300,"proteinG":5,"carbsG":40,"fatG":13,"unit":"bowlful","qty":1},""" +
                """{"name":"קפה שחור","kcal":2,"proteinG":0,"carbsG":0,"fatG":0,"confidence":0.9}]}""",
        )
        val cake = m.items.first()
        assertThat(cake.lowConfidence).isTrue()
        assertThat(cake.unit).isEqualTo("serving")
        assertThat(m.items.last().lowConfidence).isFalse()
    }

    /** T460a (#1): the bundled instructions (the reviewed golden of the generator) hold an example block. */
    private val bundled = File("../buildSrc/src/test/resources/kalil-instructions.golden.txt").readText()

    @Test
    fun `T460a the bundled instructions are never a meal - marker means NoBlock`() {
        assertThat(ClaudeMealParser.mayContain(bundled)).isTrue() // it does hold a kalil block…
        assertThat(ClaudeMealParser.parse(bundled)).isEqualTo(ClaudeMealParse.NoBlock) // …but is not a meal
        // A whole shared chat that still holds the pasted instructions: the marker wins (F29 E2).
        val chat = bundled + "\n\n4 תפוחים — כ-380 קק״ל.\n```kalil\n${skillBlocks[1]}```"
        assertThat(ClaudeMealParser.parse(chat)).isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `T460a F29_E3 without the marker the T350 fixtures still parse`() {
        assertThat(skill).doesNotContain("KALIL-INSTRUCTIONS")
        skillBlocks.forEach {
            assertThat(ClaudeMealParser.parse("```kalil\n$it```")).isInstanceOf(ClaudeMealParse.Meal::class.java)
        }
    }

    @Test
    fun `F29_E2 a whole shared chat holding the pasted instructions is NoBlock - the answer alone parses`() {
        val answer = "4 תפוחים — כ-380 קק״ל.\n```kalil\n${skillBlocks[1]}```"
        // The chat: his paste (header line on its own line, example block and all), then Claude's answer.
        assertThat(ClaudeMealParser.parse("$bundled\n\n[photo]\n\n$answer")).isEqualTo(ClaudeMealParse.NoBlock)
        // Sharing Claude's answer itself (not the chat) imports normally.
        assertThat(ClaudeMealParser.parse(answer)).isInstanceOf(ClaudeMealParse.Meal::class.java)
        // 2026-11-11 (V1-02): the marker word in prose is not the header line — the answer still parses.
        val prose = "As the KALIL-INSTRUCTIONS asked: $answer"
        assertThat(ClaudeMealParser.parse(prose)).isInstanceOf(ClaudeMealParse.Meal::class.java)
    }

    @Test
    fun `V2-03 the share contract states the header-line rule the parser uses, not any text with the marker`() {
        val contract = File("../../specs/001-mvp-core/contracts/claude-meal-share.md").readText()
        assertThat(contract).contains("`^KALIL-INSTRUCTIONS v[0-9a-f]{8}$`")
        // The rule as written is the rule the parser applies.
        val header = Regex("^KALIL-INSTRUCTIONS v[0-9a-f]{8}$", RegexOption.MULTILINE)
        assertThat(header.containsMatchIn(bundled)).isTrue()
        assertThat(ClaudeMealParser.parse("x\nKALIL-INSTRUCTIONS v0badc0de\n```kalil\n${skillBlocks[1]}```"))
            .isEqualTo(ClaudeMealParse.NoBlock)
    }

    @Test
    fun `V1-02 an answer that mentions the marker in prose still parses`() {
        // Claude may echo the word (e.g. "as your KALIL-INSTRUCTIONS say…"): only the header line marks instructions.
        val answer = "Per your KALIL-INSTRUCTIONS v1234abcd: 4 apples, 380 kcal.\n\n```kalil\n${skillBlocks[1]}```"
        assertThat(ClaudeMealParser.parse(answer)).isInstanceOf(ClaudeMealParse.Meal::class.java)
        val quoted = "> KALIL-INSTRUCTIONS\n4 apples.\n```kalil\n${skillBlocks[1]}```"
        assertThat(ClaudeMealParser.parse(quoted)).isInstanceOf(ClaudeMealParse.Meal::class.java)
        // The header line itself, at the start of any line (a chat that still holds them), stays NoBlock.
        val pasted = "hi\nKALIL-INSTRUCTIONS vfecb3007\n```kalil\n${skillBlocks[1]}```"
        assertThat(ClaudeMealParser.parse(pasted)).isEqualTo(ClaudeMealParse.NoBlock)
    }
}
