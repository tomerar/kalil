package app.kalil.core.food.search

import app.kalil.core.food.bank.BankFood
import kotlin.math.pow

/** One of his library rows as search sees it (`library_food`; tombstones are never passed in). */
data class SearchFood(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val favorite: Boolean = false,
    val useCount: Int = 0,
    val lastUsedAt: Long? = null,
    val archived: Boolean = false,
)

/**
 * 006 FR-B04 / A-7: the one normalisation search uses. Strips niqqud and cantillation; folds ״ ׳ ' " ` (and the curly
 * quotes); maps final letters to their regular forms; drops ו/י inside a word before its last letter (full and
 * defective spelling meet); turns hyphens and other punctuation into spaces and collapses them; case-folds Latin.
 */
object FoodSearchText {
    private val FINALS = mapOf('ך' to 'כ', 'ם' to 'מ', 'ן' to 'נ', 'ף' to 'פ', 'ץ' to 'צ')
    private val QUOTES = setOf('״', '׳', '\'', '"', '`', '’', '‘', '“', '”', '´')
    private const val MAQAF = '־'

    /** A word needs a first, an inside and a last letter before anything inside it is dropped. */
    private const val SHORTEST_WITH_INSIDE = 3

    private fun Char.mark() = this in '֑'..'ׇ' && this != MAQAF

    /** The words of [s], normalised. */
    fun words(s: String): List<String> = folded(s).map(::dropMatres)

    fun normalize(s: String): String = words(s).joinToString(" ")

    /**
     * 006 T511: [s] for "is this the same food name" — niqqud, quotes, finals, punctuation and case folded like
     * [normalize], but no ו/י dropped (שמיר ≠ שומר, חלה ≠ חלווה).
     */
    fun exact(s: String): String = folded(s).joinToString(" ")

    private fun folded(s: String): List<String> {
        val folded = buildString {
            for (c in s.lowercase()) {
                when {
                    c.mark() || c in QUOTES -> Unit
                    c.isLetterOrDigit() -> append(FINALS[c] ?: c)
                    else -> append(' ')
                }
            }
        }
        return folded.split(' ').filter { it.isNotEmpty() }
    }

    /** ו/י after the first letter and before the last are dropped ("יוגורט" = "יוגרט" = "יגרט"). */
    private fun dropMatres(w: String): String = if (w.length < SHORTEST_WITH_INSIDE) {
        w
    } else {
        buildString {
            append(w.first())
            for (i in 1 until w.length - 1) if (w[i] != 'ו' && w[i] != 'י') append(w[i])
            append(w.last())
        }
    }
}

/** What a search found: his rows ([yours], ids, unlimited), then bank foods (at most the limit) and how many more. */
data class FoodSearchResult(val yours: List<String>, val bank: List<BankFood>, val moreBank: Int) {
    val isEmpty: Boolean get() = yours.isEmpty() && bank.isEmpty()
}

/**
 * 006 T501 (FR-B04, A-4, A-5, A-6, A-7): one in-memory search over his live library and the bank — the index normalises
 * every row once; [search] is cheap. Levels: the whole name > a whole word > a word prefix > a substring (a missing
 * space or hyphen still matches); at the same level its own name beats an alias. Within a level his rows go
 * favorite → use count with a 14-day decay → name; bank
 * rows go shorter name → name. A bank row is hidden when one of his rows (archived ones too) stands for it ([owned]);
 * archived rows are never shown. `bank:` tokens are never matched.
 */
class FoodSearch(library: List<SearchFood>, bank: List<BankFood>) {
    /** [names] = how many of [variants] are its own names (the rest are aliases): a name match wins a tie. */
    private class Entry<T>(val item: T, val variants: List<List<String>>, val sortName: String, val names: Int)

    private val mine: List<Entry<SearchFood>> = library.filterNot { it.archived }.map { f ->
        Entry(f, (listOf(f.name) + f.aliases.filterNot(::isLink)).map(FoodSearchText::words), f.name, 1)
    }
    private val basics: List<Entry<BankFood>>

    init {
        val owned = owned(library, bank)
        basics = bank.filterNot { it.id in owned }.map { b ->
            Entry(b, (listOf(b.nameHe, b.nameEn) + b.aliases).map(FoodSearchText::words), b.nameHe, 2)
        }
    }

