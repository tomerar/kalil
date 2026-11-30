package app.kalil.core.food.library

import app.kalil.core.food.search.FoodSearchText

/**
 * 007 A-10 (D-69): "is this the same food name" for the save clash — 006's [FoodSearchText] folding (niqqud, quotes and
 * backtick, final letters, Latin case) with spaces and hyphens removed, and **no** ו/י dropped (גבינה ≠ גבנה). Search
 * stays looser on purpose; `LibraryWrites.learn`'s name match is unchanged (it compares names ignoring case only).
 */
object NameKey {
    private val SUFFIX = Regex("""\s*\((\d+)\)\s*$""")
    private const val FIRST_SUFFIX = 2

    fun of(name: String): String = FoodSearchText.exact(name).replace(" ", "")

    /**
     * A-32: "שמור כחדש" — [name] itself when free, else the base name with the first free " (n)", n ≥ 2. [taken] is
     * asked with [of] keys. A name that already ends in " (n)" is numbered from its base ("Toast (2)" → "Toast (3)").
     */
    fun freeName(name: String, taken: (String) -> Boolean): String {
        val trimmed = name.trim()
        if (!taken(of(trimmed))) return trimmed
        val base = trimmed.replace(SUFFIX, "").trim()
        return generateSequence(FIRST_SUFFIX) { it + 1 }.map { "$base ($it)" }.first { !taken(of(it)) }
    }
}
