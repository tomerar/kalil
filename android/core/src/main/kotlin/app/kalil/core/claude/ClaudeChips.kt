package app.kalil.core.claude

/** 014 FR-V42: the area a Claude data chip takes its colour from (protein is Food's, P17: one colour per area). */
enum class ChipArea { FOOD, WATER, WEIGHT, MOVEMENT, FASTING }

/** One chip: [row] is the card row it came from (so the card does not show it twice). */
data class DataChip(val area: ChipArea, val label: String, val value: String, val row: Int)

/**
 * 014 T681 (FR-V42, ux-flows §13; test-first `ClaudeChipsTest`): a Claude card's data chips come from its `cardJson`
 * rows only — (label, value) as Claude wrote them. A row is a chip when its label names an area and its value carries
 * a number; at most [MAX], in the card's order. Nothing is computed, rounded or added.
 */
object ClaudeChips {
    const val MAX = 3

    /** Word starts (lower case), English and Hebrew, per area — the labels the review prompt writes. */
    private val keywords: List<Pair<ChipArea, List<String>>> = listOf(
        ChipArea.FOOD to listOf("calor", "kcal", "protein", "קלורי", "קק״ל", "קק\"ל", "חלבון"),
        ChipArea.WATER to listOf("water", "drink", "מים", "שתי", "שתיה"),
        ChipArea.WEIGHT to listOf("weight", "trend", "משקל", "מגמ"),
        ChipArea.MOVEMENT to listOf("step", "walk", "workout", "micro", "exercise", "צעד", "הליכ", "אימונ", "אימון"),
        ChipArea.FASTING to listOf("fast", "צום", "צומ"),
    )

    private val nonLetter = Regex("[^\\p{L}]+")
    private val digit = Regex("\\d")

    /** The area [label] names, or null. */
    fun areaOf(label: String): ChipArea? {
        val text = label.lowercase()
        val words = text.split(nonLetter).filter { it.isNotEmpty() }
        return keywords.firstOrNull { (_, keys) ->
            keys.any { k -> if (k.all { it.isLetter() }) words.any { it.startsWith(k) } else k in text }
        }?.first
    }

    fun of(rows: List<Pair<String, String>>): List<DataChip> = rows.withIndex().mapNotNull { (i, row) ->
        val (label, value) = row
        if (label.isBlank() || !digit.containsMatchIn(value)) return@mapNotNull null
        areaOf(label)?.let { DataChip(it, label.trim(), value.trim(), i) }
    }.take(MAX)
}
