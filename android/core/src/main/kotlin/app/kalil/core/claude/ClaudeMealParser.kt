package app.kalil.core.claude

import app.kalil.core.food.DroppedItem
import app.kalil.core.food.ItemFlag
import app.kalil.core.food.NutritionItem
import app.kalil.core.food.NutritionValidator
import app.kalil.core.food.ValidationResult
import app.kalil.core.model.MealSlot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest

/** What a shared or copied Claude answer holds (contracts/claude-meal-share.md). */
sealed interface ClaudeMealParse {
    /** No `kalil` block at all — e.g. Claude asked a question first, or this isn't a Claude meal. */
    data object NoBlock : ClaudeMealParse

    /** A block from a newer skill version (`v` > 1): Kalil must be updated. */
    data object NewerVersion : ClaudeMealParse

    data class Invalid(val problem: Problem) : ClaudeMealParse

    enum class Problem {
        /** The block is cut off or isn't JSON even after the usual repairs. */
        NOT_JSON,

        /** No usable item (empty list, or every item failed validation). */
        NO_ITEMS,
    }

    data class Meal(
        /** Claude's id for this meal in its chat (same on a correction); null when absent or an `ex-` example (G10). */
        val ref: String? = null,
        /** null = Kalil picks by time. */
        val slot: MealSlot?,
        /** Minutes after midnight, local; null = now. */
        val minuteOfDay: Int?,
        val items: List<ClaudeMealItem>,
        /** Items that failed validation — shown as a warning, never saved. */
        val dropped: List<DroppedItem>,
        val hiddenFatLikely: Boolean,
        val notes: String,
        /**
         * Same block shared or copied again → same value (no duplicate import, T352). The `ref` is left out (T420b,
         * G9): the same meal under a new ref is a possible duplicate, and a 1.3 block (no ref) keeps its value.
         */
        val fingerprint: String,
    ) : ClaudeMealParse {
        /** Totals are always the app's own sum, never Claude's. */
        val totalKcal: Double get() = items.sumOf { it.item.kcal }
    }
}

data class ClaudeMealItem(
    val item: NutritionItem,
    val nameEn: String?,
    val qty: Double?,
    val unit: String?,
    val flags: Set<ItemFlag>,
    /** A drink's code (G12; unknown codes → `other`) and its volume — it also counts toward fluids. */
    val drink: String? = null,
    val ml: Double? = null,
) {
    /** Highlighted on review: low confidence or kcal that don't match the macros. */
    val lowConfidence: Boolean get() = flags.isNotEmpty()
}

/** 008 FR-E28: the photo blocks of a round (one per ref, last wins) and what the rest of the share holds (1.6 rule). */
data class ClaudeRoundImport(val photos: List<ClaudeMealParse.Meal>, val rest: ClaudeMealParse)

/**
 * 003 T350: a Claude answer (one message, a whole shared chat, or a copy) → the meal in its `kalil` block.
 * The last block wins (Claude's correction); surrounding text, smart quotes, trailing commas, numbers sent as
 * strings and a missing fence are tolerated. Every item goes through [NutritionValidator]. Pure and
 * deterministic — nothing here guesses a value.
 */
object ClaudeMealParser {
    private const val VERSION = 1
    private const val HOURS = 24
    private const val MINUTES = 60
    private const val FINGERPRINT_CHARS = 16
    private const val EXAMPLE_REF = "ex-"
    private const val REF = "ref"
    private const val OTHER = "other"
    private const val SERVING = "serving"

    /** 010 A-27 (FR-L53): a share or a clip is read only up to its last this many characters (the last block wins). */
    const val MAX_TEXT_CHARS = 100_000

    /** 010 A-27: a meal block is a few kB; no `{…}` scan runs further than this. */
    private const val MAX_BLOCK_CHARS = 20_000

    /** 010 A-27: at most this many unfenced `"kalil":"meal"` objects are looked at (the last ones — last wins). */
    private const val MAX_BARE = 32

    /** Units of the contract. */
    val UNITS = setOf("piece", "g", "ml", "cup", "tbsp", "slice", SERVING)

    /** Drink codes of the contract (skill version c, G12). */
    val DRINKS = setOf(
        "water",
        "sparkling",
        "tea",
        "coffee",
        "coffee_milk",
        "milk",
        "juice",
        "soda",
        "diet_soda",
        "beer",
        OTHER,
    )

