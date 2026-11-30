import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** 006 T500 (FR-B01, A-5, A-16, A-17, A-18): the bank asset generated from the one bank.csv. */
class FoodBankTest {
    private val dir = File(System.getProperty("kalil.foodBankDir") ?: "../../data/food-bank")
    private val csv = dir.resolve("bank.csv").readText()
    private val ids = dir.resolve("ids.txt").readText()
    private val deny = dir.resolve("deny.txt").readText()

    private val header =
        "id,name_he,name_en,aliases,group,meals,kcal,protein,carbs,fat,fiber,portions,source,code,source_updated," +
            "cold_rank\n"
    private val apple = "apple,תפוח,Apple,תפוחים|apples,fruit-veg,breakfast|snack,52,0.3,11.4,0.2,2.4," +
        "יחידה בינונית:medium:147|יחידה קטנה:small:120,moh,63101000,2021-10-06,snack:1\n"
    private val fixtureIds = "apple\nbanana\n"

    private fun rejects(row: String, why: String, idsTxt: String = fixtureIds, denyTxt: String = "תנובה\n") {
        try {
            generateFoodBank(header + row, idsTxt, denyTxt)
            fail("accepted a bad row: $why")
        } catch (e: IllegalArgumentException) {
            assertTrue("${e.message} should say $why", e.message!!.contains(why))
        }
    }

    @Test
    fun `T500 a fixture row becomes exactly this JSON (golden)`() {
        val json = generateFoodBank(header + apple, fixtureIds, "")
        assertEquals(
            "[{\"id\":\"apple\",\"he\":\"תפוח\",\"en\":\"Apple\",\"al\":[\"תפוחים\",\"apples\"],\"g\":\"fruit-veg\"," +
                "\"m\":[\"breakfast\",\"snack\"],\"k\":52,\"p\":0.3,\"c\":11.4,\"f\":0.2,\"pt\":[{\"he\":\"יחידה בינונית\"," +
                "\"en\":\"medium\",\"g\":147},{\"he\":\"יחידה קטנה\",\"en\":\"small\",\"g\":120}]," +
                "\"src\":\"moh:63101000\",\"d\":\"2021-10-06\",\"cr\":{\"snack\":1}}]\n",
            json,
        )
    }

    @Test
    fun `T500 the real bank is valid, within the limits and deterministic`() {
        val json = generateFoodBank(csv, ids, deny)
        assertEquals(json, generateFoodBank(csv, ids, deny))
        val rows = parseCsv(csv).drop(1).filter { it.size > 1 }
        assertTrue("${rows.size} rows", rows.size in 200..FOOD_BANK_MAX_ROWS)
        assertTrue(json.toByteArray().size <= FOOD_BANK_MAX_ASSET_BYTES)
        assertEquals(rows.size, Regex("\\{\"id\":").findAll(json).count())
        // every meal has a cold-start order (A-18, Q-2)
        listOf("breakfast", "lunch", "dinner", "snack").forEach { m ->
            assertTrue(m, Regex("\"$m\":1[,}]").containsMatchIn(json))
        }
        assertFalse(json.contains("bank:"))
    }

    @Test
    fun `T500 every id in bank_csv is in ids_txt, which never lists one twice (A-5)`() {
        val listed = ids.lines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(listed.size, listed.toSet().size)
        parseCsv(csv).drop(1).filter { it.size > 1 }.forEach { assertTrue(it[0], it[0] in listed) }
    }

    @Test
    fun `F34_R1 the generator rejects a bad row - macro tolerance`() =
        rejects(apple.replace(",52,", ",120,"), "A-18 tolerance")

    @Test
    fun `F34_R1 the generator rejects a bad row - density`() =
        rejects(apple.replace(",0.3,11.4,0.2,2.4,", ",60,60,0.2,2.4,").replace(",52,", ",480,"), "density")

    @Test
    fun `F34_R1 the generator rejects a bad row - over 900 kcal`() =
        rejects(apple.replace(",52,0.3,11.4,0.2,", ",950,0.3,11.4,100,"), "> 900")

    @Test
    fun `F34_R1 the generator rejects a bad row - a portion without English (A-16)`() =
        rejects(apple.replace("יחידה קטנה:small:120", "יחידה קטנה::120"), "English name")

    @Test
    fun `T511 the generator rejects a bad row - more than five portions (A-28)`() {
        val six = (1..6).joinToString("|") { "מנה $it:portion $it:${it * 10}" }
        rejects(apple.replace("יחידה בינונית:medium:147|יחידה קטנה:small:120", six), "1–5 portions")
    }

    @Test
    fun `F34_R1 the generator rejects a bad row - a missing English name`() =
        rejects(apple.replace(",Apple,", ",,"), "name_en needs English")

    @Test
    fun `F34_R1 the generator rejects a bad row - a reused or unknown id (A-5)`() {
        rejects(apple, "retired", idsTxt = "apple\n-apple\n")
        rejects(apple, "not in data/food-bank/ids.txt", idsTxt = "banana\n")
        rejects(apple + apple.replace("תפוח,", "תפוח ירוק,"), "duplicate id", idsTxt = "apple\n")
    }

    @Test
    fun `F34_R1 the generator rejects a bad row - a brand (deny_txt)`() =
        rejects(apple.replace("תפוחים|apples", "תפוח תנובה|apples"), "brand name")

    @Test
    fun `F34_R1 the generator rejects a bad row - a bank link token as an alias (A-5)`() =
        rejects(apple.replace("תפוחים|apples", "bank:apple"), "bank:")

    @Test
    fun `T500 quoted CSV fields (RFC 4180) keep commas and quotes`() {
        val rows = parseCsv("a,b\n\"x, y\",\"he said \"\"hi\"\"\"\r\n")
        assertEquals(listOf(listOf("a", "b"), listOf("x, y", "he said \"hi\"")), rows)
    }
}