    fun search(query: String, now: Long, bankLimit: Int = BANK_SHOWN): FoodSearchResult {
        val words = FoodSearchText.words(query)
        if (words.isEmpty()) return FoodSearchResult(emptyList(), emptyList(), 0)
        val q = Query(words.joinToString(""))
        val yours = mine.mapNotNull { e -> level(e, q)?.let { e to it } }
            .sortedWith(
                compareByDescending<Pair<Entry<SearchFood>, Int>> { it.second }
                    .thenByDescending { it.first.item.favorite }
                    .thenByDescending { decayedUses(it.first.item, now) }
                    .thenBy { it.first.sortName },
            ).map { it.first.item.id }
        val found = basics.mapNotNull { e -> level(e, q)?.let { e to it } }
            .sortedWith(
                compareByDescending<Pair<Entry<BankFood>, Int>> { it.second }
                    .thenBy { it.first.sortName.length }
                    .thenBy { it.first.sortName },
            ).map { it.first.item }
        return FoodSearchResult(yours, found.take(bankLimit), (found.size - bankLimit).coerceAtLeast(0))
    }

    /** 007 T522 (FR-M01): one autocomplete row — his row (by id) or a bank food. */
    sealed interface Hit {
        data class Mine(val id: String) : Hit

        data class Bank(val food: BankFood) : Hit
    }

    /**
     * 007 T522 (FR-M01, A-6): the item name field's suggestions — the same [search] (same index, same order), from
     * [MIN_SUGGEST_CHARS] letters, his rows first, then the bank, at most [limit] rows.
     */
    fun suggest(query: String, now: Long, limit: Int = SUGGESTED): List<Hit> {
        if (FoodSearchText.words(query).joinToString("").length < MIN_SUGGEST_CHARS) return emptyList()
        val r = search(query, now, limit)
        return (r.yours.map { Hit.Mine(it) } + r.bank.map { Hit.Bank(it) }).take(limit)
    }

    /** The typed text without spaces: [strict] for whole names and words, [loose] (a trailing ו/י off) for prefixes. */
    private class Query(val strict: String) {
        val loose: String = strict.takeIf { it.length > 1 && (it.last() == 'ו' || it.last() == 'י') }
            ?.dropLast(1) ?: strict
    }

    /** The best level ×2, +1 when one of its own names reaches it (a name beats an alias at the same level). */
    private fun <T> level(e: Entry<T>, q: Query): Int? {
        val levels = e.variants.map { level(it, q) }
        val best = levels.max().takeIf { it > 0 } ?: return null
        return best * 2 + if (levels.take(e.names).any { it == best }) 1 else 0
    }

    @Suppress("NestedBlockDepth") // one pass over the word starts and runs
    private fun level(words: List<String>, q: Query): Int {
        if (words.isEmpty()) return 0
        val compact = words.joinToString("")
        if (compact == q.strict) return EXACT
        var best = 0
        for (i in words.indices) {
            val rest = StringBuilder()
            for (j in i until words.size) {
                rest.append(words[j])
                if (rest.length >= q.strict.length) {
                    if (rest.length == q.strict.length && rest.toString() == q.strict) return WORD
                    break
                }
            }
            if (best < PREFIX && words.subList(i, words.size).joinToString("").startsWith(q.loose)) best = PREFIX
        }
        if (best == 0 && compact.contains(q.loose)) best = SUBSTRING
        return best
    }

    private fun decayedUses(f: SearchFood, now: Long): Double {
        val last = f.lastUsedAt ?: return 0.0
        val days = (now - last).coerceAtLeast(0) / DAY_MS.toDouble()
        return f.useCount * HALF.pow(days / DECAY_DAYS)
    }

    companion object {
        /** FR-B04: at most this many bank rows, then "עוד". */
        const val BANK_SHOWN = 8

        /** 007 FR-M01: the autocomplete shows at most this many rows, from this many letters. */
        const val SUGGESTED = 5
        const val MIN_SUGGEST_CHARS = 2
        private const val EXACT = 4
        private const val WORD = 3
        private const val PREFIX = 2
        private const val SUBSTRING = 1
        private const val DECAY_DAYS = 14.0
        private const val HALF = 0.5
        private const val DAY_MS = 86_400_000L

        /**
         * The bank ids his rows (archived ones too) already stand for — search and "usual now" hide them (006 T511): a
         * row with a `bank:<id>` link stands for exactly that food; an unlinked row for a bank food whose Hebrew or
         * English name is its own name ([FoodSearchText.exact]; its aliases never hide anything).
         */
        fun owned(library: List<SearchFood>, bank: List<BankFood>): Set<String> {
            val linked = library.flatMap { it.aliases }.filter(::isLink).map { it.removePrefix(BankFood.LINK_PREFIX) }
            val names = library.filterNot { f -> f.aliases.any(::isLink) }.map { FoodSearchText.exact(it.name) }.toSet()
            return linked.toSet() + bank.filter { b ->
                FoodSearchText.exact(b.nameHe) in names || FoodSearchText.exact(b.nameEn) in names
            }.map { it.id }
        }

        /** A-5: the link token on a promoted row — never matched, never shown. */
        fun isLink(alias: String): Boolean = alias.startsWith(BankFood.LINK_PREFIX)
    }
}