    private val FENCE = Regex(
        "```[ \\t]*kalil\\b[ \\t]*\\n?(.*?)(?:```|$)", // the JSON may follow the tag on the same line
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val KALIL_MEAL = Regex("[\"“”]kalil[\"“”]\\s*:\\s*[\"“”]meal[\"“”]", RegexOption.IGNORE_CASE)
    private val TRAILING_COMMA = Regex(",\\s*([}\\]])")
    private val TIME = Regex("(\\d{1,2}):(\\d{2})")
    private val json = Json { isLenient = false }

    /** Cheap check before the clipboard banner reads the whole text. */
    fun mayContain(text: String): Boolean =
        text.contains("```kalil", ignoreCase = true) || KALIL_MEAL.containsMatchIn(text)

    /**
     * T460a (D-60, Goldfish #1): the first line of the instructions Kalil copies for Claude. They hold an example
     * block, so any text with this marker (the instructions, or a whole chat that still holds them) is never a meal.
     */
    const val INSTRUCTIONS_MARKER = "KALIL-INSTRUCTIONS"

    /** V1-02: only the header line (`KALIL-INSTRUCTIONS v<sha8>` on a line of its own), never the word in prose. */
    private val INSTRUCTIONS_HEADER = Regex("^$INSTRUCTIONS_MARKER v[0-9a-f]{8}\\s*$", RegexOption.MULTILINE)

    fun parse(text: String): ClaudeMealParse {
        if (INSTRUCTIONS_HEADER.containsMatchIn(text)) return ClaudeMealParse.NoBlock
        val fenced = FENCE.findAll(text).map { it.groupValues[1] }.toList()
        val candidate = fenced.lastOrNull() ?: bareObjects(text, KALIL_MEAL.findAll(text).toList()).lastOrNull()?.second
            ?: return ClaudeMealParse.NoBlock
        return block(candidate)
    }

    /**
     * 008 FR-E28 (A-3): a share that may hold several blocks. Meals whose ref [isPhoto] (a live pending photo's
     * `claudeRef`) are grouped by ref — the last block per ref wins (a correction), in the order the refs first
     * appear; a photo block that can't be read is left out. Every other block follows the 1.6 rule: the last of them
     * is [ClaudeRoundImport.rest], exactly what [parse] gives for that text.
     */
    fun parseAll(text: String, isPhoto: (String) -> Boolean): ClaudeRoundImport {
        if (INSTRUCTIONS_HEADER.containsMatchIn(text)) return ClaudeRoundImport(emptyList(), ClaudeMealParse.NoBlock)
        val parsed = candidates(text).map(::block)
        if (parsed.isEmpty()) return ClaudeRoundImport(emptyList(), parse(text))
        val (photos, rest) = parsed.partition { (it as? ClaudeMealParse.Meal)?.ref?.let(isPhoto) == true }
        val byRef = LinkedHashMap<String, ClaudeMealParse.Meal>()
        photos.filterIsInstance<ClaudeMealParse.Meal>().forEach { m -> byRef[m.ref!!] = m }
        return ClaudeRoundImport(byRef.values.toList(), rest.lastOrNull() ?: ClaudeMealParse.NoBlock)
    }

    /**
     * T555 R7: every block of a share in text order — the fenced ones and, like [parse] tolerates a missing fence, each
     * `"kalil":"meal"` object outside a fence (a round answer copied with its fences stripped).
     */
    private fun candidates(text: String): List<String> {
        val fences = FENCE.findAll(text).toList()
        var f = 0 // both lists are in text order: one pass (A-27, never matches × fences)
        val outside = KALIL_MEAL.findAll(text).filter { a ->
            while (f < fences.size && fences[f].range.last < a.range.first) f++
            f >= fences.size || a.range.first !in fences[f].range
        }.toList()
        val bare = bareObjects(text, outside).distinctBy { it.first }
        return (fences.map { it.range.first to it.groupValues[1] } + bare).sortedBy { it.first }.map { it.second }
    }

    /**
     * 010 A-27: the objects around the last [MAX_BARE] [matches] (start, text), in text order. Scanned last first; once
     * a scan runs off its end unclosed, an earlier one may only close before that start — so the total work stays
     * linear, never one scan to the end per match (1.8.0: quadratic on crafted text).
     */
    private fun bareObjects(text: String, matches: List<MatchResult>): List<Pair<Int, String>> {
        var limit = text.length
        val found = mutableListOf<Pair<Int, String>>()
        for (a in matches.takeLast(MAX_BARE).asReversed()) {
            val start = text.lastIndexOf('{', a.range.first).takeIf { it >= 0 } ?: continue
            if (start >= limit) continue
            val obj = objectAround(text, start, minOf(limit, start + MAX_BLOCK_CHARS))
            if (obj == null) limit = minOf(limit, start) else found += start to obj
        }
        return found.asReversed()
    }

    private fun block(candidate: String): ClaudeMealParse {
        val obj = decode(candidate) ?: return ClaudeMealParse.Invalid(ClaudeMealParse.Problem.NOT_JSON)
        return when {
            !obj.string("kalil").equals("meal", ignoreCase = true) -> ClaudeMealParse.NoBlock
            (obj.number("v")?.toInt() ?: VERSION) > VERSION -> ClaudeMealParse.NewerVersion // v missing: tolerated
            else -> meal(obj)
        }
    }

    private fun nutrition(o: JsonObject) = NutritionItem(
        name = o.string("name").orEmpty().trim(),
        grams = o.number("grams"),
        kcal = o.number("kcal") ?: Double.NaN, // required: missing → dropped, never guessed
        proteinG = o.number("proteinG") ?: Double.NaN,
        carbsG = o.number("carbsG") ?: Double.NaN,
        fatG = o.number("fatG") ?: Double.NaN,
        confidence = o.number("confidence"),
    )

    private fun item(o: JsonObject, item: NutritionItem, flags: Set<ItemFlag>) = ClaudeMealItem(
        item,
        o.string("nameEn"),
        o.number("qty"),
        // DR-24: units outside the contract list read as a serving, never "pieces" of a guess.
        o.string("unit")?.trim()?.lowercase()?.let { u -> u.takeIf { it in UNITS } ?: SERVING },
        // DR-24: Claude must send a confidence; a missing one is treated as low (check it).
        if (item.confidence == null) flags + ItemFlag.LOW_CONFIDENCE else flags,
        drink = o.string("drink")?.trim()?.lowercase()?.let { d -> d.takeIf { it in DRINKS } ?: OTHER },
        ml = o.number("ml")?.takeIf { it > 0 && it.isFinite() },
    )

    private fun meal(obj: JsonObject): ClaudeMealParse {
        val kept = mutableListOf<ClaudeMealItem>()
        val dropped = mutableListOf<DroppedItem>()
        (obj["items"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().forEach { o ->
            when (val v = NutritionValidator.validate(listOf(nutrition(o)), notFood = false)) {
                is ValidationResult.Items -> {
                    dropped += v.dropped
                    v.items.forEach { kept += item(o, it.item, it.flags) }
                }
                ValidationResult.NoFood -> Unit
            }
        }
        if (kept.isEmpty()) return ClaudeMealParse.Invalid(ClaudeMealParse.Problem.NO_ITEMS)
        return ClaudeMealParse.Meal(
            ref = obj.string(REF)?.trim()?.takeUnless { it.isBlank() || it.startsWith(EXAMPLE_REF) },
            slot = obj.string("slot")?.let { s ->
                MealSlot.entries.firstOrNull { it != MealSlot.OTHER && it.name.equals(s.trim(), ignoreCase = true) }
            },
            minuteOfDay = obj.string("time")?.let(::minuteOfDay),
            items = kept,
            dropped = dropped,
            hiddenFatLikely = obj.string("hiddenFatLikely") == "true",
            notes = obj.string("notes").orEmpty().trim(),
            fingerprint = fingerprint(obj),
        )
    }

    /** Straight JSON first; then smart quotes / invisible marks repaired; then trailing commas removed. */
    private fun decode(text: String): JsonObject? {
        val repaired = text
            .replace('“', '"').replace('”', '"').replace('„', '"').replace('″', '"')
            .replace(' ', ' ').replace("‎", "").replace("‏", "")
        return sequenceOf(text, repaired, TRAILING_COMMA.replace(repaired, "$1"))
            .firstNotNullOfOrNull { runCatching { json.parseToJsonElement(it.trim()) as? JsonObject }.getOrNull() }
    }

    /**
     * The `{…}` starting at [start] (the nearest `{` before a `"kalil":"meal"`, no fence), closed before [end] — so a
     * Hebrew gershayim `"` earlier in the answer (סה"כ, קק"ל) can't throw the string tracking off (review L7).
     */
    private fun objectAround(text: String, start: Int, end: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until end) {
            val c = text[i]
            when {
                escaped -> escaped = false
                inString && c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' -> depth++
                c == '}' -> if (--depth == 0) return text.substring(start, i + 1)
            }
        }
        return null
    }

    private fun minuteOfDay(s: String): Int? = TIME.matchEntire(s.trim())?.destructured?.let { (h, m) ->
        val hour = h.toInt()
        val minute = m.toInt()
        if (hour < HOURS && minute < MINUTES) hour * MINUTES + minute else null
    }

    private fun fingerprint(obj: JsonObject): String = MessageDigest.getInstance("SHA-256")
        .digest(JsonObject(obj - REF).toString().toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(FINGERPRINT_CHARS)

    private fun JsonObject.primitive(key: String): JsonPrimitive? = get(key) as? JsonPrimitive

    private fun JsonObject.string(key: String): String? =
        primitive(key)?.takeUnless { it is kotlinx.serialization.json.JsonNull }?.content

    private fun JsonObject.number(key: String): Double? = string(key)?.trim()?.toDoubleOrNull()
}
