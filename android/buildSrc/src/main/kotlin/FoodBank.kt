import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import kotlin.math.abs
import kotlin.math.max

/** The bank asset's file name inside the app's assets (006 FR-B01, D-67). */
const val FOOD_BANK_ASSET = "food-bank.json"

/** FR-B01 limits. */
const val FOOD_BANK_MAX_ROWS = 300
const val FOOD_BANK_MAX_ASSET_BYTES = 200 * 1024
const val FOOD_BANK_MAX_KCAL = 900.0

/** 006 A-28 (FR-B01): 1–5 portions per food. */
const val FOOD_BANK_MAX_PORTIONS = 5

private val COLUMNS = listOf(
    "id", "name_he", "name_en", "aliases", "group", "meals", "kcal", "protein", "carbs", "fat", "fiber",
    "portions", "source", "code", "source_updated", "cold_rank",
)
private val GROUPS = setOf("fruit-veg", "staples", "protein-dairy", "fats-snacks")
private val MEALS = setOf("breakfast", "lunch", "dinner", "snack")
private val SLUG = Regex("[a-z0-9]+(-[a-z0-9]+)*")
private val DATE = Regex("\\d{4}-\\d{2}(-\\d{2})?")
private val HEBREW = Regex("[\\u05D0-\\u05EA]")
private val LATIN = Regex("[A-Za-z]")

/** A-18 tolerance: |kcal − (4P + 4C + 9F + 2·fibre)| ≤ max(15 %, 20 kcal), C = carbs without fibre. */
private const val TOLERANCE_REL = 0.15
private const val TOLERANCE_ABS = 20.0
private const val FIBER_KCAL = 2.0
private const val MAX_GRAMS_PER_100 = 105.0

/** RFC 4180 (UTF-8, `"` quoting, `""` escapes, CRLF or LF) → rows of fields. Kept identical to `:core` BankCsv. */
fun parseCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var i = 0
    val s = text.removePrefix("﻿")
    while (i < s.length) {
        val c = s[i]
        when {
            quoted && c == '"' && i + 1 < s.length && s[i + 1] == '"' -> {
                field.append('"')
                i++
            }
            quoted && c == '"' -> quoted = false
            quoted -> field.append(c)
            c == '"' && field.isEmpty() -> quoted = true
            c == ',' -> {
                row += field.toString()
                field.clear()
            }
            c == '\r' -> Unit
            c == '\n' -> {
                row += field.toString()
                field.clear()
                rows += row
                row = mutableListOf()
            }
            else -> field.append(c)
        }
        i++
    }
    require(!quoted) { "bank.csv: an unclosed quote" }
    if (field.isNotEmpty() || row.isNotEmpty()) {
        row += field.toString()
        rows += row
    }
    return rows
}

/** `data/food-bank/ids.txt` (A-5): every id ever shipped, append-only; `-id` retires one for good. */
private fun knownIds(ids: String): Pair<List<String>, Set<String>> {
    val lines = ids.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
    return lines.filterNot { it.startsWith("-") } to lines.filter { it.startsWith("-") }.map { it.drop(1) }.toSet()
}

private fun denied(deny: String): List<String> =
    deny.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { it.lowercase() }

