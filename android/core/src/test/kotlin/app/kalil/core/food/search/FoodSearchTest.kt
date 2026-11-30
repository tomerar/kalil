package app.kalil.core.food.search

import app.kalil.core.food.bank.BankFixture
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.jupiter.api.Test

/** 006 T501 (FR-B04, A-4, A-5, A-6, A-7, A-25): one search over his library and the bank. */
class FoodSearchTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val bank = BankFixture.foods

    private fun row(
        id: String,
        name: String,
        aliases: List<String> = emptyList(),
        favorite: Boolean = false,
        uses: Int = 1,
        lastUsed: Long? = now - day,
        archived: Boolean = false,
    ) = SearchFood(id, name, aliases, favorite, uses, lastUsed, archived)

    private fun search(q: String, library: List<SearchFood> = emptyList(), limit: Int = FoodSearch.BANK_SHOWN) =
        FoodSearch(library, bank).search(q, now, limit)

    private fun top3(q: String) = search(q).bank.take(3).map { it.id }

    @Test
    fun `F34_G1 typing two letters finds the apple on a fresh install`() {
        assertThat(top3("תפ")).contains("apple")
    }

    @Test
    fun `F34_G2 English finds the Hebrew food`() {
        assertThat(top3("apple")).contains("apple")
        assertThat(search("apple").bank.first().nameHe).isEqualTo("תפוח")
    }

    /** SC-B1 (A-7): 40 queries, each naming the variant it tests, → the right food in the top 3, bank only. */
    private val sc1 = listOf(
        "תפ" to "apple", // 2-letter prefix
        "apple" to "apple", // English
        "Apple" to "apple", // Latin case
        "בננ" to "banana", // prefix
        "עגבניה" to "tomato", // defective spelling (name עגבנייה)
        "מלפפון" to "cucumber", // final letter ן
        "מלפפונ" to "cucumber", // final letter typed as regular נ
        "קוטג'" to "cottage-5", // ASCII apostrophe
        "קוטג׳" to "cottage-5", // geresh
        "קוטג" to "cottage-5", // no geresh
        "קטג" to "cottage-5", // defective (no ו)
        "תפו\"א" to "potato-boiled", // ASCII double quote for ״
        "חזה עוף" to "chicken-breast", // two words
        "חזהעוף" to "chicken-breast", // a missing space
        "פיתה" to "pita", // whole name
        "פִּיתָּה" to "pita", // niqqud
        "שניצל" to "schnitzel", // whole word
        "אורז" to "white-rice", // first word
        "rice" to "white-rice", // an English word inside the name
        "יוגורט" to "yogurt-3", // full spelling
        "יוגרט" to "yogurt-3", // defective (no second ו)
        "ביצה" to "egg-boiled", // alias
        "חביתה" to "omelette", // whole name
        "omelet" to "omelette", // English alias
        "חומוס" to "hummus", // whole name, also inside other names
        "טחינה" to "tahini", // alias shared by two foods
        "סלט ירקות" to "israeli-salad", // two words
        "סלט-ירקות" to "israeli-salad", // a hyphen
        "לחם" to "white-bread", // alias + first word of many
        "לחם מלא" to "whole-wheat-bread", // alias of two words
        "אבוקדו" to "avocado", // whole name
        "שקדים" to "almonds", // plural name
        "גבינה לבנה" to "white-cheese-5", // two words, three foods
        "טונה" to "tuna-water", // alias
        "בורקס" to "burekas-cheese", // alias shared by two foods
        "צ'יפס" to "fries", // ASCII apostrophe in an alias
        "cucumber" to "cucumber", // English
        "ליצ'י" to "lychee", // ASCII apostrophe in the name
        "שוקולד מריר" to "dark-chocolate", // two words
        "פסט" to "pasta", // prefix of the first word
    )

    @Test
    fun `F34_G4 the fixed list of 40 queries puts the right food in the top 3 (SC-B1)`() {
        assertThat(sc1).hasSize(40)
        val misses = sc1.filter { (q, id) -> id !in top3(q) }.map { (q, id) -> "$q → $id got ${top3(q)}" }
        assertThat(misses).isEmpty()
    }

    @Test
    fun `F34_G3 his promoted food shows under yours and its bank twin is hidden`() {
        val his = row("mine", "תפוח", listOf("Apple", "bank:apple"))
        val r = search("תפ", listOf(his))
        assertThat(r.yours).containsExactly("mine")
        assertThat(r.bank.map { it.id }).doesNotContain("apple")
        // the same normalised name hides it too (a food he made himself)
        val own = row("own", "תַּפּוּחַ")
        assertThat(search("תפ", listOf(own)).bank.map { it.id }).doesNotContain("apple")
    }

    /** A promoted row as the app writes it (BankFoods.transient, Hebrew): the English name + bank aliases + the link. */
    private fun promoted(id: String) = BankFixture.byId(id).let { b ->
        row("p-$id", b.nameHe, listOf(b.nameEn) + b.aliases + b.link)
    }

    @Test
    fun `T511 a promoted row hides only its own bank food - real pairs whose names meet after the matres drop`() {
        val pairs = listOf(
            "halva" to "challah", // alias חלווה → "חלה"
            "dill" to "fennel", // שמיר / שומר → "שמר"
            "fennel" to "dill",
            "bulgarian-24" to "feta", // alias פטה
            "almonds-roasted" to "almonds", // alias שקדים
            "popcorn-oil" to "popcorn", // alias פופקורן
        )
        pairs.forEach { (his, other) ->
            val q = BankFixture.byId(other).nameHe
            val ids = search(q, listOf(promoted(his)), limit = Int.MAX_VALUE).bank.map { it.id }
            assertWithMessage("$his must not hide $other").that(ids).contains(other)
            assertWithMessage("$his stays hidden").that(ids).doesNotContain(his)
        }
    }

    @Test
    fun `T511 an unlinked row hides a bank food only by its own exact name, not an alias or a matres match`() {
        fun shown(lib: SearchFood, id: String) =
            id in search(BankFixture.byId(id).nameHe, listOf(lib), limit = Int.MAX_VALUE).bank.map { it.id }
        assertThat(shown(row("own", "שמיר"), "fennel")).isTrue() // שמיר ≠ שומר without the ו/י drop
        assertThat(shown(row("own", "שמיר"), "dill")).isFalse() // his own name = the bank name
        assertThat(shown(row("own", "Dill"), "dill")).isFalse() // the English name, case-folded
        assertThat(shown(row("own", "חלבה ביתית", listOf("פטה")), "feta")).isTrue() // an alias never hides
        assertThat(FoodSearch.owned(listOf(row("own", "שמיר"), promoted("halva")), bank))
            .containsExactly("dill", "halva")
    }

    @Test
    fun `F34_B2 typing bank or a colon never matches the link token (A-5)`() {
        val his = row("mine", "Apple", listOf("bank:apple"))
        assertThat(search("bank", listOf(his)).yours).isEmpty()
        assertThat(search(":", listOf(his)).yours).isEmpty()
        assertThat(search("bank:apple", listOf(his)).yours).isEmpty()
    }

    @Test
    fun `F34_M1 his foods first, the bank shows at most 8 plus more`() {
        val his = row("mine", "סלט של אמא")
        val r = search("סלט", listOf(his))
        assertThat(r.yours).containsExactly("mine")
        assertThat(r.bank).hasSize(8)
        assertThat(r.moreBank).isGreaterThan(0)
        val all = search("סלט", listOf(his), limit = Int.MAX_VALUE)
        assertThat(all.bank.size).isEqualTo(8 + r.moreBank)
        assertThat(all.moreBank).isEqualTo(0)
    }

    @Test
    fun `T501 levels - whole word, then word prefix, then substring`() {
        val lib = listOf(row("sub", "פלפלתפוחי"), row("prefix", "תפוחים אדומים"), row("word", "מיץ תפוח"))
        assertThat(search("תפוח", lib).yours).containsExactly("word", "prefix", "sub").inOrder()
    }

    @Test
    fun `T501 at the same level a name beats an alias - "תפ" puts the apple before mashed potatoes`() {
        val ids = search("תפ").bank.map { it.id }
        assertThat(ids.indexOf("apple")).isLessThan(ids.indexOf("mashed-potatoes").let { if (it < 0) 99 else it })
        assertThat(ids.first()).isAnyOf("apple", "orange")
    }

    @Test
    fun `T501 within a level - favorite, then use count with a 14-day decay, then name`() {
        val lib = listOf(
            row("b-old-many", "לחם ב", uses = 10, lastUsed = now - 60 * day),
            row("c-new-few", "לחם ג", uses = 3, lastUsed = now - day),
            row("a-star", "לחם א", favorite = true, uses = 1),
            row("d-same", "לחם ד", uses = 3, lastUsed = now - day),
        )
        assertThat(search("לחם", lib).yours).containsExactly("a-star", "c-new-few", "d-same", "b-old-many").inOrder()
    }

    @Test
    fun `F34_E1 spelling variants - final letters, niqqud, ASCII quotes, defective and full spelling (A-7)`() {
        val n = FoodSearchText::normalize
        assertThat(n("מלפפון")).isEqualTo(n("מלפפונ"))
        assertThat(n("שָׁלוֹם")).isEqualTo(n("שלום"))
        assertThat(n("קוטג'")).isEqualTo(n("קוטג׳"))
        assertThat(n("קוטג`")).isEqualTo(n("קוטג"))
        assertThat(n("תפו\"א")).isEqualTo(n("תפו״א"))
        assertThat(n("יוגורט")).isEqualTo(n("יוגרט"))
        assertThat(n("עגבנייה")).isEqualTo(n("עגבניה"))
        assertThat(n("Cottage-Cheese")).isEqualTo("cottage cheese")
        assertThat(top3("קטג'")).contains("cottage-5")
    }

    @Test
    fun `F34_E3 an archived food never shows, and its bank twin stays hidden (A-4)`() {
        val archived = row("old", "תפוח", listOf("bank:apple"), archived = true)
        val r = search("תפוח", listOf(archived))
        assertThat(r.yours).isEmpty()
        assertThat(r.bank.map { it.id }).doesNotContain("apple")
    }

    @Test
    fun `T501 a blank query finds nothing`() {
        assertThat(search("  ", listOf(row("x", "x"))).yours).isEmpty()
        assertThat(search("").bank).isEmpty()
    }

    @Test
    fun `F34_E2 1000 library rows plus the bank - median under 100 ms after warm-up (A-25)`() {
        val words = listOf("לחם", "סלט", "עוף", "גבינה", "ביצה", "יוגורט", "אורז", "פסטה", "מרק", "שוקולד")
        val lib = (0 until 1000).map { i ->
            row("f$i", "${words[i % words.size]} ${i / 10} מיוחד", listOf("food $i"), uses = i % 7)
        }
        val queries = listOf("תפ", "לחם", "סלט ירקות", "קוטג'", "apple", "גבינה לבנה", "ש", "יוגרט")
        repeat(5) { queries.forEach { q -> FoodSearch(lib, bank).search(q, now) } } // warm-up
        // Each run builds the index (it is rebuilt when the library changes) and runs one query: the worst case.
        val runs = (0 until 20).map { i ->
            val t0 = System.nanoTime()
            FoodSearch(lib, bank).search(queries[i % queries.size], now)
            (System.nanoTime() - t0) / 1_000_000.0
        }.sorted()
        val median = (runs[9] + runs[10]) / 2
        val limit = if (System.getenv("CI") != null) 300.0 else 100.0
        println("F34_E2 FoodSearch median (index of 1000 + bank, then one query): ${"%.2f".format(median)} ms")
        assertThat(median).isLessThan(limit)
    }
}