private fun jsonString(s: String): String = buildString {
    append('"')
    for (c in s) {
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}

/** A number as JSON: the CSV's own text when it is a plain decimal (deterministic, no float re-formatting). */
private fun jsonNumber(text: String): String = text.trim().let { if (it.startsWith(".")) "0$it" else it }

/**
 * 006 T500 (FR-B01, A-5, A-16, A-17, A-18): `data/food-bank/bank.csv` → the one compact JSON asset the app reads.
 * Every row is validated; any problem fails the build with every problem listed. Pure and deterministic.
 */
@Suppress("LongMethod", "CyclomaticComplexMethod") // one validation pass, listed rule by rule
fun generateFoodBank(csv: String, ids: String, deny: String): String {
    val rows = parseCsv(csv).filter { r -> r.any { it.isNotBlank() } }
    require(rows.isNotEmpty()) { "bank.csv is empty" }
    val header = rows.first()
    val missing = COLUMNS.filter { it !in header }
    require(missing.isEmpty()) { "bank.csv is missing columns $missing" }
    val col = COLUMNS.associateWith { header.indexOf(it) }
    val (known, retired) = knownIds(ids)
    val brands = denied(deny)
    val errors = mutableListOf<String>()
    if (known.size != known.toSet().size) errors += "ids.txt lists an id twice"
    val seenIds = mutableSetOf<String>()
    val seenHe = mutableSetOf<String>()
    val ranks = mutableMapOf<String, String>()
    val body = rows.drop(1)
    if (body.size > FOOD_BANK_MAX_ROWS) errors += "${body.size} rows > $FOOD_BANK_MAX_ROWS"
    val out = StringBuilder("[")
    body.forEachIndexed { n, r ->
        fun f(name: String) = r.getOrNull(col.getValue(name))?.trim().orEmpty()
        val id = f("id")
        val e = { msg: String -> errors += "${id.ifEmpty { "row ${n + 2}" }}: $msg" }
        if (r.size != header.size) e("${r.size} fields, the header has ${header.size}")
        if (!SLUG.matches(id)) e("id must be a lowercase slug")
        if (!seenIds.add(id)) e("duplicate id")
        if (id !in known) e("not in data/food-bank/ids.txt (run scripts/food_bank/build_bank.py)")
        if (id in retired) e("retired in ids.txt — an id is never reused")
        val he = f("name_he")
        val en = f("name_en")
        if (!HEBREW.containsMatchIn(he)) e("name_he needs Hebrew")
        if (!LATIN.containsMatchIn(en)) e("name_en needs English")
        if (!seenHe.add(he)) e("duplicate name_he '$he'")
        val aliases = f("aliases").split('|').map { it.trim() }.filter { it.isNotEmpty() }
        if (aliases.any { it.startsWith("bank:") }) e("an alias may not start with 'bank:' (A-5)")
        val text = (listOf(he, en) + aliases).joinToString(" | ").lowercase()
        brands.firstOrNull { b -> Regex("(^|[\\s|,(/-])${Regex.escape(b)}($|[\\s|,)/-])").containsMatchIn(text) }
            ?.let { e("brand name '$it' (deny.txt)") }
        val group = f("group")
        if (group !in GROUPS) e("unknown group '$group'")
        val meals = f("meals").split('|').filter { it.isNotEmpty() }
        if (meals.isEmpty() || !MEALS.containsAll(meals)) e("bad meals '${f("meals")}'")
        val values = listOf("kcal", "protein", "carbs", "fat", "fiber").associateWith { f(it).toDoubleOrNull() }
        values.filterValues { it == null || it < 0 || !it.isFinite() }.keys.forEach { e("bad $it '${f(it)}'") }
        val kcal = values["kcal"] ?: 0.0
        if (kcal > FOOD_BANK_MAX_KCAL) e("$kcal kcal per 100 g > $FOOD_BANK_MAX_KCAL")
        val p = values["protein"] ?: 0.0
        val c = values["carbs"] ?: 0.0
        val fat = values["fat"] ?: 0.0
        val fiber = values["fiber"] ?: 0.0
        // The sources round each value; a few grams over 100 is rounding, more is a wrong row.
        if (p + c + fat + fiber > MAX_GRAMS_PER_100) e("protein + carbs + fat + fibre > 100 g per 100 g (density)")
        val est = 4 * p + 4 * c + 9 * fat + FIBER_KCAL * fiber
        if (abs(kcal - est) > max(TOLERANCE_ABS, TOLERANCE_REL * kcal)) {
            e("$kcal kcal vs ${"%.0f".format(est)} from 4P+4C+9F+2·fibre (A-18 tolerance)")
        }
        val portions = f("portions").split('|').filter { it.isNotBlank() }.map { it.split(':') }
        if (portions.size !in 1..FOOD_BANK_MAX_PORTIONS) e("${portions.size} portions - a food has 1–5 portions (A-28)")
        portions.forEach { part ->
            val g = part.getOrNull(2)?.toDoubleOrNull()
            when {
                part.size != 3 -> e("portion '${part.joinToString(":")}' must be he:en:grams")
                !HEBREW.containsMatchIn(part[0]) || !LATIN.containsMatchIn(part[1]) ->
                    e("portion '${part.joinToString(":")}' needs a Hebrew and an English name (A-16)")
                g == null || g <= 0 || !g.isFinite() -> e("portion '${part[0]}' must be > 0 g")
            }
        }
        val source = f("source")
        if (source !in setOf("moh", "usda") || f("code").isEmpty()) e("source must be moh or usda, with a code")
        if (!DATE.matches(f("source_updated"))) e("source_updated must be yyyy-mm(-dd)")
        val cold = f("cold_rank").split('|').filter { it.isNotEmpty() }.map { it.substringBefore(':') to it }
        val coldJson = cold.mapNotNull { (meal, part) ->
            val rank = part.substringAfter(':', "").toIntOrNull()
            when {
                meal !in meals || rank == null || rank < 1 -> {
                    e("bad cold_rank '$part'")
                    null
                }
                ranks.put("$meal:$rank", id) != null -> {
                    e("cold_rank $part is used twice")
                    null
                }
                else -> "${jsonString(meal)}:$rank"
            }
        }
        if (n > 0) out.append(',')
        out.append("{\"id\":").append(jsonString(id))
            .append(",\"he\":").append(jsonString(he))
            .append(",\"en\":").append(jsonString(en))
            .append(",\"al\":[").append(aliases.joinToString(",") { jsonString(it) }).append(']')
            .append(",\"g\":").append(jsonString(group))
            .append(",\"m\":[").append(meals.joinToString(",") { jsonString(it) }).append(']')
            .append(",\"k\":").append(jsonNumber(f("kcal")))
            .append(",\"p\":").append(jsonNumber(f("protein")))
            .append(",\"c\":").append(jsonNumber(f("carbs")))
            .append(",\"f\":").append(jsonNumber(f("fat")))
            .append(",\"pt\":[")
            .append(
                portions.filter { it.size == 3 }.joinToString(",") {
                    "{\"he\":${jsonString(it[0])},\"en\":${jsonString(it[1])},\"g\":${jsonNumber(it[2])}}"
                },
            )
            .append("],\"src\":").append(jsonString("$source:${f("code")}"))
            .append(",\"d\":").append(jsonString(f("source_updated")))
            .append(",\"cr\":{").append(coldJson.joinToString(",")).append("}}")
    }
    out.append("]\n")
    val bytes = out.toString().toByteArray(Charsets.UTF_8).size
    if (bytes > FOOD_BANK_MAX_ASSET_BYTES) errors += "the asset is $bytes bytes > $FOOD_BANK_MAX_ASSET_BYTES"
    require(errors.isEmpty()) { "data/food-bank/bank.csv is invalid:\n" + errors.joinToString("\n") { "  - $it" } }
    return out.toString()
}

/** The Gradle task: bank.csv + ids.txt + deny.txt in, `food-bank.json` out (a generated asset, never checked in). */
@CacheableTask
abstract class GenerateFoodBank : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bankCsv: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val idsTxt: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val denyTxt: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val out = outputDir.get().asFile
        out.mkdirs()
        val json = generateFoodBank(
            bankCsv.get().asFile.readText(Charsets.UTF_8),
            idsTxt.get().asFile.readText(Charsets.UTF_8),
            denyTxt.get().asFile.readText(Charsets.UTF_8),
        )
        out.resolve(FOOD_BANK_ASSET).writeText(json, Charsets.UTF_8)
    }
}
